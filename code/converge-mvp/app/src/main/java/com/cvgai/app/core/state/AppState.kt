package com.cvgai.app.core.state

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.cvgai.app.R
import com.cvgai.app.core.i18n.AppPrefs
import com.cvgai.app.data.local.LocalRepository
import com.cvgai.app.data.mock.ChatMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import com.cvgai.app.core.debate.DebateEngine
import com.cvgai.app.core.debate.DebateMessage
import com.cvgai.app.core.debate.DebateParticipant
import com.cvgai.app.core.debate.DebateSender
import com.cvgai.app.core.debate.IndependentReport
import com.cvgai.app.core.provider.ChatMessageRequest
import com.cvgai.app.core.provider.ChatRequest
import com.cvgai.app.data.mock.CompareGroup
import com.cvgai.app.data.mock.CompareItem
import com.cvgai.app.data.mock.DebateRules
import com.cvgai.app.data.mock.DebateTurn
import com.cvgai.app.data.mock.MockRepository
import com.cvgai.app.data.mock.ProviderItem
import com.cvgai.app.data.mock.ProviderStatus
import com.cvgai.app.data.mock.SessionItem
import com.cvgai.app.data.provider.OpenAiCompatibleAdapter
import java.util.UUID

enum class ConnectionState { IDLE, TESTING, OK, FAIL }

/**
 * 应用级状态：M2 完整交互；M4 换 DataStore/Room 时保持同名同义。
 */
class AppState(context: Context) {

    private val appContext: Context = context.applicationContext
    private val repository = LocalRepository(context)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun close() { ioScope.cancel() }

    /** M4：从 Room/DataStore 恢复；空库时用 Mock 种子写入。 */
    suspend fun loadFromDisk() {
        repository.settingsStore.migrateLegacyIfNeeded()
        val storedSessions = repository.loadSessions()
        if (storedSessions.isEmpty()) {
            sessions.forEach { repository.saveSession(it) }
        } else {
            sessions.clear()
            storedSessions.forEach { entity ->
                val messages = repository.loadMessages(entity.id).map {
                    ChatMessage(it.seq, it.role == "USER", it.content)
                }.toMutableList()
                sessions.add(SessionItem(entity.id, entity.title, appContext.getString(R.string.mock_session_1_time), messages))
            }
            if (sessions.isEmpty()) {
                sessions.add(SessionItem("s0", appContext.getString(R.string.session_new), "", mutableListOf()))
            }
            currentSessionId = sessions.first().id
        }

        val storedProviders = repository.loadProviders()
        if (storedProviders.isEmpty()) {
            providers.forEachIndexed { index, provider -> repository.saveProvider(provider, index) }
        } else {
            providers.clear()
            storedProviders.forEach { entity ->
                providers.add(
                    ProviderItem(
                        entity.id,
                        entity.displayName,
                        entity.defaultModelId,
                        if (entity.isEnabled == 0) ProviderStatus.DISABLED else ProviderStatus.READY,
                        entity.baseUrl,
                        repository.secureStore.hasApiKey(entity.id)
                    )
                )
                connectionStates[entity.id] = ConnectionState.IDLE
            }
        }
    }

    fun saveApiKey(providerId: String, key: CharArray) {
        repository.secureStore.saveApiKey(providerId, key)
        providers.firstOrNull { it.id == providerId }?.keyConfigured = true
    }

    fun hasApiKey(providerId: String): Boolean = repository.secureStore.hasApiKey(providerId)

    fun maskedApiKey(providerId: String): String = repository.secureStore.maskedApiKey(providerId)

    suspend fun <T> withApiKey(providerId: String, block: suspend (CharArray) -> T): T? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            var result: T? = null
            repository.secureStore.useApiKey(providerId) { chars ->
                result = kotlinx.coroutines.runBlocking { block(chars) }
            }
            result
        }

    fun addRealReply(text: String) {
        messageSeq += 1
        currentSession.messages.add(ChatMessage(messageSeq, false, text))
    }

    fun addUserMessage(text: String): Boolean {
        val value = text.trim()
        if (value.isEmpty()) return false
        messageSeq += 1
        currentSession.messages.add(ChatMessage(messageSeq, true, value))
        draft = ""
        return true
    }

    var darkTheme: Boolean? by mutableStateOf(AppPrefs.darkTheme(context))
    var fontScale: Float? by mutableStateOf(AppPrefs.fontScale(context))
    var languageTag: String? by mutableStateOf(AppPrefs.languageTag(context))
    var onboarded: Boolean by mutableStateOf(AppPrefs.onboarded(context))

    val sessions: MutableList<SessionItem> = mutableStateListOf<SessionItem>().apply {
        addAll(MockRepository.sessions(context))
    }
    var currentSessionId: String by mutableStateOf(sessions.first().id)
    val currentSession: SessionItem
        get() = sessions.firstOrNull { it.id == currentSessionId } ?: sessions.first()

    var messageSeq: Int = sessions.sumOf { it.messages.size } + 10
    var draft: String by mutableStateOf("")
    var statusLine: String by mutableStateOf("")
    var streaming: Boolean by mutableStateOf(false)

    val providers: MutableList<ProviderItem> = mutableStateListOf<ProviderItem>().apply {
        addAll(MockRepository.providers(context))
    }
    val connectionStates: MutableMap<String, ConnectionState> =
        mutableStateMapOf<String, ConnectionState>().apply {
            providers.forEach { put(it.id, ConnectionState.IDLE) }
        }

    var topic: String by mutableStateOf("")
    val participants: MutableList<String> =
        mutableStateListOf<String>().apply { addAll(providers.map { it.id }) }
    var rounds: Int by mutableIntStateOf(DebateRules.MIN_ROUNDS)
    var debatePaused: Boolean by mutableStateOf(false)
    var roundsDone: Int by mutableIntStateOf(0)
    val debateTurns: MutableList<DebateTurn> = mutableStateListOf()

    val reports: MutableList<com.cvgai.app.data.mock.Report> =
        mutableStateListOf<com.cvgai.app.data.mock.Report>().apply {
            addAll(MockRepository.reports(context))
        }
    var reportsGenerated: Boolean by mutableStateOf(false)
    var reportIndex: Int by mutableIntStateOf(0)
    var exported: Boolean by mutableStateOf(false)

    val compareGroups = MockRepository.compareGroups(context)
    var compareExported: Boolean by mutableStateOf(false)
    var dataCleared: Boolean by mutableStateOf(false)

    // M6：真实多模型讨论
    var debateRunning: Boolean by mutableStateOf(false)
    var debateError: String by mutableStateOf("")
    val independentReports: MutableList<IndependentReport> = mutableStateListOf()
    val realCompareGroups: MutableList<CompareGroup> = mutableStateListOf()

    fun selectSession(id: String) {
        if (sessions.any { it.id == id }) currentSessionId = id
    }

    fun createSession(title: String): String {
        val name = title.trim().ifEmpty { appContext.getString(R.string.session_new) }
        val id = UUID.randomUUID().toString()
        sessions.add(
            0,
            SessionItem(
                id,
                name,
                appContext.getString(R.string.mock_session_1_time),
                mutableListOf()
            )
        )
        currentSessionId = id
        ioScope.launch {
            try {
                repository.saveSession(sessions.first { it.id == id })
            } catch (e: Exception) {
                android.util.Log.e("CVGAI_DB", "saveSession failed", e)
            }
        }
        return id
    }

    fun renameSession(id: String, title: String) {
        val name = title.trim()
        if (name.isEmpty()) return
        sessions.firstOrNull { it.id == id }?.title = name
        ioScope.launch { repository.renameSession(id, name) }
    }

    fun deleteSession(id: String) {
        if (sessions.size <= 1) {
            sessions.first().messages.clear()
            sessions.first().title = appContext.getString(R.string.session_new)
            currentSessionId = sessions.first().id
            return
        }
        val index = sessions.indexOfFirst { it.id == id }
        if (index >= 0) sessions.removeAt(index)
        if (currentSessionId == id) currentSessionId = sessions.first().id
        ioScope.launch { repository.deleteSession(id) }
    }

    fun sendMockMessage(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        messageSeq += 1
        currentSession.messages.add(ChatMessage(messageSeq, true, trimmed))
        statusLine = appContext.getString(R.string.chat_streaming)
        streaming = true
        draft = ""
        val message = currentSession.messages.last()
        ioScope.launch { repository.saveMessage(currentSessionId, message, currentSession.messages.size) }
        return true
    }

    fun finishMockReply() {
        if (!streaming) return
        messageSeq += 1
        currentSession.messages.add(
            ChatMessage(messageSeq, false, MockRepository.reply(appContext))
        )
        streaming = false
        statusLine = ""
        val message = currentSession.messages.last()
        ioScope.launch { repository.saveMessage(currentSessionId, message, currentSession.messages.size) }
    }

    fun stopStreaming() {
        streaming = false
        statusLine = appContext.getString(R.string.chat_stopped)
    }

    fun toggleParticipant(id: String) {
        if (participants.contains(id)) participants.remove(id) else participants.add(id)
    }

    fun changeRounds(delta: Int) {
        rounds = DebateRules.clampRounds(rounds + delta)
    }

    fun canStartDebate(): Boolean = DebateRules.canStart(participants.size)

    fun startDebate() {
        debatePaused = false
        roundsDone = 1
        debateTurns.clear()
        debateTurns.addAll(MockRepository.debateTurns(appContext).filter { it.round == 1 })
        statusLine = appContext.getString(R.string.debate_round_done)
        ioScope.launch { repository.saveTurns(currentSessionId, debateTurns) }
    }

    fun nextDebateRound() {
        if (roundsDone >= rounds) return
        roundsDone += 1
        val seed = MockRepository.debateTurns(appContext).filter { it.round == 2 }
        seed.forEach { turn ->
            debateTurns.add(
                DebateTurn(
                    roundsDone,
                    turn.speaker,
                    appContext.getString(R.string.debate_round_fmt, roundsDone) + " " + turn.text
                )
            )
        }
        statusLine = appContext.getString(R.string.debate_round_done)
    }

    fun toggleDebatePause() {
        debatePaused = !debatePaused
        statusLine = if (debatePaused) {
            appContext.getString(R.string.debate_status_paused)
        } else {
            appContext.getString(R.string.debate_status_running)
        }
    }

    fun generateReports() {
        reportsGenerated = true
        statusLine = appContext.getString(R.string.report_ready)
        ioScope.launch { repository.saveReports(currentSessionId, reports) }
    }

    fun addProvider(name: String, baseUrl: String, model: String) {
        val value = name.trim().ifEmpty { appContext.getString(R.string.provider_add) }
        val id = UUID.randomUUID().toString()
        providers.add(
            ProviderItem(
                id,
                value,
                model.trim().ifEmpty { appContext.getString(R.string.provider_model_hint) },
                ProviderStatus.NO_KEY,
                baseUrl.trim(),
                false
            )
        )
        connectionStates[id] = ConnectionState.IDLE
        ioScope.launch { repository.saveProvider(providers.last(), providers.size) }
    }

    fun removeProvider(id: String) {
        providers.firstOrNull { it.id == id }?.let { providers.remove(it) }
        connectionStates.remove(id)
        participants.remove(id)
        ioScope.launch { repository.deleteProvider(id) }
    }

    fun toggleProviderStatus(id: String) {
        val provider = providers.firstOrNull { it.id == id } ?: return
        provider.status = if (provider.status == ProviderStatus.DISABLED) {
            ProviderStatus.READY
        } else {
            ProviderStatus.DISABLED
        }
        ioScope.launch { repository.saveProvider(provider) }
    }

    /** M6：UI 入口，异步跑真实多模型讨论。 */
    fun startRealDebate() {
        ioScope.launch { runRealDebate() }
    }

    private suspend fun runRealDebate() {
        val chosen = providers.filter { it.id in participants && it.status != ProviderStatus.DISABLED }
        if (chosen.size < 2) {
            debateError = appContext.getString(R.string.debate_need_two_models)
            statusLine = debateError
            return
        }
        if (chosen.any { !it.keyConfigured || it.baseUrl.isBlank() }) {
            // 密钥未齐，回退 mock 保证演示流程不断（界面仍标注测试数据）。
            debateError = appContext.getString(R.string.debate_mock_fallback)
            startDebate()
            generateReports()
            return
        }

        debateError = ""
        debateRunning = true
        roundsDone = 0
        debateTurns.clear()
        independentReports.clear()
        realCompareGroups.clear()
        statusLine = appContext.getString(R.string.debate_real_running)

        val adapter = OpenAiCompatibleAdapter()
        val engine = DebateEngine(DebateSender { participantId, model, messages: List<DebateMessage> ->
            val provider = chosen.first { it.id == participantId }
            val apiKey = withApiKey(participantId) { chars -> String(chars) }
                ?: throw IllegalStateException("missing key for $participantId")
            val request = ChatRequest(
                model = model,
                messages = messages.map { ChatMessageRequest(it.role, it.content) },
                requestId = UUID.randomUUID().toString()
            )
            adapter.send(request, provider.baseUrl, apiKey).getOrThrow().text
        })

        try {
            val result = engine.discuss(
                topic = topic.ifBlank { "general task" },
                rounds = rounds,
                participants = chosen.map { DebateParticipant(it.id, it.name, it.model) },
                onTurn = { turn ->
                    roundsDone = turn.round
                    debateTurns.add(
                        DebateTurn(
                            turn.round,
                            turn.speaker,
                            turn.text
                        )
                    )
                }
            )
            independentReports.addAll(result.reports)
            realCompareGroups.add(
                CompareGroup(
                    appContext.getString(R.string.compare_differences),
                    result.reports.map { report ->
                        CompareItem(
                            report.participantName,
                            report.conclusion.take(300),
                            report.confidence
                        )
                    }
                )
            )
            reportsGenerated = true
            statusLine = appContext.getString(R.string.debate_real_done)
            ioScope.launch { repository.saveTurns(currentSessionId, debateTurns) }
        } catch (e: Exception) {
            debateError = appContext.getString(R.string.debate_real_error, e.message ?: "unknown")
            statusLine = debateError
        } finally {
            debateRunning = false
        }
    }
}

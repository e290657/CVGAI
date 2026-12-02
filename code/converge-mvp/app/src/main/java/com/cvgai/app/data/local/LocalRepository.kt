package com.cvgai.app.data.local

import android.content.Context
import com.cvgai.app.data.mock.ChatMessage
import com.cvgai.app.data.mock.ProviderItem
import com.cvgai.app.data.mock.ProviderStatus
import com.cvgai.app.data.mock.SessionItem

/** 本地仓库：UI 层只调此类，禁直接 import Room/DataStore/Keystore 类型。 */
class LocalRepository(context: Context) {

    private val database = AppDatabase.getInstance(context)
    private val sessionDao = database.sessionDao()
    private val messageDao = database.messageDao()
    private val providerDao = database.providerDao()
    val secureStore = SecureKeyStore(context)
    val settingsStore = SettingsStore(context)

    suspend fun loadSessions(): List<SessionEntity> = sessionDao.allSessions()

    suspend fun loadMessages(sessionId: String): List<MessageEntity> = messageDao.messages(sessionId)

    suspend fun saveSession(session: SessionItem) {
        sessionDao.upsert(
            SessionEntity(
                id = session.id,
                title = session.title,
                lastActivityAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
        )
        messageDao.upsertAll(
            session.messages.mapIndexed { index, message ->
                message.toEntity(session.id, index + 1)
            }
        )
    }

    suspend fun saveMessage(sessionId: String, message: ChatMessage, seq: Int) {
        messageDao.upsert(message.toEntity(sessionId, seq))
    }

    suspend fun renameSession(id: String, title: String) {
        sessionDao.rename(id, title, System.currentTimeMillis())
    }

    suspend fun deleteSession(id: String) {
        sessionDao.markDeleted(id, System.currentTimeMillis())
    }

    suspend fun loadProviders(): List<ProviderConfigEntity> = providerDao.all()

    suspend fun saveProvider(provider: ProviderItem, sortOrder: Int = 0) {
        providerDao.upsert(
            ProviderConfigEntity(
                id = provider.id,
                displayName = provider.name,
                baseUrl = provider.baseUrl,
                defaultModelId = provider.model,
                isEnabled = if (provider.status == ProviderStatus.DISABLED) 0 else 1,
                sortOrder = sortOrder
            )
        )
    }

    suspend fun deleteProvider(id: String) {
        providerDao.delete(id)
        secureStore.clearApiKey(id)
    }

    suspend fun saveTurns(sessionId: String, turns: List<com.cvgai.app.data.mock.DebateTurn>) {
        database.debateTurnDao().upsertAll(
            turns.mapIndexed { index, turn ->
                DebateTurnEntity(
                    id = "$sessionId-${turn.round}-$index",
                    sessionId = sessionId,
                    round = turn.round,
                    seq = index + 1,
                    speaker = turn.speaker,
                    content = turn.text
                )
            }
        )
    }

    suspend fun saveReports(sessionId: String, reports: List<com.cvgai.app.data.mock.Report>) {
        database.reportDao().upsertAll(
            reports.mapIndexed { index, report ->
                ReportEntity(
                    id = "$sessionId-report-$index",
                    sessionId = sessionId,
                    chief = report.chief,
                    title = report.chief,
                    content = report.sections.joinToString("\n") { "${it.title}: ${it.body}" }
                )
            }
        )
    }

    private fun ChatMessage.toEntity(sessionId: String, seq: Int) = MessageEntity(
        id = "$sessionId-$id",
        sessionId = sessionId,
        seq = seq,
        role = if (fromUser) "USER" else "PROVIDER",
        content = text,
        // 样本消息落库时保留标记，重启恢复后仍不得当作真实历史。
        status = if (sample) "SAMPLE" else "READY"
    )
}

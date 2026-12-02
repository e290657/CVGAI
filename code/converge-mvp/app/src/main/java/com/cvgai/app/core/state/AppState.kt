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
import com.cvgai.app.data.mock.ChatMessage
import com.cvgai.app.data.mock.DebateRules
import com.cvgai.app.data.mock.MockRepository
import com.cvgai.app.data.mock.ProviderItem

enum class ConnectionState { IDLE, TESTING, OK, FAIL }

/**
 * 应用级状态：M1 用内存态 + SharedPreferences；M4 换 DataStore/Repository 时保持同名同义。
 */
class AppState(context: Context) {

    var darkTheme: Boolean? by mutableStateOf(AppPrefs.darkTheme(context))
    var fontScale: Float? by mutableStateOf(AppPrefs.fontScale(context))
    var languageTag: String? by mutableStateOf(AppPrefs.languageTag(context))
    var onboarded: Boolean by mutableStateOf(AppPrefs.onboarded(context))

    val messages: MutableList<ChatMessage> = mutableStateListOf<ChatMessage>().apply {
        addAll(MockRepository.initialMessages)
    }
    var messageSeq: Int = MockRepository.initialMessages.size

    var draft: String by mutableStateOf("")
    var statusLine: String by mutableStateOf("")

    val providers: List<ProviderItem> = MockRepository.providers
    val connectionStates: MutableMap<String, ConnectionState> =
        mutableStateMapOf<String, ConnectionState>().apply {
            providers.forEach { put(it.id, ConnectionState.IDLE) }
        }

    var topic: String by mutableStateOf("")
    val participants: MutableList<String> =
        mutableStateListOf<String>().apply { addAll(providers.map { it.id }) }
    var rounds: Int by mutableIntStateOf(DebateRules.MIN_ROUNDS)
    var debatePaused: Boolean by mutableStateOf(false)
    var exported: Boolean by mutableStateOf(false)
    var reportIndex: Int by mutableIntStateOf(0)
    var dataCleared: Boolean by mutableStateOf(false)

    fun toggleParticipant(id: String) {
        if (participants.contains(id)) participants.remove(id) else participants.add(id)
    }

    fun changeRounds(delta: Int) {
        rounds = DebateRules.clampRounds(rounds + delta)
    }

    fun canStartDebate(): Boolean = DebateRules.canStart(participants.size)

    fun sendMockMessage(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return false
        messageSeq += 1
        messages.add(ChatMessage(messageSeq, true, R.string.mock_message_user_echo, trimmed))
        messageSeq += 1
        messages.add(ChatMessage(messageSeq, false, R.string.mock_message_ai_reply))
        statusLine = trimmed
        draft = ""
        return true
    }
}

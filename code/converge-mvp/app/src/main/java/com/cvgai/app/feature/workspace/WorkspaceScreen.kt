package com.cvgai.app.feature.workspace

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.cvgai.app.R
import com.cvgai.app.core.a11y.ActionButton
import com.cvgai.app.core.a11y.InfoRow
import com.cvgai.app.core.a11y.LiveStatus
import com.cvgai.app.core.a11y.MockBadge
import com.cvgai.app.core.a11y.PageScaffold
import com.cvgai.app.core.a11y.SectionHeader
import com.cvgai.app.core.a11y.TestTags
import com.cvgai.app.core.state.AppState
import com.cvgai.app.core.provider.ChatMessageRequest
import com.cvgai.app.core.provider.ChatRequest
import com.cvgai.app.data.provider.OpenAiCompatibleAdapter
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun WorkspaceScreen(
    state: AppState,
    onBack: () -> Unit
) {
    var dialog by remember { mutableIntStateOf(0) }
    var input by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val adapter = remember { OpenAiCompatibleAdapter() }
    val realProvider = state.providers.firstOrNull { state.hasApiKey(it.id) }
    // 弹窗关闭后焦点回来源按钮，读屏用户不必从页首重新 Tab。
    val newSessionFocus = remember { FocusRequester() }
    val renameFocus = remember { FocusRequester() }
    val deleteFocus = remember { FocusRequester() }
    val focusByDialog = mapOf(1 to newSessionFocus, 2 to renameFocus, 3 to deleteFocus)
    val needInputText = stringResource(R.string.workspace_need_input)
    val busyText = stringResource(R.string.workspace_busy)
    val inputA11y = stringResource(R.string.workspace_input_a11y)

    LaunchedEffect(state.streaming) {
        if (state.streaming) {
            delay(1000)
            state.finishMockReply()
        }
    }

    PageScaffold(
        titleRes = R.string.workspace_title,
        summaryRes = R.string.workspace_summary,
        onBack = onBack
    ) {
        SectionHeader(R.string.workspace_sessions_title)
        state.sessions.forEach { session ->
            key(session.id) {
                InfoRow(
                    label = session.title,
                    value = session.time,
                    status = stringResource(R.string.session_message_count, session.messages.size),
                    onClickLabel = stringResource(R.string.workbench_open_sessions),
                    onClick = { state.selectSession(session.id) }
                )
            }
        }
        ActionButton(
            textRes = R.string.session_new,
            modifier = Modifier.focusRequester(newSessionFocus),
            onClick = { input = ""; dialog = 1 }
        )
        ActionButton(
            textRes = R.string.session_rename,
            modifier = Modifier.focusRequester(renameFocus),
            onClick = { input = state.currentSession.title; dialog = 2 }
        )
        ActionButton(
            textRes = R.string.session_delete,
            modifier = Modifier.focusRequester(deleteFocus),
            onClick = { dialog = 3 }
        )

        InfoRow(
            label = stringResource(R.string.workspace_model_label),
            value = stringResource(R.string.workspace_model_value)
        )

        val messages = state.currentSession.messages
        if (messages.isEmpty()) {
            LiveStatus(stringResource(R.string.session_empty))
        }
        messages.forEach { message ->
            key(message.id) {
                InfoRow(
                    label = stringResource(
                        if (message.fromUser) R.string.workspace_speaker_user
                        else R.string.workspace_speaker_ai
                    ),
                    value = message.text
                )
            }
        }

        // 统一发送入口：IME 发送与物理回车共用，先取值再清空，避免两条链路重复发送。
        fun submitDraft(): Boolean {
            val value = state.draft.trim()
            if (state.streaming) {
                state.statusLine = busyText
                return false
            }
            if (value.isEmpty()) {
                state.statusLine = needInputText
                return false
            }
            state.draft = ""
            state.sendMockMessage(value)
            return true
        }

        OutlinedTextField(
            value = state.draft,
            onValueChange = { state.draft = it },
            label = { Text(stringResource(R.string.workspace_input_hint)) },
            // 不用 singleLine：Compose 对 singleLine 强制加 IME_FLAG_NO_ENTER_ACTION，
            // 软键盘回车键会变成"换行"而不是发送。改用 maxLines=1，视觉单行但保留发送动作。
            singleLine = false,
            maxLines = 1,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submitDraft() }),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .testTag(TestTags.CHAT_INPUT)
                // 物理键盘回车兜底：部分输入法/读屏把回车读成"换行"，onSend 不触发时由此接管。
                // 回车恒被消费（返回 true），避免空输入时插入换行符。
                .onKeyEvent { keyEvent ->
                    if (keyEvent.nativeKeyEvent.keyCode == android.view.KeyEvent.KEYCODE_ENTER
                        && keyEvent.nativeKeyEvent.action == android.view.KeyEvent.ACTION_DOWN
                    ) {
                        submitDraft()
                        true
                    } else {
                        false
                    }
                }
                // 描述里带上已输入内容：读屏会优先读 contentDescription，
                // 只写固定提示会让用户听不到自己输入了什么（复审 P1-3）。
                .semantics {
                    contentDescription = if (state.draft.isBlank()) {
                        inputA11y
                    } else {
                        "$inputA11y ${state.draft}"
                    }
                }
        )

        // 发送按钮不设 enabled=false：禁用态会 focusable=false，读屏 tab 直接跳过，
        // 用户无法先聚焦再输入。改为始终可聚焦，onClick 内部判空并播报原因。
        ActionButton(
            textRes = R.string.workspace_send,
            onClick = { submitDraft() }
        )
        if (state.streaming) {
            LiveStatus(stringResource(R.string.chat_streaming))
            ActionButton(textRes = R.string.workspace_stop, onClick = { state.stopStreaming() })
        }

        val errorText = stringResource(R.string.workspace_real_error)
        val replyText = stringResource(R.string.workspace_real_reply)
        if (realProvider != null) {
            ActionButton(
                textRes = R.string.workspace_real_send,
                onClick = {
                    val value = state.draft.trim()
                    if (state.streaming) {
                        state.statusLine = busyText
                        return@ActionButton
                    }
                    if (value.isEmpty()) {
                        state.statusLine = needInputText
                        return@ActionButton
                    }
                    if (!state.addUserMessage(value)) return@ActionButton
                    scope.launch {
                        val request = ChatRequest(
                            model = realProvider.model,
                            messages = listOf(ChatMessageRequest("user", value)),
                            requestId = UUID.randomUUID().toString()
                        )
                        val result = state.withApiKey(realProvider.id) { key ->
                            adapter.send(request, realProvider.baseUrl, key.concatToString())
                        }
                        val reply = result?.getOrNull()?.text
                        if (reply.isNullOrEmpty()) {
                            state.statusLine = errorText.format(result?.exceptionOrNull()?.message.orEmpty())
                        } else {
                            state.addRealReply(reply)
                            state.statusLine = replyText.format(reply)
                        }
                    }
                }
            )
        } else {
            LiveStatus(stringResource(R.string.workspace_no_key))
        }
        if (!state.streaming && state.statusLine.isNotBlank()) {
            LiveStatus(state.statusLine)
        }

        MockBadge()
    }

    // 统一关闭弹窗并把焦点还给触发该弹窗的按钮。
    fun closeDialog() {
        val origin = focusByDialog[dialog]
        dialog = 0
        if (origin != null) {
            scope.launch { origin.requestFocus() }
        }
    }

    when (dialog) {
        1 -> NameDialog(
            titleRes = R.string.session_create,
            value = input,
            onValueChange = { input = it },
            onConfirm = {
                if (input.isNotBlank()) {
                    state.createSession(input)
                    input = ""
                    closeDialog()
                } else {
                    state.statusLine = needInputText
                }
            },
            onDismiss = { closeDialog() }
        )
        2 -> NameDialog(
            titleRes = R.string.session_rename,
            value = input,
            onValueChange = { input = it },
            onConfirm = {
                if (input.isBlank()) {
                    state.statusLine = needInputText
                } else {
                    state.renameSession(state.currentSession.id, input)
                    input = ""
                    closeDialog()
                }
            },
            onDismiss = { closeDialog() }
        )
        3 -> AlertDialog(
            onDismissRequest = { dialog = 0 },
            title = { Text(stringResource(R.string.session_delete)) },
            text = { Text(state.currentSession.title) },
            confirmButton = {
                TextButton(onClick = {
                    state.deleteSession(state.currentSession.id)
                    closeDialog()
                }) { Text(stringResource(R.string.common_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { closeDialog() }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

@Composable
private fun NameDialog(
    titleRes: Int,
    value: String,
    onValueChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(stringResource(R.string.session_name_hint)) },
                singleLine = false,
                maxLines = 1,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onConfirm() })
            )
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.common_confirm)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

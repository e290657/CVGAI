package com.cvgai.app.feature.workspace

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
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
import com.cvgai.app.data.mock.MockRepository

@Composable
fun WorkspaceScreen(
    state: AppState,
    onBack: () -> Unit
) {
    PageScaffold(
        titleRes = R.string.workspace_title,
        summaryRes = R.string.workspace_summary,
        onBack = onBack
    ) {
        SectionHeader(R.string.workspace_sessions_title)
        MockRepository.sessions.forEach { session ->
            key(session.id) {
                InfoRow(
                    label = stringResource(session.titleRes),
                    value = stringResource(session.timeRes),
                    status = stringResource(R.string.session_message_count, session.messageCount)
                )
            }
        }

        InfoRow(
            label = stringResource(R.string.workspace_model_label),
            value = stringResource(R.string.workspace_model_value)
        )

        state.messages.forEach { message ->
            key(message.id) {
                InfoRow(
                    label = stringResource(
                        if (message.fromUser) R.string.workspace_speaker_user
                        else R.string.workspace_speaker_ai
                    ),
                    value = message.arg?.let { stringResource(message.textRes, it) }
                        ?: stringResource(message.textRes)
                )
            }
        }

        OutlinedTextField(
            value = state.draft,
            onValueChange = { state.draft = it },
            label = { Text(stringResource(R.string.workspace_input_hint)) },
            singleLine = false,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .testTag(TestTags.CHAT_INPUT)
        )

        ActionButton(
            textRes = R.string.workspace_send,
            enabled = state.draft.isNotBlank(),
            onClick = { state.sendMockMessage(state.draft) }
        )

        if (state.statusLine.isNotBlank()) {
            LiveStatus(text = stringResource(R.string.workspace_announce_sent))
        }

        MockBadge()
    }
}

package com.cvgai.app.feature.workbench

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.res.stringResource
import com.cvgai.app.R
import com.cvgai.app.core.a11y.ActionButton
import com.cvgai.app.core.a11y.InfoRow
import com.cvgai.app.core.a11y.MockBadge
import com.cvgai.app.core.a11y.PageScaffold
import com.cvgai.app.core.a11y.SectionHeader
import com.cvgai.app.core.state.AppState
import com.cvgai.app.data.mock.MockRepository

@Composable
fun WorkbenchScreen(
    state: AppState,
    onNewTask: () -> Unit,
    onDebate: () -> Unit,
    onReports: () -> Unit,
    onCompare: () -> Unit,
    onProviders: () -> Unit,
    onSettings: () -> Unit
) {
    PageScaffold(
        titleRes = R.string.workbench_title,
        summaryRes = R.string.workbench_summary
    ) {
        InfoRow(
            label = stringResource(R.string.workbench_title),
            value = stringResource(
                R.string.workbench_status,
                state.messages.size,
                state.providers.size
            )
        )

        SectionHeader(R.string.workbench_recent_title)
        MockRepository.sessions.forEach { session ->
            key(session.id) {
                InfoRow(
                    label = stringResource(session.titleRes),
                    value = stringResource(session.timeRes),
                    status = stringResource(R.string.session_message_count, session.messageCount),
                    onClickLabel = stringResource(R.string.workbench_open_sessions),
                    onClick = onNewTask
                )
            }
        }

        ActionButton(textRes = R.string.workbench_new_task, onClick = onNewTask)
        ActionButton(textRes = R.string.workbench_open_debate, onClick = onDebate)
        ActionButton(textRes = R.string.workbench_open_reports, onClick = onReports)
        ActionButton(textRes = R.string.workbench_open_compare, onClick = onCompare)
        ActionButton(textRes = R.string.workbench_open_providers, onClick = onProviders)
        ActionButton(textRes = R.string.workbench_open_settings, onClick = onSettings)

        MockBadge()
    }
}

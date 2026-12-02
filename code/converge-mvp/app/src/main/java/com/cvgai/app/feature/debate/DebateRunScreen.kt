package com.cvgai.app.feature.debate

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.res.stringResource
import com.cvgai.app.R
import com.cvgai.app.core.a11y.ActionButton
import com.cvgai.app.core.a11y.InfoRow
import com.cvgai.app.core.a11y.LiveStatus
import com.cvgai.app.core.a11y.MockBadge
import com.cvgai.app.core.a11y.PageScaffold
import com.cvgai.app.core.a11y.SectionHeaderText
import com.cvgai.app.core.state.AppState

@Composable
fun DebateRunScreen(
    state: AppState,
    onBack: () -> Unit,
    onReport: () -> Unit
) {
    PageScaffold(
        titleRes = R.string.debate_run_title,
        summaryRes = R.string.debate_run_summary,
        onBack = onBack
    ) {
        InfoRow(
            label = stringResource(R.string.debate_topic_label),
            value = state.topic.ifBlank { stringResource(R.string.debate_topic_hint) }
        )
        InfoRow(
            label = stringResource(R.string.debate_rounds_label),
            value = stringResource(R.string.debate_rounds_value, state.roundsDone)
        )
        LiveStatus(
            text = stringResource(
                if (state.debatePaused) R.string.debate_status_paused
                else R.string.debate_status_running
            )
        )
        if (state.debateRunning) {
            LiveStatus(stringResource(R.string.debate_real_running))
        }
        if (state.debateError.isNotBlank()) {
            LiveStatus(state.debateError)
        }

        var currentRound = 0
        state.debateTurns.forEach { turn ->
            if (turn.round != currentRound) {
                currentRound = turn.round
                SectionHeaderText(stringResource(R.string.debate_round_fmt, turn.round))
            }
            key(turn.text + turn.round) {
                InfoRow(label = turn.speaker, value = turn.text)
            }
        }

        ActionButton(
            textRes = if (state.debatePaused) R.string.debate_run_resume else R.string.debate_run_pause,
            onClick = { state.toggleDebatePause() }
        )
        ActionButton(
            textRes = R.string.debate_next_round,
            enabled = !state.debatePaused && state.roundsDone < state.rounds,
            onClick = { state.nextDebateRound() }
        )
        if (state.statusLine.isNotBlank()) {
            LiveStatus(state.statusLine)
        }
        ActionButton(
            textRes = R.string.debate_run_report,
            onClick = {
                if (!state.reportsGenerated) state.generateReports()
                onReport()
            }
        )
        MockBadge()
    }
}

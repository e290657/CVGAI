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
import com.cvgai.app.data.mock.MockRepository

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
            value = stringResource(R.string.debate_rounds_value, state.rounds)
        )
        LiveStatus(
            text = stringResource(
                if (state.debatePaused) R.string.debate_status_paused
                else R.string.debate_status_running
            )
        )

        var currentRound = 0
        MockRepository.debateTurns.forEach { turn ->
            if (turn.round != currentRound) {
                currentRound = turn.round
                SectionHeaderText(stringResource(R.string.debate_round_fmt, turn.round))
            }
            key(turn.textRes) {
                InfoRow(
                    label = stringResource(turn.speakerRes),
                    value = stringResource(turn.textRes)
                )
            }
        }

        ActionButton(
            textRes = if (state.debatePaused) R.string.debate_run_resume else R.string.debate_run_pause,
            onClick = { state.debatePaused = !state.debatePaused }
        )
        ActionButton(textRes = R.string.debate_run_report, onClick = onReport)
        MockBadge()
    }
}

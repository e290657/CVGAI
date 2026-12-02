package com.cvgai.app.feature.debate

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cvgai.app.R
import com.cvgai.app.core.a11y.ActionButton
import com.cvgai.app.core.a11y.InfoRow
import com.cvgai.app.core.a11y.LiveStatus
import com.cvgai.app.core.a11y.MockBadge
import com.cvgai.app.core.a11y.PageScaffold
import com.cvgai.app.core.a11y.SectionHeader
import com.cvgai.app.core.a11y.ToggleRow
import com.cvgai.app.core.state.AppState

@Composable
fun DebateSetupScreen(
    state: AppState,
    onBack: () -> Unit,
    onStart: () -> Unit
) {
    PageScaffold(
        titleRes = R.string.debate_setup_title,
        summaryRes = R.string.debate_setup_summary,
        onBack = onBack
    ) {
        SectionHeader(R.string.debate_topic_label)
        OutlinedTextField(
            value = state.topic,
            onValueChange = { state.topic = it },
            label = { Text(stringResource(R.string.debate_topic_hint)) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
        )

        SectionHeader(R.string.debate_participants_label)
        state.providers.forEach { provider ->
            ToggleRow(
                text = stringResource(provider.nameRes),
                checked = state.participants.contains(provider.id),
                onClick = { state.toggleParticipant(provider.id) }
            )
        }

        SectionHeader(R.string.debate_rounds_label)
        InfoRow(
            label = stringResource(R.string.debate_rounds_label),
            value = stringResource(R.string.debate_rounds_value, state.rounds)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { state.changeRounds(-1) },
                enabled = state.rounds > com.cvgai.app.data.mock.DebateRules.MIN_ROUNDS,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.debate_rounds_dec))
            }
            OutlinedButton(
                onClick = { state.changeRounds(1) },
                enabled = state.rounds < com.cvgai.app.data.mock.DebateRules.MAX_ROUNDS,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.debate_rounds_inc))
            }
        }

        if (!state.canStartDebate()) {
            LiveStatus(text = stringResource(R.string.debate_hint_need_two))
        }

        ActionButton(
            textRes = R.string.debate_start,
            enabled = state.canStartDebate(),
            onClick = onStart
        )
        MockBadge()
    }
}

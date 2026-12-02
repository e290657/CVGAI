package com.cvgai.app.feature.providers

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cvgai.app.R
import com.cvgai.app.core.a11y.InfoRow
import com.cvgai.app.core.a11y.LiveStatus
import com.cvgai.app.core.a11y.MockBadge
import com.cvgai.app.core.a11y.PageScaffold
import com.cvgai.app.core.a11y.SectionHeader
import com.cvgai.app.core.state.AppState
import com.cvgai.app.core.state.ConnectionState
import com.cvgai.app.data.mock.ProviderStatus
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ProvidersScreen(
    state: AppState,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()

    PageScaffold(
        titleRes = R.string.providers_title,
        summaryRes = R.string.providers_summary,
        onBack = onBack
    ) {
        SectionHeader(R.string.providers_title)

        state.providers.forEach { provider ->
            val name = stringResource(provider.nameRes)
            val baseStatus = when (provider.status) {
                ProviderStatus.READY -> stringResource(R.string.providers_status_ready)
                ProviderStatus.NO_KEY -> stringResource(R.string.providers_status_nokey)
                ProviderStatus.DISABLED -> stringResource(R.string.providers_status_disabled)
            }
            InfoRow(
                label = name,
                value = stringResource(provider.modelRes),
                status = baseStatus
            )
            OutlinedButton(
                onClick = {
                    state.connectionStates[provider.id] = ConnectionState.TESTING
                    scope.launch {
                        delay(700)
                        state.connectionStates[provider.id] = ConnectionState.OK
                    }
                },
                enabled = state.connectionStates[provider.id] != ConnectionState.TESTING,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.providers_test_fmt, name))
            }
            when (state.connectionStates[provider.id]) {
                ConnectionState.TESTING -> LiveStatus(stringResource(R.string.providers_testing))
                ConnectionState.OK -> LiveStatus(stringResource(R.string.providers_test_ok))
                ConnectionState.FAIL -> LiveStatus(stringResource(R.string.providers_test_fail))
                else -> Unit
            }
        }

        InfoRow(
            label = stringResource(R.string.providers_key_note),
            value = stringResource(R.string.settings_privacy_body)
        )
        MockBadge()
    }
}

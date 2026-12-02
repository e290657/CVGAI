package com.cvgai.app.feature.providers

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.cvgai.app.R
import com.cvgai.app.core.a11y.ActionButton
import com.cvgai.app.core.a11y.InfoRow
import com.cvgai.app.core.a11y.LiveStatus
import com.cvgai.app.core.a11y.MockBadge
import com.cvgai.app.core.a11y.PageScaffold
import com.cvgai.app.core.state.AppState
import com.cvgai.app.core.state.ConnectionState
import com.cvgai.app.core.provider.ChatMessageRequest
import com.cvgai.app.core.provider.ChatRequest
import com.cvgai.app.data.provider.OpenAiCompatibleAdapter
import java.util.UUID
import com.cvgai.app.data.mock.ProviderStatus
import kotlinx.coroutines.launch

@Composable
fun ProvidersScreen(
    state: AppState,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val adapter = remember { OpenAiCompatibleAdapter() }
    var dialog by remember { mutableIntStateOf(0) }
    var pendingId by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var baseUrl by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var keyInput by remember { mutableStateOf("") }
    var keySaved by remember { mutableStateOf(false) }

    PageScaffold(
        titleRes = R.string.providers_title,
        summaryRes = R.string.providers_summary,
        onBack = onBack
    ) {
        state.providers.forEach { provider ->
            key(provider.id) {
                val baseStatus = when (provider.status) {
                    ProviderStatus.READY -> stringResource(R.string.providers_status_ready)
                    ProviderStatus.NO_KEY -> stringResource(R.string.providers_status_nokey)
                    ProviderStatus.DISABLED -> stringResource(R.string.providers_status_disabled)
                }
                InfoRow(
                    label = provider.name,
                    value = provider.model,
                    status = baseStatus
                )
                InfoRow(
                    label = stringResource(R.string.provider_base_label),
                    value = provider.baseUrl.ifEmpty { stringResource(R.string.provider_base_hint) }
                )
                OutlinedButton(
                    onClick = {
                        state.connectionStates[provider.id] = ConnectionState.TESTING
                        scope.launch {
                            val result = state.withApiKey(provider.id) { key ->
                                adapter.validate(provider.baseUrl, key.concatToString())
                            }
                            state.connectionStates[provider.id] =
                                if (result?.getOrNull() == true) ConnectionState.OK else ConnectionState.FAIL
                        }
                    },
                    enabled = state.connectionStates[provider.id] != ConnectionState.TESTING,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.providers_test_fmt, provider.name))
                }
                OutlinedButton(
                    onClick = { pendingId = provider.id; keyInput = ""; dialog = 3 },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.provider_key_set))
                }
                if (state.hasApiKey(provider.id)) {
                    InfoRow(
                        label = stringResource(R.string.provider_key_ref),
                        value = state.maskedApiKey(provider.id)
                    )
                }
                OutlinedButton(
                    onClick = { state.toggleProviderStatus(provider.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(
                        stringResource(
                            if (provider.status == ProviderStatus.DISABLED) R.string.provider_enable
                            else R.string.provider_disable
                        )
                    )
                }
                OutlinedButton(
                    onClick = { pendingId = provider.id; dialog = 2 },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.provider_delete))
                }
                when (state.connectionStates[provider.id]) {
                    ConnectionState.TESTING -> LiveStatus(stringResource(R.string.providers_testing))
                    ConnectionState.OK -> LiveStatus(stringResource(R.string.providers_test_ok))
                    ConnectionState.FAIL -> LiveStatus(stringResource(R.string.providers_test_fail))
                    else -> Unit
                }
            }
        }

        InfoRow(
            label = stringResource(R.string.providers_key_note),
            value = stringResource(R.string.settings_privacy_body)
        )
        ActionButton(textRes = R.string.provider_add, onClick = {
            name = ""; baseUrl = ""; model = ""; dialog = 1
        })
        if (keySaved) {
            LiveStatus(stringResource(R.string.provider_key_saved))
        }
        MockBadge()
    }

    when (dialog) {
        1 -> AlertDialog(
            onDismissRequest = { dialog = 0 },
            title = { Text(stringResource(R.string.provider_add)) },
            text = {
                androidx.compose.foundation.layout.Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.provider_name_hint)) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { baseUrl = it },
                        label = { Text(stringResource(R.string.provider_base_hint)) },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = model,
                        onValueChange = { model = it },
                        label = { Text(stringResource(R.string.provider_model_hint)) },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    state.addProvider(name, baseUrl, model)
                    dialog = 0
                }) { Text(stringResource(R.string.common_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { dialog = 0 }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
        3 -> AlertDialog(
            onDismissRequest = { dialog = 0 },
            title = { Text(stringResource(R.string.provider_key_set)) },
            text = {
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = { keyInput = it },
                    label = { Text(stringResource(R.string.provider_key_hint)) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    state.saveApiKey(pendingId, keyInput.toCharArray())
                    keyInput = ""
                    keySaved = true
                    dialog = 0
                }) { Text(stringResource(R.string.common_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { dialog = 0 }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
        2 -> AlertDialog(
            onDismissRequest = { dialog = 0 },
            title = { Text(stringResource(R.string.provider_delete)) },
            text = { Text(stringResource(R.string.settings_privacy_body)) },
            confirmButton = {
                TextButton(onClick = {
                    state.removeProvider(pendingId)
                    dialog = 0
                }) { Text(stringResource(R.string.common_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { dialog = 0 }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

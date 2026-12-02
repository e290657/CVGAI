package com.cvgai.app.feature.bridge

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.cvgai.app.core.bridge.BridgeContract
import com.cvgai.app.core.bridge.BridgeManager
import com.cvgai.app.core.design.CVGAITheme
import kotlinx.coroutines.launch

/** M7：外部程序通过 DeepLink / Intent 提交任务，经确认后执行并广播结果。 */
class BridgeActivity : ComponentActivity() {

    data class Params(
        val topic: String,
        val rounds: Int,
        val caller: String,
        val callback: String,
        val requestId: String
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val params = parseParams(intent)
        setContent {
            CVGAITheme {
                BridgeScreen(params = params, onDeny = { finish() })
            }
        }
    }

    internal fun parseParamsForTest(intent: Intent): Params = parseParams(intent)
    private fun parseParams(intent: Intent): Params {
        val uri: Uri? = intent.data
        val topic = uri?.getQueryParameter("topic")
            ?: intent.getStringExtra(BridgeContract.EXTRA_TOPIC)
            ?: ""
        val rounds = (uri?.getQueryParameter("rounds")?.toIntOrNull()
            ?: intent.getIntExtra(BridgeContract.EXTRA_ROUNDS, 2)).coerceIn(1, 5)
        val callback = BridgeContract.normalizePackage(
            uri?.getQueryParameter("callback")
                ?: intent.getStringExtra(BridgeContract.EXTRA_CALLBACK)
        )
        // caller 只来自 callingActivity；URI/Extra callback 仅作接收声明，不参与身份判定。
        val caller = BridgeContract.resolveDeepLinkCaller(callingActivity?.packageName)
        val requestId = uri?.getQueryParameter("requestId")
            ?: intent.getStringExtra(BridgeContract.EXTRA_REQUEST_ID)
            ?: ""
        return Params(topic, rounds, caller, callback, requestId)
    }
}

@Composable
private fun BridgeScreen(
    params: BridgeActivity.Params,
    onDeny: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val trusted = BridgeContract.isTrustedCaller(context, params.caller)
    val callbackOk = BridgeContract.isCallbackConsistent(params.callback, params.caller)
    val allowed = trusted && callbackOk
    var confirmed by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<BridgeManager.Result?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Converge Bridge", style = MaterialTheme.typography.headlineMedium)
        Text("caller: ${params.caller}", style = MaterialTheme.typography.bodyLarge)
        Text("topic: ${params.topic}", style = MaterialTheme.typography.bodyLarge)
        Text("rounds: ${params.rounds}", style = MaterialTheme.typography.bodyLarge)

        if (!allowed) {
            Text("UNAUTHORIZED caller rejected", color = MaterialTheme.colorScheme.error)
            Button(onClick = onDeny, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Close")
            }
            return@Column
        }

        if (!confirmed) {
            Text("An external app requests a multi-model discussion. Allow?")
            Button(
                onClick = {
                    confirmed = true
                    scope.launch {
                        result = BridgeManager.submit(
                            context,
                            params.topic,
                            params.rounds,
                            params.caller
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            ) {
                Text("Allow")
            }
            OutlinedButton(onClick = onDeny, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Deny")
            }
        } else {
            if (result == null) {
                Text("Running... result will be broadcast to ${params.caller}")
            } else {
                val r = result!!
                Text(if (r.ok) {
                    "OK reportCount=${r.reportCount} summary=${r.summary}"
                } else {
                    "FAIL ${r.error}"
                })
            }
            Button(onClick = onDeny, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                Text("Done")
            }
        }
    }
}
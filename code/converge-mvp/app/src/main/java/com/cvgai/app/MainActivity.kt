package com.cvgai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.cvgai.app.ui.theme.CVGAITheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CVGAITheme {
                M0Screen()
            }
        }
    }
}

/**
 * M0 自检页：验证构建链 + 无障碍语义基线。
 * 规则：每个控件有名称；页面有标题 heading；状态用 polite liveRegion；入口焦点落标题。
 */
@Composable
fun M0Screen() {
    var started by remember { mutableStateOf(false) }
    val titleFocus = remember { FocusRequester() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.m0_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier
                .semantics { heading() }
                .focusRequester(titleFocus)
        )

        Text(
            text = stringResource(R.string.m0_summary),
            style = MaterialTheme.typography.bodyMedium
        )

        Text(
            text = stringResource(R.string.m0_about_a11y),
            style = MaterialTheme.typography.bodyMedium
        )

        Button(
            onClick = { started = true },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Text(stringResource(R.string.m0_start))
        }

        Text(
            text = stringResource(
                if (started) R.string.m0_clicked else R.string.m0_not_clicked
            ),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        )
    }

    LaunchedEffect(Unit) { titleFocus.requestFocus() }
}

@Preview(showBackground = true)
@Composable
private fun M0ScreenPreview() {
    CVGAITheme { M0Screen() }
}

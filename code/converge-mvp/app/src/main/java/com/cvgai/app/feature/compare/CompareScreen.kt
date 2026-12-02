package com.cvgai.app.feature.compare

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.res.stringResource
import com.cvgai.app.R
import com.cvgai.app.core.a11y.ActionButton
import com.cvgai.app.core.a11y.BulletRow
import com.cvgai.app.core.a11y.InfoRow
import com.cvgai.app.core.a11y.LiveStatus
import com.cvgai.app.core.a11y.MockBadge
import com.cvgai.app.core.a11y.PageScaffold
import com.cvgai.app.core.a11y.SectionHeaderText
import com.cvgai.app.core.state.AppState

@Composable
fun CompareScreen(
    state: AppState,
    onBack: () -> Unit
) {
    PageScaffold(
        titleRes = R.string.compare_title,
        summaryRes = R.string.compare_summary,
        onBack = onBack
    ) {
        val groups = if (state.realCompareGroups.isNotEmpty()) {
            SectionHeaderText(stringResource(R.string.compare_independent))
            state.realCompareGroups
        } else {
            state.compareGroups
        }
        groups.forEach { group ->
            SectionHeaderText(group.title)
            group.items.forEach { item ->
                key(group.title + item.text) {
                    BulletRow(item.text)
                    InfoRow(
                        label = stringResource(R.string.compare_evidence),
                        value = item.evidence,
                        status = item.confidence
                    )
                }
            }
        }

        ActionButton(textRes = R.string.compare_export, onClick = { state.compareExported = true })
        if (state.compareExported) {
            LiveStatus(stringResource(R.string.compare_exported))
        }
        InfoRow(
            label = stringResource(R.string.app_name),
            value = stringResource(R.string.compare_disclaimer)
        )
        MockBadge()
    }
}

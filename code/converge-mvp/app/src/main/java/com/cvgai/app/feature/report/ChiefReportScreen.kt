package com.cvgai.app.feature.report

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.cvgai.app.R
import com.cvgai.app.core.a11y.ActionButton
import com.cvgai.app.core.a11y.ChoiceRow
import com.cvgai.app.core.a11y.InfoRow
import com.cvgai.app.core.a11y.LiveStatus
import com.cvgai.app.core.a11y.MockBadge
import com.cvgai.app.core.a11y.PageScaffold
import com.cvgai.app.core.a11y.SectionHeader
import com.cvgai.app.core.state.AppState
import com.cvgai.app.data.mock.MockRepository

@Composable
fun ChiefReportScreen(
    state: AppState,
    onBack: () -> Unit
) {
    val report = MockRepository.reports.getOrNull(state.reportIndex)
        ?: MockRepository.reports.first()

    PageScaffold(
        titleRes = R.string.report_title,
        summaryRes = R.string.report_summary,
        onBack = onBack
    ) {
        SectionHeader(R.string.report_title)
        MockRepository.reports.forEachIndexed { index, item ->
            ChoiceRow(
                text = stringResource(item.chiefRes),
                selected = state.reportIndex == index,
                onClick = { state.reportIndex = index }
            )
        }

        InfoRow(
            label = stringResource(report.chiefRes),
            value = stringResource(R.string.report_note)
        )
        report.sections.forEach { section ->
            InfoRow(
                label = stringResource(section.titleRes),
                value = stringResource(section.bodyRes)
            )
        }

        ActionButton(
            textRes = R.string.report_export,
            onClick = { state.exported = true }
        )
        if (state.exported) {
            LiveStatus(stringResource(R.string.report_exported))
        }
        MockBadge()
    }
}

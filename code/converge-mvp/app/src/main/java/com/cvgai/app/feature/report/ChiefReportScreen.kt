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
import com.cvgai.app.core.a11y.SectionHeaderText
import com.cvgai.app.core.state.AppState

@Composable
fun ChiefReportScreen(
    state: AppState,
    onBack: () -> Unit
) {
    val report = state.reports.getOrNull(state.reportIndex) ?: state.reports.firstOrNull()

    PageScaffold(
        titleRes = R.string.report_title,
        summaryRes = R.string.report_summary,
        onBack = onBack
    ) {
        SectionHeader(R.string.report_title)
        if (state.independentReports.isEmpty()) {
            state.reports.forEachIndexed { index, item ->
                ChoiceRow(
                    text = item.chief,
                    selected = state.reportIndex == index,
                    onClick = { state.reportIndex = index }
                )
            }
        }

        if (!state.reportsGenerated) {
            ActionButton(textRes = R.string.report_generate, onClick = { state.generateReports() })
        } else if (state.independentReports.isNotEmpty()) {
            SectionHeaderText(stringResource(R.string.report_independent))
            state.independentReports.forEach { independent ->
                SectionHeaderText(independent.participantName)
                InfoRow(label = stringResource(R.string.report_model), value = independent.model)
                InfoRow(label = stringResource(R.string.report_stance), value = independent.conclusion)
                InfoRow(
                    label = stringResource(R.string.report_evidence),
                    value = independent.evidence.joinToString(" | ")
                )
            }
        } else if (report != null) {
            InfoRow(label = report.chief, value = stringResource(R.string.report_note))
            report.sections.forEach { section ->
                InfoRow(label = section.title, value = section.body)
            }
            if (state.reportsGenerated) {
                InfoRow(
                    label = stringResource(R.string.report_key_evidence),
                    value = stringResource(R.string.mock_evidence_1)
                )
                InfoRow(
                    label = stringResource(R.string.report_diff),
                    value = stringResource(R.string.mock_evidence_6)
                )
                InfoRow(
                    label = stringResource(R.string.report_recommendation),
                    value = stringResource(R.string.mock_report_b_conclusion)
                )
            }
        }

        ActionButton(textRes = R.string.report_export, onClick = { state.exported = true })
        if (state.exported) {
            LiveStatus(stringResource(R.string.report_exported))
        }
        MockBadge()
    }
}

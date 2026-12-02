package com.cvgai.app.feature.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.cvgai.app.R
import com.cvgai.app.core.a11y.ActionButton
import com.cvgai.app.core.a11y.ChoiceRow
import com.cvgai.app.core.a11y.MockBadge
import com.cvgai.app.core.a11y.PageScaffold
import com.cvgai.app.core.a11y.SectionHeader
import com.cvgai.app.core.a11y.StatePanel
import com.cvgai.app.core.i18n.LocalePolicy
import com.cvgai.app.core.state.AppState

@Composable
fun OnboardingScreen(
    state: AppState,
    onLanguageChange: (String?) -> Unit,
    onStart: () -> Unit
) {
    PageScaffold(
        titleRes = R.string.onboarding_title,
        summaryRes = R.string.onboarding_summary
    ) {
        SectionHeader(R.string.onboarding_lang_label)
        ChoiceRow(
            text = stringResource(R.string.onboarding_lang_system),
            selected = state.languageTag == null,
            onClick = { onLanguageChange(null) }
        )
        ChoiceRow(
            text = stringResource(R.string.onboarding_lang_zh),
            selected = state.languageTag == LocalePolicy.TAG_ZH,
            onClick = { onLanguageChange(LocalePolicy.TAG_ZH) }
        )
        ChoiceRow(
            text = stringResource(R.string.onboarding_lang_en),
            selected = state.languageTag == LocalePolicy.TAG_EN,
            onClick = { onLanguageChange(LocalePolicy.TAG_EN) }
        )

        StatePanel(
            titleRes = R.string.onboarding_a11y_title,
            bodyRes = R.string.onboarding_a11y_body
        )

        MockBadge()
        ActionButton(textRes = R.string.onboarding_start, onClick = onStart)
    }
}

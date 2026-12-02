package com.cvgai.app.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.cvgai.app.R
import com.cvgai.app.core.a11y.ActionButton
import com.cvgai.app.core.a11y.ChoiceRow
import com.cvgai.app.core.a11y.InfoRow
import com.cvgai.app.core.a11y.LiveStatus
import com.cvgai.app.core.a11y.MockBadge
import com.cvgai.app.core.a11y.PageScaffold
import com.cvgai.app.core.a11y.SectionHeader
import com.cvgai.app.core.a11y.StatePanel
import com.cvgai.app.core.i18n.LocalePolicy
import com.cvgai.app.core.state.AppState

@Composable
fun SettingsScreen(
    state: AppState,
    onBack: () -> Unit,
    onLanguageChange: (String?) -> Unit,
    onDarkThemeChange: (Boolean?) -> Unit,
    onFontScaleChange: (Float?) -> Unit,
    onClearData: () -> Unit
) {
    PageScaffold(
        titleRes = R.string.settings_title,
        summaryRes = R.string.settings_summary,
        onBack = onBack
    ) {
        SectionHeader(R.string.settings_language)
        ChoiceRow(
            text = stringResource(R.string.settings_lang_system),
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

        SectionHeader(R.string.settings_theme)
        ChoiceRow(
            text = stringResource(R.string.settings_theme_system),
            selected = state.darkTheme == null,
            onClick = { onDarkThemeChange(null) }
        )
        ChoiceRow(
            text = stringResource(R.string.settings_theme_light),
            selected = state.darkTheme == false,
            onClick = { onDarkThemeChange(false) }
        )
        ChoiceRow(
            text = stringResource(R.string.settings_theme_dark),
            selected = state.darkTheme == true,
            onClick = { onDarkThemeChange(true) }
        )

        SectionHeader(R.string.settings_font)
        ChoiceRow(
            text = stringResource(R.string.settings_font_system),
            selected = state.fontScale == null,
            onClick = { onFontScaleChange(null) }
        )
        ChoiceRow(
            text = stringResource(R.string.settings_font_normal),
            selected = state.fontScale == 1.0f,
            onClick = { onFontScaleChange(1.0f) }
        )
        ChoiceRow(
            text = stringResource(R.string.settings_font_large),
            selected = state.fontScale == 1.3f,
            onClick = { onFontScaleChange(1.3f) }
        )
        ChoiceRow(
            text = stringResource(R.string.settings_font_huge),
            selected = state.fontScale == 2.0f,
            onClick = { onFontScaleChange(2.0f) }
        )

        StatePanel(
            titleRes = R.string.settings_a11y_title,
            bodyRes = R.string.settings_a11y_body
        )

        SectionHeader(R.string.settings_data_title)
        ActionButton(textRes = R.string.settings_data_clear, onClick = onClearData)
        if (state.dataCleared) {
            LiveStatus(stringResource(R.string.settings_data_cleared))
        }

        StatePanel(
            titleRes = R.string.settings_privacy_title,
            bodyRes = R.string.settings_privacy_body
        )

        // 只给帮助文本，不在应用内接管代理；用户按说明在 v2rayNG 等工具里自行分流。
        var vpnHelpExpanded by remember { mutableStateOf(false) }
        SectionHeader(R.string.settings_vpn_title)
        ActionButton(
            textRes = if (vpnHelpExpanded) R.string.settings_vpn_hide else R.string.settings_vpn_show,
            onClick = { vpnHelpExpanded = !vpnHelpExpanded }
        )
        if (vpnHelpExpanded) {
            StatePanel(
                titleRes = R.string.settings_vpn_title,
                bodyRes = R.string.settings_vpn_body
            )
        }

        SectionHeader(R.string.settings_about_title)
        InfoRow(
            label = stringResource(R.string.settings_about_title),
            value = stringResource(R.string.settings_about_body)
        )
        InfoRow(
            label = stringResource(R.string.app_name),
            value = stringResource(R.string.settings_version_value)
        )
        MockBadge()
    }
}

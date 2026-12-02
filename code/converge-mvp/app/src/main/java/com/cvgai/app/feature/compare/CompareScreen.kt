package com.cvgai.app.feature.compare

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.res.stringResource
import com.cvgai.app.R
import com.cvgai.app.core.a11y.BulletRow
import com.cvgai.app.core.a11y.MockBadge
import com.cvgai.app.core.a11y.PageScaffold
import com.cvgai.app.core.a11y.SectionHeader
import com.cvgai.app.core.state.AppState
import com.cvgai.app.data.mock.MockRepository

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
        MockRepository.compareGroups.forEach { group ->
            SectionHeader(group.titleRes)
            group.items.forEach { itemRes ->
                key(itemRes) { BulletRow(stringResource(itemRes)) }
            }
        }
        MockBadge()
    }
}

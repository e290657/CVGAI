package com.cvgai.app.core.a11y

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.cvgai.app.R

/**
 * 页面骨架：标题 heading + 进页焦点 + 首屏摘要 + 可滚动内容。
 * 硬规则：每页必须有标题语义；进页焦点落标题；摘要一行读完。
 */
@Composable
fun PageScaffold(
    @StringRes titleRes: Int,
    @StringRes summaryRes: Int,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val titleFocus = remember { FocusRequester() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (onBack != null) {
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(stringResource(R.string.common_back))
            }
        }
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { heading() }
                .focusRequester(titleFocus)
                .focusable()
                .testTag(TestTags.PAGE_TITLE)
        )
        Text(
            text = stringResource(summaryRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        content()

        if (onBack != null) {
            TextButton(
                onClick = onBack,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.common_back_bottom))
            }
        }
    }

    LaunchedEffect(Unit) { titleFocus.requestFocus() }
}

@Composable
fun SectionHeader(@StringRes textRes: Int) {
    SectionHeaderText(stringResource(textRes))
}

@Composable
fun SectionHeaderText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .semantics { heading() }
    )
}

/**
 * 一行一条语义：整行合并为单个可聚焦节点，朗读"名称 值 状态"。
 */
@Composable
fun InfoRow(
    label: String,
    value: String,
    status: String? = null,
    onClickLabel: String? = null,
    onClick: (() -> Unit)? = null
) {
    val rowModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 56.dp)
        .background(MaterialTheme.colorScheme.surfaceVariant)
        .semantics(mergeDescendants = true) { }
        .then(
            if (onClick != null) {
                Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick)
            } else {
                Modifier.focusable()
            }
        )
        .padding(horizontal = 16.dp, vertical = 12.dp)

    Row(modifier = rowModifier, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.titleMedium)
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (status != null) {
            Text(text = status, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun ActionButton(
    @StringRes textRes: Int,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val label = stringResource(textRes)
    val unavailable = stringResource(R.string.common_unavailable)
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            // 读屏 tab 导航需要内容描述；不能用 mergeDescendants，否则会把 clickable 语义合并掉，
            // 导致 uiautomator/读屏看到 clickable=false、focusable=false，tab 直接跳过按钮。
            .focusable(true)
            .semantics {
                contentDescription = label
                if (!enabled) stateDescription = unavailable
            }
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun StatePanel(
    @StringRes titleRes: Int,
    @StringRes bodyRes: Int,
    @StringRes actionRes: Int? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            stringResource(bodyRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (actionRes != null && onAction != null) {
            ActionButton(textRes = actionRes, onClick = onAction)
        }
    }
}

/** 单选行：整行可点，朗读"名称 已选中/未选中"。 */
@Composable
fun ChoiceRow(
    text: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val stateText = stringResource(if (selected) R.string.common_selected else R.string.common_unselected)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) { stateDescription = stateText }
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null, modifier = Modifier.clearAndSetSemantics { })
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

/** 多选行：整行可点，朗读"名称 已选中/未选中"。 */
@Composable
fun ToggleRow(
    text: String,
    checked: Boolean,
    onClick: () -> Unit
) {
    val stateText = stringResource(if (checked) R.string.common_selected else R.string.common_unselected)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) { stateDescription = stateText }
            .toggleable(
                value = checked,
                role = Role.Checkbox,
                onValueChange = { onClick() }
            )
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.clearAndSetSemantics { })
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}

/** 单条要点：整行一条语义，可聚焦逐条朗读。 */
@Composable
fun BulletRow(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) { }
            .focusable()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

@Composable
fun MockBadge(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.common_mock_badge),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.tertiary,
        textAlign = TextAlign.Start,
        modifier = modifier
    )
}

/**
 * 状态播报：polite，供状态变化时被读屏读到；同一事件禁与 announce 并用。
 */
@Composable
fun LiveStatus(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
    )
}

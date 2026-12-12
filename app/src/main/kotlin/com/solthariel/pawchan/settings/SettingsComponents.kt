package com.solthariel.pawchan.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solthariel.pawchan.core.ui.CompactSlider
import com.solthariel.pawchan.core.ui.DialogChoiceRow
import kotlin.math.roundToInt
import com.solthariel.pawchan.R.string as L

/** Группы используют те же отступы и спокойную заливку, что и список досок. */
@Composable
internal fun SettingsGroupCard(group: SettingsGroup) {
    SettingsGroupHeading(group.title)
    SettingsGroupFrame {
        group.items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = SETTINGS_ROW_EDGE))
            SettingsItemRow(item)
        }
    }
}

@Composable
internal fun SettingsItemRow(item: SettingsItem) {
    when (item) {
        is SettingsItem.Toggle -> {
            SettingsToggleRow(item)
        }

        is SettingsItem.Choice -> {
            ChoiceRow(item)
        }

        is SettingsItem.Scale -> {
            ScaleRow(item)
        }

        is SettingsItem.Action -> {
            ActionRow(item)
        }

        is SettingsItem.Custom -> {
            item.content()
        }
    }
}

/** Строка из 0.1.48; описание всегда в одну строку, лишнее обрезается многоточием. */
@Composable
internal fun SettingsRow(
    title: String,
    summary: String?,
    titleColor: Color = Color.Unspecified,
    onClick: (() -> Unit)?,
    toggleState: Boolean? = null,
    trailing: @Composable () -> Unit = {},
) {
    val interaction =
        when {
            toggleState != null -> Modifier.toggleable(toggleState, role = Role.Switch) { onClick?.invoke() }
            onClick != null -> Modifier.clickable(onClick = onClick)
            else -> Modifier
        }
    ListItem(
        headlineContent = { Text(title, color = titleColor) },
        supportingContent = summary?.let { text -> { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        trailingContent = trailing,
        modifier = Modifier.fillMaxWidth().then(interaction),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Composable
private fun ChoiceRow(item: SettingsItem.Choice) {
    var open by remember { mutableStateOf(false) }
    SettingsValueRow(item.title, item.options.getOrNull(item.selected)) { open = true }
    if (open) {
        com.solthariel.pawchan.core.ui.AppAlertDialog(
            onDismissRequest = { open = false },
            title = { CenteredDialogTitle(item.title) },
            text = {
                Column(Modifier.selectableGroup()) {
                    item.hint?.let { ChoiceHint(it) }
                    item.options.forEachIndexed { index, option ->
                        DialogChoiceRow(option, index == item.selected, {
                            item.onSelect(index)
                            open = false
                        })
                    }
                }
            },
        )
    }
}

@Composable
private fun ChoiceHint(text: String) {
    Text(
        text,
        Modifier.padding(bottom = 8.dp).testTag("settings-choice-hint"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** Ползунок с живым примером: значение сохраняется, когда палец отпущен. */
@Composable
private fun ScaleRow(item: SettingsItem.Scale) {
    val res = LocalResources.current

    var value by remember(item.value) { mutableFloatStateOf(item.value.toFloat()) }
    val current = value.roundToInt()
    Column(Modifier.padding(horizontal = SETTINGS_ROW_EDGE, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                settingsScaleLabel(current, item.unit),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        CompactSlider(
            label = item.title,
            value = value,
            onValueChange = { value = it },
            onValueChangeFinished = { item.onChange(current) },
            valueRange = item.range.first.toFloat()..item.range.last.toFloat(),
            steps = (item.range.last - item.range.first - 1).coerceAtLeast(0),
        )
        if (item.preview) {
            Text(
                res.getString(L.ui_post_text_example),
                fontSize = current.sp,
                lineHeight = (current * PREVIEW_LINE_HEIGHT).sp,
            )
        }
    }
}

@Composable
private fun ActionRow(item: SettingsItem.Action) {
    SettingsRow(
        item.title,
        item.summary,
        titleColor = if (item.danger) MaterialTheme.colorScheme.error else Color.Unspecified,
        onClick = item.onClick,
    )
}

internal val SETTINGS_DOUBLE_ROW_HEIGHT = 72.dp

private const val PREVIEW_LINE_HEIGHT = 1.35f

internal fun settingsScaleLabel(
    value: Int,
    unit: String,
): String = "$value $unit"

/** Значение выбора всегда стоит под названием: строка не меняет вид от длины текста. */
@Composable
internal fun SettingsValueRow(
    title: String,
    value: String?,
    onClick: () -> Unit,
) {
    SettingsRow(title, value, onClick = onClick)
}

/** Заголовок диалога: по центру окна, как у всех окон. Тег нужен тестам. */
@Composable
internal fun CenteredDialogTitle(text: String) {
    Text(text, Modifier.fillMaxWidth().testTag(DIALOG_TITLE_TAG), textAlign = TextAlign.Center)
}

internal const val DIALOG_TITLE_TAG = "dialog-title"

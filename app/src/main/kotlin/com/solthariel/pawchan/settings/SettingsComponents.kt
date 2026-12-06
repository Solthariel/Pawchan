package com.solthariel.pawchan.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solthariel.pawchan.core.ui.CompactSlider
import com.solthariel.pawchan.core.ui.russianPlural
import kotlin.math.roundToInt
import com.solthariel.pawchan.R.string as L

/** Группы используют те же отступы и спокойную заливку, что и список досок. */
@Composable
internal fun SettingsGroupCard(group: SettingsGroup) {
    SettingsGroupHeading(group.title)
    SettingsGroupFrame {
        group.items.forEachIndexed { index, item ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            SettingsItemRow(item)
        }
    }
}

@Composable
internal fun SettingsItemRow(item: SettingsItem) {
    when (item) {
        is SettingsItem.Toggle -> {
            SettingsRow(
                item.title,
                item.summary,
                onClick = { item.onChange(!item.checked) },
                toggleState = item.checked,
            ) {
                com.solthariel.pawchan.core.ui
                    .CompactSwitch(checked = item.checked, onCheckedChange = item.onChange)
            }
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
            title = { RadioDialogTitle(item.title) },
            text = {
                Column(Modifier.selectableGroup()) {
                    item.options.forEachIndexed { index, option ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .selectable(index == item.selected, role = Role.RadioButton) {
                                    item.onSelect(index)
                                    open = false
                                }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = index == item.selected,
                                onClick = null,
                                modifier = Modifier.size(RADIO_BOX_SIZE),
                            )
                            Text(option, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
        )
    }
}

/** Ползунок с живым примером: значение сохраняется, когда палец отпущен. */
@Composable
private fun ScaleRow(item: SettingsItem.Scale) {
    val res = LocalResources.current

    var value by remember(item.value) { mutableFloatStateOf(item.value.toFloat()) }
    val current = value.roundToInt()
    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(item.title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(
                if (current == item.range.last && item.endLabel != null) {
                    item.endLabel
                } else {
                    settingsScaleLabel(current, item.unit)
                },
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
): String = if (unit == "строк") russianPlural(value, "строки", "строк", "строк") else "$value $unit"

/** Короткое значение выбора стоит справа в строке, длинное остаётся описанием под названием. */
@Composable
internal fun SettingsValueRow(
    title: String,
    value: String?,
    onClick: () -> Unit,
) {
    if (value != null && value.length <= SHORT_VALUE_LENGTH) {
        SettingsRow(title, null, onClick = onClick) {
            Text(
                value,
                Modifier.widthIn(max = VALUE_MAX_WIDTH),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        SettingsRow(title, value, onClick = onClick)
    }
}

private const val SHORT_VALUE_LENGTH = 22
private val VALUE_MAX_WIDTH = 168.dp

/** Кружок радиокнопки (20 dp) стоит по центру клетки 48 dp, поэтому его левый край правее края строки. */
internal val RADIO_BOX_SIZE = 48.dp
private val RADIO_RING_SIZE = 20.dp
internal val RADIO_RING_INSET = (RADIO_BOX_SIZE - RADIO_RING_SIZE) / 2

/** Строки ListItem в Material 3 начинаются в 16 dp от края. */
internal val LIST_ITEM_INSET = 16.dp

/** Заголовок диалога, чьи строки начинаются правее края (свой отступ или кружок): стоит над их левым краем. */
@Composable
internal fun InsetDialogTitle(
    text: String,
    inset: Dp,
) {
    Text(text, Modifier.padding(start = inset).testTag(INSET_DIALOG_TITLE_TAG))
}

/** Заголовок диалога со списком радиокнопок: начинается над левым краем кружков, а не левее них. */
@Composable
internal fun RadioDialogTitle(text: String) {
    InsetDialogTitle(text, RADIO_RING_INSET)
}

internal const val INSET_DIALOG_TITLE_TAG = "inset-dialog-title"

package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/*
 * Строки всплывающих окон по общему стандарту: видимый край кружка, текста, переключателя и значков стоит ровно
 * на краю содержимого окна (AppDialogStyle.contentPadding с обеих сторон), а не на краю их клетки нажатия.
 */

/** Выбор одного из вариантов: кружок своим краем на краю содержимого, подпись через [DIALOG_CONTROL_GAP]. */
@Composable
fun DialogChoiceRow(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = DIALOG_ROW_MIN_HEIGHT)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .testTag(DIALOG_CHOICE_ROW_TAG),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null, modifier = Modifier.size(CONTROL_CELL).offset(x = -CONTROL_FIELD))
        Text(
            text,
            Modifier.weight(1f).padding(start = CONTROL_TEXT_PADDING),
            style = MaterialTheme.typography.bodyLarge,
        )
        trailing?.invoke()
    }
}

/** Включатель: подпись от левого края, переключатель своим краем на правом краю содержимого. */
@Composable
fun DialogSwitchRow(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = DIALOG_ROW_MIN_HEIGHT)
            .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
            .testTag(DIALOG_SWITCH_ROW_TAG),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f).padding(end = DIALOG_CONTROL_GAP), style = MaterialTheme.typography.bodyLarge)
        CompactSwitch(checked, Modifier.offset(x = SWITCH_TRACK_FIELD))
    }
}

/**
 * Значки-кнопки в конце строки (глаз, стрелки, «ещё»): у кнопки 48 dp поле вокруг значка 24 dp, группа выносит
 * его за край. С [lastIcon] нарисованный правый край последнего значка (а не его клетка) стоит на правом краю
 * содержимого; без него на краю стоит клетка.
 */
@Composable
fun DialogTrailingIcons(
    modifier: Modifier = Modifier,
    lastIcon: UiIconKind? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val outside = ICON_BUTTON_FIELD + (lastIcon?.glyphInset()?.end ?: 0f).dp
    Row(
        modifier.offset(x = outside).testTag(DIALOG_TRAILING_ICONS_TAG),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Строки окна не ниже клетки нажатия. */
val DIALOG_ROW_MIN_HEIGHT = 48.dp

/** Видимый размер кружка выбора. */
val DIALOG_CONTROL_SIZE = 20.dp

/** Зазор между видимым кружком или переключателем и подписью. */
val DIALOG_CONTROL_GAP = 16.dp

/** Где начинается подпись у строки с кружком: от края содержимого. */
val DIALOG_CONTROL_TEXT_START = DIALOG_CONTROL_SIZE + DIALOG_CONTROL_GAP

/** Пустое поле вокруг значка внутри кнопки 48 dp. */
val ICON_BUTTON_FIELD = 12.dp

const val DIALOG_CHOICE_ROW_TAG = "dialog-choice-row"
const val DIALOG_SWITCH_ROW_TAG = "dialog-switch-row"
const val DIALOG_TRAILING_ICONS_TAG = "dialog-trailing-icons"

/** Кружок Material рисуется в клетке 24 dp с полем 2 dp: клетку сдвигаем на поле, край кружка встаёт на край. */
private val CONTROL_CELL = 24.dp
private val CONTROL_FIELD = 2.dp

/** Клетка кружка занимает 24 dp разметки: подпись встаёт на [DIALOG_CONTROL_TEXT_START] от края. */
private val CONTROL_TEXT_PADDING = DIALOG_CONTROL_TEXT_START - CONTROL_CELL

/** CompactSwitch рисует дорожку 40 dp в клетке 48 dp: по 4 dp поля с каждой стороны. */
val SWITCH_TRACK_FIELD = 4.dp

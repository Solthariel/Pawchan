package com.solthariel.pawchan.composer

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp

/**
 * Окно по центру экрана, а клавиатура его не двигает: оно уходит вверх только на столько, на сколько иначе
 * перекрылось бы клавиатурой. Раньше окно центрировалось над клавиатурой и ездило вслед за её анимацией.
 */
internal fun Modifier.centeredAboveKeyboard(keyboard: Dp): Modifier =
    layout { measurable, constraints ->
        val limit = (constraints.maxHeight - keyboard.roundToPx()).coerceAtLeast(0)
        val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = limit))
        layout(constraints.maxWidth, constraints.maxHeight) {
            val top = modalTop(constraints.maxHeight, placeable.height, constraints.maxHeight - limit)
            placeable.place((constraints.maxWidth - placeable.width) / 2, top)
        }
    }

/** Верх окна высотой [height] в области [area]: по центру, но не ниже верха клавиатуры высотой [keyboard]. */
internal fun modalTop(
    area: Int,
    height: Int,
    keyboard: Int,
): Int = minOf((area - height) / 2, area - keyboard - height).coerceAtLeast(0)

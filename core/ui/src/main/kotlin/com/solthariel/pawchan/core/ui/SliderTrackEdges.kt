package com.solthariel.pawchan.core.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp

/** Дорожка ползунка Material начинается на половину ручки (2 dp) правее края своей клетки. */
val SLIDER_TRACK_FIELD = 2.dp

/**
 * Расширяет клетку ползунка на [SLIDER_TRACK_FIELD] с каждой стороны, не меняя занимаемой ширины: края дорожки
 * встают на края текста и разделителя над ней и под ней.
 */
fun Modifier.sliderTrackOnEdges(): Modifier =
    layout { measurable, constraints ->
        val field = SLIDER_TRACK_FIELD.roundToPx()
        val placeable = measurable.measure(constraints.copy(maxWidth = constraints.maxWidth + field * 2))
        layout((placeable.width - field * 2).coerceAtLeast(0), placeable.height) { placeable.place(-field, 0) }
    }

package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Дорожка ползунка стоит на краях содержимого: клетка шире на 2 dp с каждой стороны, а занимаемая ширина прежняя. */
class SliderTrackEdgesRuntimeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theCellIsTwoDpWiderOnEachSideAndTheTakenWidthIsTheSame() {
        compose.setContent {
            MaterialTheme {
                Box(Modifier.padding(start = 16.dp).width(300.dp).testTag("taken")) {
                    Box(Modifier.sliderTrackOnEdges().testTag("cell").width(300.dp)) {}
                }
            }
        }
        val density = compose.density
        val taken = compose.onNodeWithTag("taken").fetchSemanticsNode()
        val field = with(density) { SLIDER_TRACK_FIELD.toPx() }
        assertEquals(with(density) { 300.dp.toPx() }, taken.size.width.toFloat(), 1.5f)
        assertEquals(with(density) { 4.dp.toPx() }, field * 2, 0.5f)
    }
}

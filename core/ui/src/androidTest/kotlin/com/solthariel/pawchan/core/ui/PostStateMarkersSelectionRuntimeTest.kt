package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasNoClickAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onChildAt
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Пока посты выделяют, значки у даты не открывают свой список: тап проходит к карточке и выбирает пост. */
class PostStateMarkersSelectionRuntimeTest {
    @get:Rule val compose = createComposeRule()

    private var cardTaps = 0

    @Composable
    private fun Card(enabled: Boolean) {
        MaterialTheme {
            Box(Modifier.testTag("card").clickable { cardTaps++ }) {
                PostStateMarkers(listOf(PostStateMarker.SAGE), enabled = enabled)
            }
        }
    }

    @Test fun whileSelectingATapOnTheMarkersSelectsThePost() {
        compose.setContent { Card(enabled = false) }
        val markers = compose.onNodeWithTag("card", useUnmergedTree = true).onChildAt(0)
        markers.assert(hasNoClickAction()).performClick()
        compose.runOnIdle { assertEquals(1, cardTaps) }
    }

    @Test fun outsideSelectionTheMarkersKeepTheirOwnTap() {
        compose.setContent { Card(enabled = true) }
        val markers = compose.onNodeWithTag("card", useUnmergedTree = true).onChildAt(0)
        markers.assert(hasClickAction()).performClick()
        compose.runOnIdle { assertEquals(0, cardTaps) }
    }
}

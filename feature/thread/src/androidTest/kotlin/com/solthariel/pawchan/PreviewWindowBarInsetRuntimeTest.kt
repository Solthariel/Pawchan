package com.solthariel.pawchan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.LocalBottomOverlayStripLift
import com.solthariel.pawchan.domain.settings.ThemePreference
import com.solthariel.pawchan.thread.PreviewWindowFrame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Окно предпросмотра без полоски быстрых вкладок стоит как прежде, с полоской уменьшается на её высоту. */
class PreviewWindowBarInsetRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun theWindowEndsAboveTheStripAndOnlyShrinksWhenTheStripAppears() {
        val lift = mutableStateOf(0.dp)
        compose.setContent {
            ThreadTestTheme(ThemePreference.DARK) {
                CompositionLocalProvider(LocalBottomOverlayStripLift provides lift.value) {
                    Box(Modifier.fillMaxSize().testTag("root")) {
                        PreviewWindowFrame({}) { Box(Modifier.fillMaxWidth().height(4000.dp)) }
                    }
                }
            }
        }
        val root = compose.onNodeWithTag("root").fetchSemanticsNode().boundsInRoot
        val without = compose.onNodeWithTag("preview-active").fetchSemanticsNode().boundsInRoot
        lift.value = STRIP
        compose.waitForIdle()
        val with = compose.onNodeWithTag("preview-active").fetchSemanticsNode().boundsInRoot
        val limit = root.bottom - px(STRIP)
        assertTrue("card ends above the strip: ${with.bottom} <= $limit", with.bottom <= limit + 1f)
        val message = "the window shrinks, it does not grow: ${with.height} <= ${without.height}"
        assertTrue(message, with.height <= without.height)
    }

    private fun px(value: Dp): Float = with(compose.density) { value.toPx() }

    private companion object {
        val STRIP = 40.dp
    }
}

package com.solthariel.pawchan.media

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MediaBackdropRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun normalBackdropIsNinetyPercentBlack() {
        compose.setContent {
            val scope = rememberCoroutineScope()
            val motion = remember { ImageViewerMotion(scope) }
            Box(Modifier.size(40.dp).testTag("backdrop").background(Color.White)) { MediaBackdrop(motion) }
        }
        val pixels = compose.onNodeWithTag("backdrop").captureToImage().toPixelMap()
        assertEquals(0.1f, pixels[pixels.width / 2, pixels.height / 2].red, 0.02f)
    }

    @Test fun openingOverlayDoesNotDrawASecondBackdrop() {
        compose.setContent {
            val scope = rememberCoroutineScope()
            val motion = remember { ImageViewerMotion(scope) }
            Box(Modifier.size(40.dp).testTag("backdrop").background(Color.White)) {
                CompositionLocalProvider(LocalOpeningBackdropActive provides true) { MediaBackdrop(motion) }
            }
        }
        val pixels = compose.onNodeWithTag("backdrop").captureToImage().toPixelMap()
        assertEquals(1f, pixels[pixels.width / 2, pixels.height / 2].red, 0.02f)
    }
}

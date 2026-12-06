package com.solthariel.pawchan.media

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.domain.settings.MediaPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MediaOpeningRuntimeTest {
    @get:Rule val compose =
        createComposeRule(
            effectContext = TestMotionDurationScale,
        )

    @Test
    fun viewerBecomesInteractiveAfterOpeningAnimation() = assertBecomesInteractiveAfterOpening(image("one"))

    @Test
    fun videoUsesTheSameOpeningTransitionAsAnImage() = assertBecomesInteractiveAfterOpening(video("clip"))

    @Test
    fun missingOrWrongOriginOpensViewerNormally() {
        val item = image("one")
        val store = MediaThumbnailOriginStore().apply { put(snapshot(image("different"))) }
        compose.setContent {
            CompositionLocalProvider(LocalMediaThumbnailOrigin provides store) {
                MediaImageOpening(item) { Text("Viewer", Modifier.testTag("viewer")) }
            }
        }
        compose.onNodeWithTag("viewer").assertIsDisplayed()
    }

    @Test
    fun matchingPreviewAndViewerStayBrightDuringTheCrossfade() {
        compose.mainClock.autoAdvance = false
        val item = image("one")
        val origin = snapshot(item)
        origin.bitmap.eraseColor(android.graphics.Color.RED)
        val store = MediaThumbnailOriginStore().apply { put(origin) }
        compose.setContent {
            Box(Modifier.fillMaxSize().testTag("stage").background(Color.White)) {
                CompositionLocalProvider(LocalMediaThumbnailOrigin provides store) {
                    MediaImageOpening(item) { Box(Modifier.fillMaxSize().background(Color.Red)) }
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(125)
        val pixels = compose.onNodeWithTag("stage").captureToImage().toPixelMap()
        val red = pixels[pixels.width / 2, pixels.height / 2].red
        assertTrue("Identical images should not darken during the handoff: $red", red > 0.95f)
    }

    @Test
    fun disabledAnimationOpensImmediatelyButKeepsTheClickedPreview() {
        compose.mainClock.autoAdvance = false
        val item = image("one")
        val snapshot = snapshot(item)
        val store = MediaThumbnailOriginStore().apply { put(snapshot) }
        var shownBitmap: Bitmap? = null
        compose.setContent {
            CompositionLocalProvider(
                LocalMediaThumbnailOrigin provides store,
                LocalMediaPreferences provides
                    MediaPreferences(
                        images =
                            com.solthariel.pawchan.domain.settings
                                .ImagePreferences(animateOpening = false),
                    ),
            ) {
                MediaImageOpening(item) {
                    shownBitmap = LocalOpeningOrigin.current?.bitmap
                    Text("Viewer", Modifier.testTag("viewer"))
                }
            }
        }
        compose.onNodeWithTag("viewer").assertIsDisplayed()
        compose.runOnIdle { assertSame(snapshot.bitmap, shownBitmap) }
    }

    @Test
    fun clickedThumbnailCanSupplyItsOwnBitmapWithoutASecondCache() {
        val item =
            image("one").copy(
                source = MediaAttachmentSource("one", "one.jpg", "https://example.org/one.jpg", "https://example.org/thumb.jpg"),
            )
        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val store = MediaThumbnailOriginStore()
        compose.setContent {
            CompositionLocalProvider(LocalMediaThumbnailOrigin provides store) {
                val origin = rememberMediaThumbnailOrigin(item, loader = null, corner = 8.dp)
                Box(
                    Modifier
                        .fillMaxSize()
                        .onGloballyPositioned(origin::place)
                        .clickable { origin.capture(bitmap = bitmap) }
                        .testTag("thumb"),
                )
            }
        }
        compose.onNodeWithTag("thumb").performClick()
        compose.runOnIdle { assertSame(bitmap, store.take(item)?.bitmap) }
    }

    /** The clicked preview grows into the viewer: input is blocked while it runs and reaches the viewer after it. */
    private fun assertBecomesInteractiveAfterOpening(item: MediaAttachmentUi) {
        compose.mainClock.autoAdvance = false
        val store = MediaThumbnailOriginStore().apply { put(snapshot(item)) }
        var clicks = 0
        compose.setContent {
            CompositionLocalProvider(LocalMediaThumbnailOrigin provides store) {
                MediaImageOpening(item) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Button(onClick = { clicks++ }, modifier = Modifier.testTag("viewer")) { Text("Viewer") }
                    }
                }
            }
        }
        // Let layout report non-zero viewer bounds and start the controlled animation.
        compose.mainClock.advanceTimeByFrame()
        compose.onRoot().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(0, clicks) }
        // Advance the virtual clock by the transition duration, not a wall-clock sleep.
        compose.mainClock.advanceTimeBy(250)
        compose.mainClock.advanceTimeByFrame()
        compose.onNodeWithTag("viewer").assertIsDisplayed()
        compose.onRoot().performTouchInput { click(center) }
        compose.runOnIdle { assertEquals(1, clicks) }
    }

    private fun video(id: String): MediaAttachmentUi =
        image(id).copy(
            source =
                MediaAttachmentSource(
                    id,
                    "$id.mp4",
                    "https://example.org/$id.mp4",
                    "https://example.org/$id-thumb.jpg",
                ),
            viewer = AttachmentViewer.VIDEO,
        )

    private fun image(id: String): MediaAttachmentUi =
        MediaAttachmentUi(
            source = MediaAttachmentSource(id, "$id.jpg", "https://example.org/$id.jpg", null),
            byteSize = null,
            viewer = AttachmentViewer.IMAGE,
        )

    private fun snapshot(item: MediaAttachmentUi): MediaThumbnailSnapshot =
        MediaThumbnailSnapshot(
            key = item.thumbnailKey(),
            bounds = Rect(0f, 0f, 1_000f, 1_000f),
            cornerPx = 8f,
            bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888),
        )

    private object TestMotionDurationScale : MotionDurationScale {
        override val scaleFactor = 1f
    }
}

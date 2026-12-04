package com.solthariel.pawchan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import com.solthariel.pawchan.media.AttachmentViewer
import com.solthariel.pawchan.media.ImageViewerMotion
import com.solthariel.pawchan.media.MediaAttachmentSource
import com.solthariel.pawchan.media.MediaAttachmentUi
import com.solthariel.pawchan.media.MediaNeighborPages
import com.solthariel.pawchan.media.MediaViewerNavigation
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Листание: страница соседнего видео без готового превью показывает заглушку, а не чей-то кадр. */
class VideoNeighborPageRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun nextVideoPageWithoutThumbnailShowsTheNeutralPlaceholder() {
        val loader = ImageLoader.Builder(InstrumentationRegistry.getInstrumentation().targetContext).build()
        val next =
            MediaAttachmentUi(
                source = MediaAttachmentSource("next", "next.mp4", "https://example.test/next.mp4", null),
                byteSize = null,
                viewer = AttachmentViewer.VIDEO,
            )
        try {
            compose.setContent {
                val scope = rememberCoroutineScope()
                val context = LocalContext.current
                val motion =
                    remember {
                        // Завершённый свайп: следующая страница сдвинута на ширину страницы и стоит по центру.
                        ImageViewerMotion(scope, context).also { it.frame(shift = Offset(-it.pageExtent, 0f)) }
                    }
                Box(Modifier.fillMaxSize().testTag("pages")) {
                    MediaNeighborPages(MediaViewerNavigation(nextItem = next), loader, motion)
                }
            }
            compose.onNodeWithContentDescription("Загрузка видео").assertIsDisplayed()
            val pixels = compose.onNodeWithTag("pages").captureToImage().toPixelMap()
            val corner = pixels[pixels.width / 4, pixels.height / 4]
            assertTrue(corner.red + corner.green + corner.blue > 0f)
        } finally {
            loader.shutdown()
        }
    }
}

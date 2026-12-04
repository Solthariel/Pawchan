package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.solthariel.pawchan.domain.model.MediaKind
import com.solthariel.pawchan.media.AttachmentViewer
import com.solthariel.pawchan.media.MediaAttachmentSource
import com.solthariel.pawchan.media.MediaAttachmentUi
import com.solthariel.pawchan.media.MediaContextMenu
import com.solthariel.pawchan.media.MediaMenuActions
import com.solthariel.pawchan.media.MediaMenuPlace
import com.solthariel.pawchan.media.MediaMenuRequest
import com.solthariel.pawchan.media.MediaViewerMenu
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MediaMenuDecoderRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun decoderToggleHasAnIconLikeTheOtherEntries() {
        val video =
            MediaAttachmentUi(
                MediaAttachmentSource("a", "a.mp4", "https://example.invalid/a.mp4", null),
                null,
                AttachmentViewer.VIDEO,
                MediaKind.VIDEO,
            )
        val viewer = MediaViewerMenu(anchored = true, softwareDecoder = false)
        val request = MediaMenuRequest(video, MediaMenuPlace.VIEWER, viewer)
        val actions = MediaMenuActions({}, {}, null, {}, {})
        compose.setContent { MaterialTheme { MediaContextMenu(request, actions, onClose = {}) } }
        // Подпись начинается там же, где у пунктов со значком: значок и отступ стоят перед ней.
        val decoder = compose.onNodeWithText("Программный декодер", useUnmergedTree = true).fetchSemanticsNode()
        val download = compose.onNodeWithText("Скачать файл", useUnmergedTree = true).fetchSemanticsNode()
        assertEquals(download.boundsInRoot.left, decoder.boundsInRoot.left, 1f)
    }
}

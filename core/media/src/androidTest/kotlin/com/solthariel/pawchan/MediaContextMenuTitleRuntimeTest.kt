package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import com.solthariel.pawchan.core.ui.APP_MENU_TITLE_TAG
import com.solthariel.pawchan.domain.model.MediaKind
import com.solthariel.pawchan.media.AttachmentViewer
import com.solthariel.pawchan.media.MediaAttachmentSource
import com.solthariel.pawchan.media.MediaAttachmentUi
import com.solthariel.pawchan.media.MediaContextMenu
import com.solthariel.pawchan.media.MediaMenuActions
import com.solthariel.pawchan.media.MediaMenuPlace
import com.solthariel.pawchan.media.MediaMenuRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MediaContextMenuTitleRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun fileNameIsCenteredInTheMenu() {
        val file =
            MediaAttachmentUi(
                MediaAttachmentSource("a", ".3.jpg", "https://example.invalid/a.jpg", null),
                null,
                AttachmentViewer.IMAGE,
                MediaKind.IMAGE,
            )
        compose.setContent {
            MaterialTheme {
                MediaContextMenu(MediaMenuRequest(file, MediaMenuPlace.THUMBNAIL), actions(), onClose = {})
            }
        }
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag(APP_MENU_TITLE_TAG).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            assertTrue("Text layout must be available", it(layouts))
        }
        val layout = layouts.single()
        val center = (layout.getLineLeft(0) + layout.getLineRight(0)) / 2
        assertEquals(layout.size.width / 2f, center, 2f)
    }

    private fun actions() =
        MediaMenuActions(
            onDownload = {},
            onCopyLink = {},
            onCopyImage = null,
            onSearch = {},
            onFavorite = {},
        )
}

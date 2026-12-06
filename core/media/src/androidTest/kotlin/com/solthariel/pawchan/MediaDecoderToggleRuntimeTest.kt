package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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

class MediaDecoderToggleRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private var toggles = 0
    private var closed = 0

    @Test fun theBoxShowsTheCurrentDecoderState() {
        show(softwareDecoder = true)
        compose.onNode(isToggleable()).assertIsOn()
    }

    @Test fun theBoxIsOffWhenTheHardwareDecoderIsUsed() {
        show(softwareDecoder = false)
        compose.onNode(isToggleable()).assertIsOff()
    }

    @Test fun tappingTheBoxTogglesOnceAndClosesTheMenu() {
        show(softwareDecoder = false)
        compose.onNode(isToggleable()).performClick()
        compose.runOnIdle {
            assertEquals(1, toggles)
            assertEquals(1, closed)
        }
    }

    @Test fun tappingTheLabelDoesTheSameAsTappingTheBox() {
        show(softwareDecoder = false)
        compose.onNodeWithText("Программный декодер").performClick()
        compose.runOnIdle {
            assertEquals(1, toggles)
            assertEquals(1, closed)
        }
    }

    @Test fun aMenuWithoutDecoderStateHasNoBox() {
        show(softwareDecoder = null)
        compose.onAllNodes(isToggleable()).assertCountEquals(0)
    }

    private fun show(softwareDecoder: Boolean?) {
        val attachment =
            MediaAttachmentUi(
                MediaAttachmentSource("a", "a.mp4", "https://example.invalid/a.mp4", null),
                null,
                AttachmentViewer.VIDEO,
                MediaKind.VIDEO,
            )
        val viewer =
            MediaViewerMenu(
                softwareDecoder = softwareDecoder,
                onSoftwareDecoder = { toggles++ },
                anchored = true,
            )
        val request = MediaMenuRequest(attachment, MediaMenuPlace.VIEWER, viewer)
        val actions = MediaMenuActions({}, {}, null, {}, {})
        compose.setContent { MaterialTheme { MediaContextMenu(request, actions, onClose = { closed++ }) } }
    }
}

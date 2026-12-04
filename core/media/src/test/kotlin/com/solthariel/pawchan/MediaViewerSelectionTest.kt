package com.solthariel.pawchan

import com.solthariel.pawchan.media.AttachmentViewer
import com.solthariel.pawchan.media.MediaAttachmentSource
import com.solthariel.pawchan.media.MediaAttachmentUi
import com.solthariel.pawchan.media.MediaViewerNavigation
import com.solthariel.pawchan.media.MediaViewerSelection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaViewerSelectionTest {
    @Test
    fun previousAndNextFollowAttachmentOrderWithoutWrapping() {
        val items = listOf(attachment("one"), attachment("two"), attachment("three"))
        var selected = ""
        val middle = MediaViewerSelection(items[1], items) { selected = it.id }.navigation()
        assertEquals(2, middle.position)
        assertEquals(3, middle.total)
        middle.previous?.invoke()
        assertEquals("one", selected)
        middle.next?.invoke()
        assertEquals("three", selected)
        assertNull(MediaViewerSelection(items[0], items) {}.navigation().previous)
        assertNull(MediaViewerSelection(items[2], items) {}.navigation().next)
    }

    @Test
    fun missingSelectionCannotSkipToAnUnrelatedFirstItem() {
        val missing = MediaViewerSelection(attachment("other"), listOf(attachment("one"))) {}.navigation()
        assertNull(missing.previous)
        assertNull(missing.next)
        assertEquals(1, missing.total)
    }

    /** Быстрые свайпы подряд листают несколько файлов: внутри группы до её краёв, без группы только на соседний. */
    @Test
    fun swipeMayTurnSeveralFilesInsideTheGroupButOnlyTheAdjacentOneWithoutIt() {
        val items = listOf(attachment("one"), attachment("two"), attachment("three"), attachment("four"))
        var selected = ""
        val second = MediaViewerSelection(items[1], items) { selected = it.id }.navigation()
        assertEquals(1, second.before)
        assertEquals(2, second.after)
        assertEquals(items[3], second.neighbor(2))
        assertNull(second.neighbor(3))
        assertNull(second.turn(0))
        second.turn(2)?.invoke()
        assertEquals("four", selected)
        second.turn(-1)?.invoke()
        assertEquals("one", selected)
        assertNull(second.turn(3))
        val plain = MediaViewerNavigation(next = {})
        assertEquals(0, plain.before)
        assertEquals(1, plain.after)
    }

    private fun attachment(id: String): MediaAttachmentUi =
        MediaAttachmentUi(
            MediaAttachmentSource(id, "$id.png", "https://example.com/$id.png", null),
            null,
            AttachmentViewer.IMAGE,
        )
}

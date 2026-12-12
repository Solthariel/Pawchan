package com.solthariel.pawchan

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.solthariel.pawchan.core.ui.FastScrollGesture
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.library.LibraryEntryUi
import com.solthariel.pawchan.library.LibraryUiState
import com.solthariel.pawchan.media.thumbnail.ThumbnailLoader
import com.solthariel.pawchan.media.thumbnail.ThumbnailLoading
import com.solthariel.pawchan.navigation.chrome.AppBottomActions
import com.solthariel.pawchan.threads.LocalThreadPreviews
import com.solthariel.pawchan.threads.ThreadCounter
import com.solthariel.pawchan.threads.ThreadPreviewContext
import com.solthariel.pawchan.threads.ThreadPreviewLoader
import com.solthariel.pawchan.threads.ThreadRow
import com.solthariel.pawchan.threads.ThreadRowUi
import com.solthariel.pawchan.threads.ThreadsHistoryInput
import com.solthariel.pawchan.threads.ThreadsLinkActions
import com.solthariel.pawchan.threads.ThreadsPageActions
import com.solthariel.pawchan.threads.ThreadsScreen
import com.solthariel.pawchan.threads.ThreadsScreenActions
import com.solthariel.pawchan.threads.ThreadsScreenInput
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** The line between rows starts under the title, like in lists with a cover: never under the icon or preview. */
class ThreadRowDividerRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private val thumbnails =
        ThumbnailLoader(ApplicationProvider.getApplicationContext(), OkHttpClient(), diskEnabled = false)

    @After fun close() {
        compose.runOnIdle { thumbnails.close() }
    }

    @Test fun lineBetweenOpenPagesStartsUnderTheTitleAndStopsAtTheEdge() {
        val pages = listOf(row(1, "Первый тред"), row(2, "Второй тред"))
        show(ThreadsScreenInput(pages, emptyList(), emptyList(), null, emptySet()))
        val list = compose.onNodeWithTag("threads-tab-pages").fetchSemanticsNode().boundsInRoot
        val line = compose.onAllNodesWithTag("post-list-divider")[0].fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithText("Первый тред", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val density = compose.density.density
        assertEquals(title.left, line.left, 1f)
        assertEquals(list.left + TITLE_START_DP * density, line.left, 1f)
        assertEquals(list.right - EDGE_DP * density, line.right, 1f)
    }

    @Test fun lastRowHasNoLineAfterIt() {
        val pages = listOf(row(1, "Первый тред"), row(2, "Второй тред"), row(3, "Третий тред"))
        show(ThreadsScreenInput(pages, emptyList(), emptyList(), null, emptySet()))
        compose.onAllNodesWithTag("post-list-divider").assertCountEquals(2)
    }

    @Test fun lineBetweenHistoryRowsStartsUnderTheTitle() {
        val entries = listOf(entry(1, "Старый тред", 100L), entry(2, "Новый тред", 200L))
        val history = ThreadsHistoryInput(LibraryUiState.Content(entries))
        show(ThreadsScreenInput(emptyList(), emptyList(), emptyList(), null, emptySet(), history))
        compose.onNodeWithText("История").performClick()
        val line = compose.onAllNodesWithTag("post-list-divider")[0].fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithText("Новый тред", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        assertEquals(title.left, line.left, 1f)
    }

    @Test fun titleStartsAtTheSamePlaceWithTheIconAndWithThePreview() {
        val one = row(1, "С значком")
        val two = row(2, "С превью")
        val loading = ThumbnailLoading(thumbnails, FastScrollGesture())
        val context = ThreadPreviewContext(ThreadPreviewLoader(null, null), loading) {}
        compose.setContent {
            MaterialTheme {
                Column(Modifier.width(320.dp)) {
                    ThreadRow(one, false, {}, {})
                    CompositionLocalProvider(LocalThreadPreviews provides context) { ThreadRow(two, false, {}, {}) }
                }
            }
        }
        assertEquals(titleLeft("С значком"), titleLeft("С превью"), 1f)
    }

    private fun titleLeft(title: String): Float {
        val node = compose.onNodeWithText(title, useUnmergedTree = true).fetchSemanticsNode()
        return node.boundsInRoot.left
    }

    private fun show(input: ThreadsScreenInput) {
        compose.setContent {
            MaterialTheme {
                ThreadsScreen(input, actions(), AppBottomActions({}, {}, {}, {}), onBack = {})
            }
        }
    }

    private fun actions(): ThreadsScreenActions =
        ThreadsScreenActions(
            open = { _, _ -> },
            pages = ThreadsPageActions({}, {}),
            setFavorite = { _, _ -> },
            dismissReplies = {},
            copyLink = {},
            refresh = {},
            links = ThreadsLinkActions({}, {}),
        )

    private fun row(
        id: Long,
        title: String,
    ) = ThreadRowUi(address(id), title, ThreadCounter(0))

    private fun entry(
        id: Long,
        title: String,
        visited: Long,
    ) = LibraryEntryUi(address(id), title, visited, favorite = false)

    private fun address(id: Long): ThreadAddress {
        val board = BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse("b")))
        return ThreadAddress(board, requireNotNull(ThreadId.parse(id)))
    }

    private companion object {
        /** 16dp край плашки, 4dp отступ строки, 40dp ячейка значка или превью. */
        const val TITLE_START_DP = 56f
        const val EDGE_DP = 16f
    }
}

package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import com.solthariel.pawchan.core.ui.APP_MENU_TITLE_TAG
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.threads.ThreadRowUi
import com.solthariel.pawchan.threads.ThreadsLinkActions
import com.solthariel.pawchan.threads.ThreadsMenuTarget
import com.solthariel.pawchan.threads.ThreadsPageActions
import com.solthariel.pawchan.threads.ThreadsRowMenu
import com.solthariel.pawchan.threads.ThreadsScreenActions
import com.solthariel.pawchan.threads.ThreadsSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ThreadsRowMenuTitleRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun threadTitleIsCenteredLikeTheFileMenuTitle() {
        compose.setContent {
            MaterialTheme {
                ThreadsRowMenu(
                    ThreadsMenuTarget(ThreadsSection.PAGES, ThreadRowUi(address(1942), "ММА #1942")),
                    favorites = emptySet(),
                    actions = actions(),
                    onClose = {},
                )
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
        ThreadsScreenActions(
            open = { _, _ -> },
            pages = ThreadsPageActions({}) {},
            setFavorite = { _, _ -> },
            dismissReplies = {},
            copyLink = {},
            refresh = {},
            links = ThreadsLinkActions({}, {}),
        )

    private fun address(id: Long): ThreadAddress {
        val board = BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse("b")))
        return ThreadAddress(board, requireNotNull(ThreadId.parse(id)))
    }
}

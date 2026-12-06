package com.solthariel.pawchan

import com.solthariel.pawchan.thread.ThreadPostChanges
import com.solthariel.pawchan.thread.ThreadSearchFlag
import com.solthariel.pawchan.thread.ThreadSearchMemory
import com.solthariel.pawchan.thread.ThreadToolsState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ThreadToolsStateTest {
    @Test fun typingIsDebouncedAndOnlyTheLatestQueryIsPublished() =
        runTest {
            val tools = ThreadToolsState(this, StandardTestDispatcher(testScheduler))
            val content = toolsContent(listOf(toolsPost(1, "Первый"), toolsPost(2, "Второй")))
            tools.search(content, "Первый")
            runCurrent()
            advanceTimeBy(119)
            assertTrue(tools.results.isEmpty())
            tools.search(content, "Второй")
            advanceUntilIdle()
            assertEquals(listOf(2L), tools.results)
            assertFalse(tools.searching)
        }

    @Test fun anEmptyQueryListsEveryVisiblePostAtOnceWithoutWaiting() =
        runTest {
            val tools = ThreadToolsState(this, StandardTestDispatcher(testScheduler))
            tools.search(toolsContent(listOf(toolsPost(1, "Первый"), toolsPost(2, "Второй"))), "")
            assertEquals(listOf(1L, 2L), tools.results)
            assertFalse(tools.searching)
        }

    @Test fun aFlagStillWaitsForTheBackgroundSearch() =
        runTest {
            val tools = ThreadToolsState(this, StandardTestDispatcher(testScheduler))
            val mine = toolsPost(1, "Первый", changes = ThreadPostChanges(own = true))
            tools.selectFlag(ThreadSearchFlag.MY)
            tools.search(toolsContent(listOf(mine, toolsPost(2, "Второй"))), "")
            assertTrue(tools.results.isEmpty())
            assertTrue(tools.searching)
            advanceUntilIdle()
            assertEquals(listOf(1L), tools.results)
        }

    @Test fun closingSearchCancelsPendingResultsAndClearsTheFlag() =
        runTest {
            val tools = ThreadToolsState(this, StandardTestDispatcher(testScheduler))
            tools.selectFlag(ThreadSearchFlag.MY)
            tools.search(toolsContent(listOf(toolsPost(1))))
            runCurrent()
            tools.closeSearch()
            advanceUntilIdle()
            assertTrue(tools.results.isEmpty())
            assertFalse(tools.searching)
            assertFalse(tools.searchOpen)
            assertEquals(null, tools.flag)
        }

    @Test fun noContentCancelsThePendingSearchWithoutAStuckIndicator() =
        runTest {
            val tools = ThreadToolsState(this, StandardTestDispatcher(testScheduler))
            tools.search(toolsContent(listOf(toolsPost(1))), "Текст")
            runCurrent()
            tools.search(null)
            advanceUntilIdle()
            assertTrue(tools.results.isEmpty())
            assertFalse(tools.searching)
        }

    @Test fun selectionCanBeToggledAndThenCompletelyCleared() =
        runTest {
            val tools = ThreadToolsState(this, StandardTestDispatcher(testScheduler))
            tools.toggleSelection(1)
            tools.toggleSelection(2)
            tools.toggleSelection(1)
            assertEquals(setOf(2L), tools.selected)
            assertTrue(tools.selecting)
            tools.clearSelection()
            assertTrue(tools.selected.isEmpty())
            assertFalse(tools.selecting)
        }

    @Test fun searchMemoryRestoresQueryFlagAndOpenStateIntoANewScreen() =
        runTest {
            val first = ThreadToolsState(this, StandardTestDispatcher(testScheduler))
            first.selectFlag(ThreadSearchFlag.MY)
            first.query = "кот"
            val saved = first.searchMemory()
            val next = ThreadToolsState(this, StandardTestDispatcher(testScheduler))
            next.restoreSearch(saved)
            assertTrue(next.searchOpen)
            assertEquals("кот", next.query)
            assertEquals(ThreadSearchFlag.MY, next.flag)
            next.restoreSearch(ThreadSearchMemory(open = true, query = "", flag = "REMOVED_FLAG"))
            assertEquals(null, next.flag)
        }

    @Test fun aThreadRefreshKeepsTheMatchTheUserSteppedTo() =
        runTest {
            val tools = ThreadToolsState(this, StandardTestDispatcher(testScheduler))
            val posts = listOf(toolsPost(1, "кот"), toolsPost(2, "пёс"), toolsPost(3, "кот"))
            tools.search(toolsContent(posts), "кот")
            advanceUntilIdle()
            tools.resultIndex = 1
            tools.search(toolsContent(posts + toolsPost(4, "кот")))
            advanceUntilIdle()
            assertEquals(listOf(1L, 3L, 4L), tools.results)
            assertEquals(1, tools.resultIndex)
        }

    @Test fun aNewQueryOrAVanishedMatchStartsTheCounterOver() =
        runTest {
            val tools = ThreadToolsState(this, StandardTestDispatcher(testScheduler))
            val posts = listOf(toolsPost(1, "кот"), toolsPost(2, "кот пёс"), toolsPost(3, "кот"))
            tools.search(toolsContent(posts), "кот")
            advanceUntilIdle()
            tools.resultIndex = 1
            tools.search(toolsContent(posts), "пёс")
            advanceUntilIdle()
            assertEquals(-1, tools.resultIndex)
            tools.search(toolsContent(posts), "кот")
            advanceUntilIdle()
            tools.resultIndex = 1
            tools.search(toolsContent(listOf(posts[0], posts[2])))
            advanceUntilIdle()
            assertEquals(-1, tools.resultIndex)
        }

    @Test fun closingTheSearchForgetsTheCurrentMatch() =
        runTest {
            val tools = ThreadToolsState(this, StandardTestDispatcher(testScheduler))
            val content = toolsContent(listOf(toolsPost(1, "кот"), toolsPost(2, "кот")))
            tools.search(content, "кот")
            advanceUntilIdle()
            tools.resultIndex = 1
            tools.closeSearch()
            assertEquals(-1, tools.resultIndex)
            tools.search(content, "кот")
            advanceUntilIdle()
            assertEquals(-1, tools.resultIndex)
        }
}

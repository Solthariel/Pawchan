package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Новые посты во время прокрутки: замер хвоста ждёт остановки и не тянет список назад из-под пальца. */
class ItemScrollMeasurementRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var list: LazyListState
    private lateinit var session: ItemScrollSession
    private lateinit var scope: CoroutineScope
    private var count by mutableIntStateOf(FIRST_COUNT)

    @Test fun newPostsDuringAScrollAreMeasuredOnlyAfterItStopsAndTheListIsNotPulledBack() {
        show()
        val before = compose.runOnIdle { checkNotNull(session.anchors) }
        val release = CompletableDeferred<Unit>()
        compose.runOnIdle {
            scope.launch {
                list.scroll(MutatePriority.UserInput) {
                    scrollBy(SCROLL_PX)
                    release.await()
                }
            }
        }
        compose.waitForIdle()
        val held = compose.runOnIdle { position() }
        compose.runOnIdle { count = MORE_COUNT }
        compose.waitForIdle()
        compose.runOnIdle {
            assertTrue(list.isScrollInProgress)
            assertSame(before, session.anchors)
            assertEquals(held, position())
        }
        compose.runOnIdle { release.complete(Unit) }
        compose.waitForIdle()
        compose.runOnIdle {
            assertTrue(checkNotNull(session.anchors).end.index > before.end.index)
            assertEquals(held, position())
        }
    }

    @Test fun stoppingWithoutNewPostsDoesNotMeasureAgain() {
        show()
        val before = compose.runOnIdle { checkNotNull(session.anchors) }
        compose.runOnIdle { scope.launch { list.scroll(MutatePriority.UserInput) { scrollBy(SCROLL_PX) } } }
        compose.waitForIdle()
        compose.runOnIdle {
            assertTrue(list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0)
            assertSame(before, session.anchors)
        }
    }

    private fun position() = FastScrollTarget(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)

    private fun show() {
        compose.setContent {
            MaterialTheme {
                list = rememberLazyListState()
                scope = rememberCoroutineScope()
                session = remember(list, scope) { ItemScrollSession(list, scope) }
                val gesture = remember { FastScrollGesture() }
                BindItemScrollMeasurement(list, session, gesture, FastScrollMode.ITEMS)
                LazyColumn(Modifier.height(400.dp), state = list) {
                    items(count, key = { it }) { Box(Modifier.fillMaxWidth().height(120.dp)) }
                }
            }
        }
        compose.waitForIdle()
    }

    private companion object {
        const val FIRST_COUNT = 40
        const val MORE_COUNT = 60
        const val SCROLL_PX = 300f
    }
}

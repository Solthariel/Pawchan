package com.solthariel.pawchan.data.database

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.PostAddress
import com.solthariel.pawchan.domain.model.PostContent
import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostMetadata
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadFlags
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ThreadTextIndexRuntimeTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val board = BoardAddress(checkNotNull(SiteId.parse("dvach")), checkNotNull(BoardId.parse("b")))
    private val name = "thread-text-index-test-${UUID.randomUUID()}.db"
    private lateinit var index: SqliteThreadTextIndex

    @Before fun open() {
        index = SqliteThreadTextIndex(context, name)
    }

    @After fun remove() {
        context.deleteDatabase(name)
    }

    private fun thread(id: Long) = ThreadAddress(board, checkNotNull(ThreadId.parse(id)))

    private fun snapshot(
        id: Long,
        subject: String?,
        vararg posts: Pair<Long, String>,
    ) = ThreadSnapshot(
        thread(id),
        subject,
        ThreadFlags(pinned = false, closed = false, archived = false),
        posts.map { (post, text) ->
            BoardPost(
                PostAddress(thread(id), checkNotNull(PostId.parse(post))),
                PostContent(PostDocument.plain(text), PostMetadata(name = null, date = null, sage = false)),
                emptyList(),
            )
        },
    )

    @Test fun aThreadNotOpenedForThreeMonthsLeavesTheIndexAndAnOpenedOneStays() =
        runBlocking {
            var now = 0L
            val timed = SqliteThreadTextIndex(context, name, clock = { now })
            timed.index(snapshot(1, null, 1L to "старый тред"))
            timed.index(snapshot(2, null, 1L to "свежий тред"))
            now = INDEX_MAX_AGE_MILLIS / 2
            timed.index(snapshot(2, null, 1L to "свежий тред"))
            now = INDEX_MAX_AGE_MILLIS + 1
            timed.index(snapshot(3, null, 1L to "третий"))
            assertEquals(emptyList<ThreadAddress>(), timed.search("старый", 10))
            assertEquals(listOf(thread(2)), timed.search("свежий", 10))
            assertEquals(listOf(thread(3)), timed.search("третий", 10))
        }

    @Test fun aPrefixFindsThePostWhateverTheCase() =
        runBlocking {
            index.index(snapshot(1, null, 1L to "Привет, мир"))
            assertEquals(listOf(thread(1)), index.search("ПРИВ", 10))
            assertEquals(listOf(thread(1)), index.search("мир при", 10))
            assertEquals(emptyList<ThreadAddress>(), index.search("пока", 10))
        }

    @Test fun aSecondLoadAddsOnlyThePostsThatAreNew() =
        runBlocking {
            index.index(snapshot(1, null, 1L to "первый", 2L to "второй"))
            index.index(snapshot(1, null, 1L to "первый", 2L to "второй", 3L to "новенький"))
            index.index(snapshot(1, null, 1L to "первый", 2L to "второй", 3L to "новенький"))
            assertEquals(3L, index.indexedPostCount())
            assertEquals(listOf(thread(1)), index.search("новенький", 10))
        }

    @Test fun theSubjectOfTheThreadFindsItsOpeningPost() =
        runBlocking {
            index.index(snapshot(7, "Редкая тема", 7L to "текст", 8L to "ответ"))
            assertEquals(listOf(thread(7)), index.search("редкая", 10))
            assertEquals(emptyList<ThreadAddress>(), index.search("ответ тема", 10))
        }

    @Test fun threadsAreReportedOnceAndAreCappedByTheLimit() =
        runBlocking {
            index.index(snapshot(1, null, 1L to "общее слово", 2L to "общее слово снова"))
            index.index(snapshot(2, null, 2L to "общее слово"))
            index.index(snapshot(3, null, 3L to "общее слово"))
            assertEquals(setOf(thread(1), thread(2), thread(3)), index.search("общее", 10).toSet())
            assertEquals(3, index.search("общее", 10).size)
            assertEquals(2, index.search("общее", 2).size)
        }

    @Test fun aQueryThatIsTooShortFindsNothing() =
        runBlocking {
            index.index(snapshot(1, null, 1L to "а б в"))
            assertEquals(emptyList<ThreadAddress>(), index.search("а", 10))
            assertEquals(emptyList<ThreadAddress>(), index.search("!?", 10))
        }
}

package com.solthariel.pawchan.library

import com.solthariel.pawchan.domain.boards.ArchivedThreadSummary
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId

class ArchiveThreadPresentationTest {
    private val address =
        ThreadAddress(
            BoardAddress(SiteId.parse("dvach")!!, BoardId.parse("mobi")!!),
            ThreadId.parse(42)!!,
        )

    @Test fun numberAndBothDatesAreSeparateFieldsInAnExplicitTimezone() {
        val row = presentArchiveThread(ArchivedThreadSummary(address, "Тема", 1L, "2020-05-09"), ZoneId.of("UTC"))
        assertEquals("Тема", row.subject)
        assertEquals("№42", row.number)
        assertEquals("01.01.70 00:00", row.created)
        assertEquals("Дата в архиве: 2020-05-09", row.archived)
    }

    @Test fun missingDatesStayMissing() {
        val row = presentArchiveThread(ArchivedThreadSummary(address, "Без темы"))
        assertEquals("№42", row.number)
        assertNull(row.created)
        assertNull(row.archived)
    }
}

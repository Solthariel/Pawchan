package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.network.MirrorAvailability
import com.solthariel.pawchan.domain.network.MirrorObservation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneOffset

class MirrorAvailabilityPresentationTest {
    @Test fun emptyResultsDoNotInventATimeOrStatus() {
        assertEquals(emptyList<MirrorStatusRow>(), mirrorAvailabilityPresentation(emptyList()).rows)
    }

    @Test fun resultsPreserveHostsStatusesAndUseOneLatestLocalTime() {
        val result =
            mirrorAvailabilityPresentation(
                listOf(
                    MirrorObservation("2ch.su", MirrorAvailability.AVAILABLE, 1_000),
                    MirrorObservation("2ch.org", MirrorAvailability.TIMEOUT, 5_000),
                ),
                ZoneOffset.ofHours(3),
            )
        // У рабочего зеркала нет слова-статуса: оно есть только у того, с которым что-то не так.
        assertEquals(
            listOf(MirrorStatusRow("2ch.su"), MirrorStatusRow("2ch.org", "Нет ответа вовремя")),
            result.rows,
        )
    }

    @Test fun responseTimeIsOptionalAndSummaryCountsOnlyWorkingMirrors() {
        val result =
            mirrorAvailabilityPresentation(
                listOf(
                    MirrorObservation("2ch.su", MirrorAvailability.AVAILABLE, 1_000, 123),
                    MirrorObservation("2ch.org", MirrorAvailability.TIMEOUT, 1_000),
                    MirrorObservation("2ch.life", MirrorAvailability.SERVER_ERROR, 1_000, 0),
                ),
                ZoneOffset.UTC,
            )
        assertEquals(MirrorStatusRow("2ch.su", responseMillis = 123), result.rows[0])
        assertNull(result.rows[1].responseMillis)
        assertEquals(MirrorStatusRow("2ch.life", "Ошибка сервера", responseMillis = 0), result.rows[2])
        assertEquals("Доступны 1 из 3 — проверено в 00:00:01", result.summary)
    }

    @Test fun activeHostIsNotDuplicatedUnlessRecoveryUsesAnotherMirror() {
        assertNull(activeMirrorCaption("2ch.su", "2ch.su"))
        assertEquals("Сейчас используется: 2ch.life", activeMirrorCaption("2ch.su", "2ch.life"))
    }

    @Test fun partialManualSuccessIsShownAsUnstableWithAverageAndCount() {
        val result =
            mirrorAvailabilityPresentation(
                listOf(MirrorObservation("2ch.su", MirrorAvailability.AVAILABLE, 1, 200, 2, 3)),
                ZoneOffset.UTC,
            )
        assertEquals(MirrorStatusRow("2ch.su", "Нестабильно", 200, 2, 3), result.rows.single())
    }

    @Test fun aWorkingMirrorShowsOnlyItsNumbers() {
        val result =
            mirrorAvailabilityPresentation(
                listOf(MirrorObservation("2ch.org", MirrorAvailability.AVAILABLE, 1, 172, 3, 3)),
                ZoneOffset.UTC,
            )
        assertEquals(MirrorStatusRow("2ch.org", null, 172, 3, 3), result.rows.single())
    }

    @Test fun aMirrorThatNeverAnsweredKeepsItsProblemAndNoNumbers() {
        val result =
            mirrorAvailabilityPresentation(
                listOf(MirrorObservation("2ch.life", MirrorAvailability.TIMEOUT, 1, null, 0, 3)),
                ZoneOffset.UTC,
            )
        assertEquals(MirrorStatusRow("2ch.life", "Нет ответа вовремя", null, 0, 3), result.rows.single())
    }
}

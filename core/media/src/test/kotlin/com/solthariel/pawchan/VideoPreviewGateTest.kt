package com.solthariel.pawchan

import com.solthariel.pawchan.media.video.VideoPreviewGate
import com.solthariel.pawchan.media.video.VideoStage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Превью под открытым видео: только до первого кадра этого показа страницы. */
class VideoPreviewGateTest {
    @Test
    fun previewStandsInForTheVideoUntilItsFirstFrame() {
        val gate = VideoPreviewGate()
        assertTrue(gate.shows(hasVideoOutput = false, stage = VideoStage.BUFFERING))
        assertTrue(gate.shows(hasVideoOutput = false, stage = VideoStage.READY))
        assertFalse(gate.shows(hasVideoOutput = true, stage = VideoStage.READY))
    }

    /** Ролик уже шёл: сброс поверхности, смена декодера и буферизация не кладут превью поверх него. */
    @Test
    fun previewNeverComesBackOverAVideoThatHasShownAFrame() {
        val gate = VideoPreviewGate()
        assertTrue(gate.shows(hasVideoOutput = false, stage = VideoStage.BUFFERING))
        assertFalse(gate.shows(hasVideoOutput = true, stage = VideoStage.READY))
        assertFalse(gate.shows(hasVideoOutput = false, stage = VideoStage.READY))
        assertFalse(gate.shows(hasVideoOutput = false, stage = VideoStage.BUFFERING))
        assertFalse(gate.shows(hasVideoOutput = true, stage = VideoStage.READY))
        assertFalse(gate.shows(hasVideoOutput = false, stage = VideoStage.ERROR))
    }

    /** Сессия, вернувшаяся из «картинки в картинке», уже показывает кадры: превью начала ролика ей не нужно. */
    @Test
    fun pageThatStartsWithVideoOutputNeverShowsThePreview() {
        val gate = VideoPreviewGate()
        assertFalse(gate.shows(hasVideoOutput = true, stage = VideoStage.READY))
        assertFalse(gate.shows(hasVideoOutput = false, stage = VideoStage.READY))
    }

    /** Ошибка загрузки показывает текст на затемнённом фоне; повтор до первого кадра снова ждёт с превью. */
    @Test
    fun failedVideoHidesThePreviewAndRetryBringsItBackBeforeAnyFrame() {
        val gate = VideoPreviewGate()
        assertTrue(gate.shows(hasVideoOutput = false, stage = VideoStage.BUFFERING))
        assertFalse(gate.shows(hasVideoOutput = false, stage = VideoStage.ERROR))
        assertTrue(gate.shows(hasVideoOutput = false, stage = VideoStage.BUFFERING))
    }

    /** У каждого показа страницы свой счёт: вернувшись к ролику, превью снова ждёт его первый кадр. */
    @Test
    fun everyPageVisitWaitsForItsOwnFirstFrame() {
        val first = VideoPreviewGate()
        assertFalse(first.shows(hasVideoOutput = true, stage = VideoStage.READY))
        val second = VideoPreviewGate()
        assertTrue(second.shows(hasVideoOutput = false, stage = VideoStage.READY))
    }
}

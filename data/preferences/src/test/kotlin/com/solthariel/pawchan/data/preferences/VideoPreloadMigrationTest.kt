package com.solthariel.pawchan.data.preferences

import com.solthariel.pawchan.domain.settings.ImagePreload
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoPreloadMigrationTest {
    @Test
    fun anOldOnBecomesAnyNetworkAndAnOldOffStaysOff() {
        assertEquals(ImagePreload.ALWAYS, videoPreloadOf(null, true))
        assertEquals(ImagePreload.NEVER, videoPreloadOf(null, false))
        assertEquals(ImagePreload.NEVER, videoPreloadOf(null, null))
    }

    @Test
    fun theNewChoiceWinsOverTheOldSwitch() {
        assertEquals(ImagePreload.WIFI, videoPreloadOf("WIFI", true))
        assertEquals(ImagePreload.NEVER, videoPreloadOf("NEVER", true))
        assertEquals(ImagePreload.ALWAYS, videoPreloadOf("garbage", true))
    }
}

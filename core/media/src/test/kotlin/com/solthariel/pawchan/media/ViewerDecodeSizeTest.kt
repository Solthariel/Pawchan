package com.solthariel.pawchan.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ViewerDecodeSizeTest {
    @Test fun aLongThreadScreenshotIsDecodedAtItsOwnSize() {
        assertEquals(ViewerDecodeSize(1080, 5195), viewerDecodeSize(1080, 5195))
    }

    @Test fun aWidePanoramaIsDecodedAtItsOwnSizeToo() {
        assertEquals(ViewerDecodeSize(6000, 2000), viewerDecodeSize(6000, 2000))
    }

    @Test fun ordinaryPhotosAndPhoneScreenshotsKeepTheScreenSizedDecode() {
        assertNull(viewerDecodeSize(4000, 3000))
        assertNull(viewerDecodeSize(1920, 1080))
        assertNull(viewerDecodeSize(1080, 2400))
    }

    @Test fun theRatioBoundaryIsInclusive() {
        assertNotNull(viewerDecodeSize(1000, 2500))
        assertNull(viewerDecodeSize(1000, 2499))
    }

    @Test fun anImageOverThePixelBudgetIsNotDecodedInFull() {
        assertNotNull(viewerDecodeSize(1000, 16000))
        assertNull(viewerDecodeSize(1000, 16001))
        assertNull(viewerDecodeSize(1080, 30000))
    }

    @Test fun unknownOrEmptyDimensionsGiveNothing() {
        assertNull(viewerDecodeSize(0, 5000))
        assertNull(viewerDecodeSize(1080, 0))
        assertNull(viewerDecodeSize(-1, -1))
    }

    @Test fun hardwareBitmapsAreAllowedOnlyUpToTheTextureLimit() {
        assertTrue(ViewerDecodeSize(1000, 4096).allowsHardware)
        assertFalse(ViewerDecodeSize(1080, 5195).allowsHardware)
        assertFalse(ViewerDecodeSize(5000, 1000).allowsHardware)
    }
}

package com.solthariel.pawchan.media.thumbnail

import org.junit.Assert.assertEquals
import org.junit.Test

class ThumbnailHostTest {
    @Test fun theLogGetsOnlyTheSiteOfAThumbnailAddress() {
        assertEquals("2ch.hk", thumbnailHost("https://2ch.hk/b/thumb/123/456s.jpg"))
        assertEquals("i.4cdn.org", thumbnailHost("https://i.4cdn.org/g/1234567s.jpg"))
        assertEquals("host", thumbnailHost("https://user:pass@host/x"))
        assertEquals("plain", thumbnailHost("plain"))
    }
}

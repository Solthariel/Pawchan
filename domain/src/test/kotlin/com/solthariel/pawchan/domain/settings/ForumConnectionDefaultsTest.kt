package com.solthariel.pawchan.domain.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ForumConnectionDefaultsTest {
    @Test fun newInstallStartsOnTheOrgDomain() {
        assertEquals("2ch.org", DEFAULT_FORUM_HOST)
        assertEquals(DEFAULT_FORUM_HOST, ClientPreferences().mirror)
        assertTrue(validMirrorHost(DEFAULT_FORUM_HOST))
    }
}

package com.solthariel.pawchan.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WebUrlTest {
    @Test
    fun httpAndHttpsAreKeptAsTypedWithALowercaseScheme() {
        assertEquals("http://example.com/a?b=1", WebUrl.parse("http://example.com/a?b=1")?.value)
        assertEquals("https://Example.com/X", WebUrl.parse(" HTTPS://Example.com/X ")?.value)
        assertEquals("http://Example.com", WebUrl.parse("HTTP://Example.com")?.value)
    }

    @Test
    fun otherSchemesEmptyAddressesAndWhitespaceAreRejected() {
        listOf(
            "javascript:alert(1)",
            "intent://x#Intent;scheme=http;end",
            "file:///etc/passwd",
            "content://media/1",
            "ftp://example.com",
            "//example.com",
            "example.com",
            "http://",
            "https://.",
            "http://exa mple.com",
            "http://example.com/\nx",
        ).forEach { assertNull(it, WebUrl.parse(it)) }
    }

    @Test
    fun theAppOnlyLoadsHttpsEvenWhenAnAddressIsAcceptedAsABrowserLink() {
        assertNull(RemoteUrl.parse("http://example.com"))
        assertEquals("http://example.com", WebUrl.parse("http://example.com")?.value)
    }
}

package com.solthariel.pawchan.update

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class UpdateUrlsTest {
    private val manifest = "https://updates.example.org/pawchan/feed/data-v1.json".toHttpUrl()

    @Test fun manifestAddressMustBeAbsoluteHttps() {
        assertEquals(manifest, requireHttpsUrl(manifest.toString()))
        listOf("http://updates.example.org/data-v1.json", "ftp://updates.example.org/data-v1.json", "data-v1.json", "")
            .forEach { assertThrows(it, IllegalStateException::class.java) { requireHttpsUrl(it) } }
    }

    @Test fun resourcesAreResolvedAgainstTheManifest() {
        val release = "https://github.com/Solthariel/Pawchan/releases/download/v1/Pawchan.apk"
        assertEquals(release, resolveHttpsUrl(manifest, release).toString())
        assertEquals(
            "https://updates.example.org/pawchan/feed/changelogs/55.txt",
            resolveHttpsUrl(manifest, "changelogs/55.txt").toString(),
        )
        assertEquals("https://updates.example.org/notes.txt", resolveHttpsUrl(manifest, "/notes.txt").toString())
        assertEquals(
            "https://cdn.example.org/Pawchan.apk",
            resolveHttpsUrl(manifest, "//cdn.example.org/Pawchan.apk").toString(),
        )
    }

    @Test fun resourceCannotLeaveHttps() {
        listOf("http://cdn.example.org/Pawchan.apk", "ftp://cdn.example.org/Pawchan.apk", "file:///sdcard/Pawchan.apk")
            .forEach { assertThrows(it, IllegalStateException::class.java) { resolveHttpsUrl(manifest, it) } }
    }
}

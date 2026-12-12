package com.solthariel.pawchan.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticMaskTest {
    @Test fun anAddressKeepsOnlyTheSite() {
        assertEquals("on https://2ch.hk/…", DiagnosticMask.text("on https://2ch.hk/b/res/123456.html?x=1"))
        assertEquals("https://2ch.hk", DiagnosticMask.text("https://2ch.hk"))
        assertEquals("http://x.x.x.x:8080/…", DiagnosticMask.text("http://1.2.3.4:8080/path"))
    }

    @Test fun proxyLoginAndPasswordNeverSurvive() {
        assertEquals("socks5://proxy.example:1080", DiagnosticMask.text("socks5://user:secret@proxy.example:1080"))
    }

    @Test fun cookiesAndSecretsAreHidden() {
        assertEquals("Cookie: ***", DiagnosticMask.text("Cookie: usercode_auth=abcdef; cf_clearance=zzz"))
        assertEquals(
            "set usercode_auth=***&passcode=*** done",
            DiagnosticMask.text("set usercode_auth=abc123&passcode=999 done"),
        )
    }

    @Test fun mailThreadNumbersAndPathsAreHidden() {
        assertEquals("mail ***@***", DiagnosticMask.text("mail foo.bar@example.com"))
        assertEquals("(board=b, thread=…)", DiagnosticMask.text("(board=b, thread=3100412)"))
        val data = "/data/user/0/com.solthariel.pawchan/files/workspace.json"
        assertEquals("<app>/files/workspace.json", DiagnosticMask.text(data))
        val saved = "write failed: /storage/emulated/0/Download/funny cat.webm"
        assertEquals("write failed: <storage>/…", DiagnosticMask.text(saved))
    }

    @Test fun networkAddressesAreHiddenButTimesAndVersionsStay() {
        assertEquals("to /x.x.x.x:1080", DiagnosticMask.text("to /192.168.1.10:1080"))
        assertEquals("wifi x:x:x:x", DiagnosticMask.text("wifi aa:bb:cc:dd:ee:ff"))
        val stays = "12-10 10:47:12.345 I PawMpv : Foo::bar Pawchan 0.1.56 1.2.3"
        assertEquals(stays, DiagnosticMask.text(stays))
    }

    @Test fun aParsingMessageLosesTheServerReplyAndLongTextIsCut() {
        val parsing = "Unexpected token JSON input: {post text}"
        assertEquals("Unexpected token [JSON input cut]", DiagnosticMask.message(parsing))
        assertEquals(null, DiagnosticMask.message(null))
        assertTrue(DiagnosticMask.message("x".repeat(1000))!!.length < 400)
        assertFalse(DiagnosticMask.line("y".repeat(2000)).length > 600)
    }
}

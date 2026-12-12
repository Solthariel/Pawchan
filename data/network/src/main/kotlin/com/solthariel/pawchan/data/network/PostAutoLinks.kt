package com.solthariel.pawchan.data.network

import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.domain.model.PostTextRun
import com.solthariel.pawchan.domain.model.PostTextStyle
import com.solthariel.pawchan.domain.model.RemoteUrl
import com.solthariel.pawchan.domain.model.WebUrl

/** Что делать со ссылкой, приклеенной к предыдущему слову: «Двачаt.me/x». */
internal enum class AutoLinkMode {
    /** Поставить пробел перед ссылкой и сделать её кликабельной (так читает 2ch). */
    INSERT_SPACE,

    /** Оставить текст как написан: «www.» и «t.me/» внутри слова ссылкой не считаются. */
    REQUIRE_BOUNDARY,
}

/**
 * Единая разметка ссылок в обычном тексте поста для всех источников: адрес, скобки внутри него, регистр схемы и
 * хвостовая пунктуация разбираются одинаково. Адрес с `https://` становится [PostLink.External], с `http://` ссылкой
 * в браузер [PostLink.Web]: [RemoteUrl] принимает только https и не ослабляется.
 */
internal object PostAutoLinks {
    fun append(
        text: String,
        styles: Set<PostTextStyle>,
        runs: MutableList<PostTextRun>,
        mode: AutoLinkMode,
    ) {
        var cursor = 0
        AUTO_LINK.findAll(text).forEach { match ->
            val start = match.range.first
            val url = match.value.withoutTrailingPunctuation()
            if (!url.isLinkable() || (mode == AutoLinkMode.REQUIRE_BOUNDARY && !text.hasLeftBoundary(start, url))) {
                return@forEach
            }
            if (start > cursor) runs += PostTextRun(text.substring(cursor, start), styles)
            if (mode == AutoLinkMode.INSERT_SPACE && start > 0 && text[start - 1].isLetterOrDigit()) {
                runs += PostTextRun(" ", styles)
            }
            runs += PostTextRun(url, styles, link(url.toAbsolute()))
            cursor = start + url.length
        }
        if (cursor < text.length) runs += PostTextRun(text.substring(cursor), styles)
    }

    /** Закрывающая скобка остаётся в адресе, только если у неё есть пара внутри него: «…/Foo_(bar)». */
    private fun String.withoutTrailingPunctuation(): String {
        var end = length
        while (end > 0) {
            val last = this[end - 1]
            val cut =
                when (last) {
                    in TRAILING_PUNCTUATION -> true
                    in CLOSING_BRACKETS -> occurrences(last, end) > occurrences(BRACKET_PAIRS.getValue(last), end)
                    else -> false
                }
            if (!cut) break
            end--
        }
        return substring(0, end)
    }

    private fun String.occurrences(
        character: Char,
        end: Int,
    ): Int = (0 until end).count { this[it] == character }

    /** После схемы или «www.» должно остаться хотя бы одно слово: «https://.» и «www.,» ссылками не считаются. */
    private fun String.isLinkable(): Boolean {
        val rest =
            when {
                startsWith("www.", ignoreCase = true) -> drop("www.".length)
                startsWith("t.me/", ignoreCase = true) -> drop("t.me/".length)
                else -> substringAfter("://", "")
            }
        return rest.any(Char::isLetterOrDigit)
    }

    private fun String.hasLeftBoundary(
        start: Int,
        url: String,
    ): Boolean {
        val bare = !url.startsWith("http", ignoreCase = true)
        val before = if (start > 0) this[start - 1] else null
        return !bare || before == null || !(before.isLetterOrDigit() || before in LEFT_BLOCKERS)
    }

    /** https уходит в обычную внешнюю ссылку, http остаётся «ссылкой в браузер»; прочие схемы ссылкой не становятся. */
    fun link(url: String): PostLink? {
        val text = url.trim()
        val https = text.startsWith(HTTPS_SCHEME, ignoreCase = true)
        val absolute = if (https) HTTPS_SCHEME + text.substring(HTTPS_SCHEME.length) else text
        return RemoteUrl.parse(absolute)?.let(PostLink::External) ?: WebUrl.parse(absolute)?.let(PostLink::Web)
    }

    private fun String.toAbsolute(): String =
        when {
            startsWith("t.me/", ignoreCase = true) || startsWith("www.", ignoreCase = true) -> "https://$this"
            startsWith(HTTPS_SCHEME, ignoreCase = true) -> HTTPS_SCHEME + substring(HTTPS_SCHEME.length)
            else -> this
        }
}

private val AUTO_LINK =
    Regex(
        pattern = """(?:https?://|www\.|t\.me/)[^\s<>"']+""",
        option = RegexOption.IGNORE_CASE,
    )
private const val TRAILING_PUNCTUATION = ".,;:!?…»”’"
private const val CLOSING_BRACKETS = ")]}"
private const val LEFT_BLOCKERS = "._-@/"
private const val HTTPS_SCHEME = "https://"
private val BRACKET_PAIRS = mapOf(')' to '(', ']' to '[', '}' to '{')

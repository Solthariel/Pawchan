package com.solthariel.pawchan.data.network

import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.domain.model.PostTextRun
import com.solthariel.pawchan.domain.model.PostTextStyle
import com.solthariel.pawchan.domain.model.RemoteUrl
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

internal object PostDocumentParser {
    /** Only the Dvach post adapter owns this HTML contract. Other sources retain ordinary divs. */
    fun parseDvach(html: String): PostDocument = parseHtml(html, HtmlWalk(Element::toPostLink, true))

    fun parse(
        html: String,
        linkResolver: (Element) -> PostLink? = Element::toPostLink,
    ): PostDocument = parseHtml(html, HtmlWalk(linkResolver, false))

    private fun parseHtml(
        html: String,
        walk: HtmlWalk,
    ): PostDocument {
        val runs = mutableListOf<PostTextRun>()
        Jsoup
            .parseBodyFragment(html)
            .body()
            .childNodes()
            .forEach { appendNode(it, emptySet(), null, runs, walk) }
        return PostDocument(runs.mergeAdjacent())
    }
}

private class HtmlWalk(
    val resolve: (Element) -> PostLink?,
    val dvach: Boolean,
) {
    var nextBlock = 1

    /** Inside <pre> text is kept as written; everywhere else source line breaks and indents collapse. */
    var preDepth = 0
}

private fun appendNode(
    node: Node,
    styles: Set<PostTextStyle>,
    link: PostLink?,
    runs: MutableList<PostTextRun>,
    walk: HtmlWalk,
) {
    when (node) {
        is TextNode -> appendText(node, styles, link, runs, walk)
        is Element -> appendElement(node, styles, link, runs, walk)
    }
}

/**
 * Inside <pre> the text is kept as written. Elsewhere Jsoup already folds a source line break plus
 * indentation into one space; like a browser, drop that space at the start of a rendered line and after
 * another space, so lines after <br> are not shifted. Only ASCII spaces are touched: &nbsp; (U+00A0)
 * stays exactly where the author put it.
 */
private fun appendText(
    node: TextNode,
    styles: Set<PostTextStyle>,
    link: PostLink?,
    runs: MutableList<PostTextRun>,
    walk: HtmlWalk,
) {
    if (walk.preDepth > 0) {
        val text = node.wholeText.replace("\r\n", "\n").replace('\r', '\n')
        if (text.isNotEmpty()) runs += PostTextRun(text, styles, link)
    } else {
        val raw = node.text()
        val previous = runs.lastOrNull()?.text
        val lineStart = previous == null || previous.isEmpty() || previous.endsWith('\n') || previous.endsWith(' ')
        val text = if (lineStart) raw.trimStart(' ') else raw
        if (text.isNotEmpty()) appendTextWithAutoLinks(text, styles, link, runs)
    }
}

/** A rendered line never ends with collapsible spaces (they came from source indentation). */
private fun MutableList<PostTextRun>.trimLineEnd(walk: HtmlWalk) {
    val last = lastOrNull()?.takeIf { walk.preDepth == 0 } ?: return
    val trimmed = last.text.trimEnd(' ')
    when {
        trimmed.length == last.text.length -> Unit
        trimmed.isEmpty() -> removeAt(lastIndex)
        else -> this[lastIndex] = last.copy(text = trimmed)
    }
}

private fun appendTextWithAutoLinks(
    text: String,
    styles: Set<PostTextStyle>,
    parentLink: PostLink?,
    runs: MutableList<PostTextRun>,
) {
    if (parentLink != null) {
        runs += PostTextRun(text, styles, parentLink)
        return
    }
    var cursor = 0
    AUTO_LINK.findAll(text).forEach { match ->
        val start = match.range.first
        val urlText =
            match.value.trimEnd { character ->
                character in URL_TRAILING_PUNCTUATION
            }
        if (urlText.isEmpty()) return@forEach
        if (start > cursor) {
            runs += PostTextRun(text.substring(cursor, start), styles)
        }
        if (start > 0 && text[start - 1].isLetterOrDigit()) {
            runs += PostTextRun(" ", styles)
        }
        val normalizedUrl =
            when {
                urlText.startsWith("t.me/", ignoreCase = true) -> "https://$urlText"
                urlText.startsWith("www.", ignoreCase = true) -> "https://$urlText"
                else -> urlText
            }
        val autoLink = RemoteUrl.parse(normalizedUrl)?.let(PostLink::External)
        runs += PostTextRun(urlText, styles, autoLink)
        cursor = start + urlText.length
    }
    if (cursor < text.length) {
        runs += PostTextRun(text.substring(cursor), styles)
    }
}

private fun appendElement(
    element: Element,
    parentStyles: Set<PostTextStyle>,
    parentLink: PostLink?,
    runs: MutableList<PostTextRun>,
    walk: HtmlWalk,
) {
    val tag = element.normalName()
    // A browser never renders these; their CSS/JS used to leak into the post text.
    if (tag in INVISIBLE_TAGS) return
    if (walk.dvach && tag == "div" && element.hasClass("neuroslop")) {
        appendMonkeyAnswer(element, parentStyles, parentLink, runs, walk)
    } else if (tag == "br") {
        runs.trimLineEnd(walk)
        runs += PostTextRun("\n", parentStyles, parentLink)
    } else {
        val styles = parentStyles + tag.styles(element)
        val link = if (tag == "a") walk.resolve(element) ?: parentLink else parentLink
        if (tag == "pre") walk.preDepth++
        element.childNodes().forEach { child -> appendNode(child, styles, link, runs, walk) }
        if (tag == "pre") walk.preDepth--
        if (tag in BLOCK_TAGS) {
            runs.trimLineEnd(walk)
            if (runs.lastOrNull()?.text?.endsWith('\n') == false) runs += PostTextRun("\n", parentStyles)
        }
    }
}

/** A server-marked Dvach answer: one block id for the whole div, added only when it has visible text. */
private fun appendMonkeyAnswer(
    element: Element,
    parentStyles: Set<PostTextStyle>,
    parentLink: PostLink?,
    runs: MutableList<PostTextRun>,
    walk: HtmlWalk,
) {
    val answer = mutableListOf<PostTextRun>()
    // Retain the ordinary parser for links, formatting, <br> and spoilers inside the block.
    // Nested markup stays part of this answer; it cannot start a second, overlapping block.
    appendElement(element, parentStyles, parentLink, answer, HtmlWalk(walk.resolve, false))
    if (answer.any { it.text.isNotBlank() }) {
        if (runs.lastOrNull()?.text?.endsWith('\n') == false) runs += PostTextRun("\n", parentStyles)
        val id = walk.nextBlock++
        answer.forEach { runs += it.copy(monkeyBlock = id) }
    }
}

private fun String.styles(element: Element): Set<PostTextStyle> =
    buildSet {
        when (this@styles) {
            "b", "strong" -> add(PostTextStyle.BOLD)
            "i", "em" -> add(PostTextStyle.ITALIC)
            "u" -> add(PostTextStyle.UNDERLINE)
            "s", "strike", "del" -> add(PostTextStyle.STRIKETHROUGH)
        }
        val classes = element.classNames()
        if ("unkfunc" in classes) add(PostTextStyle.GREENTEXT)
        if (element.hasRedTextColor()) add(PostTextStyle.RED)
        if ("spoiler" in classes) add(PostTextStyle.SPOILER)
    }

private fun Element.hasRedTextColor(): Boolean {
    val normalized =
        attr("style")
            .lowercase()
            .filterNot(Char::isWhitespace)
    return RED_COLOR_DECLARATIONS.any(normalized::contains)
}

private fun Element.toPostLink(): PostLink? {
    val labelPostId =
        POST_REFERENCE
            .find(text())
            ?.groupValues
            ?.get(1)
            ?.toLongOrNull()
            ?.let(PostId::parse)
    if (labelPostId != null) {
        return PostLink.Reference(labelPostId, referenceThread(attr("href")))
    }
    val href = attr("href")
    val normalizedUrl = if (href.startsWith("//")) "https:$href" else href
    return RemoteUrl.parse(normalizedUrl)?.let(PostLink::External)
}

private fun List<PostTextRun>.mergeAdjacent(): List<PostTextRun> =
    fold(mutableListOf()) { merged, run ->
        val previous = merged.lastOrNull()
        if (previous != null && previous.canMergeWith(run)) {
            merged[merged.lastIndex] = previous.copy(text = previous.text + run.text)
        } else {
            merged += run
        }
        merged
    }

private fun PostTextRun.canMergeWith(other: PostTextRun): Boolean =
    styles == other.styles && link == other.link && monkeyBlock == other.monkeyBlock

private val POST_REFERENCE = Regex(""">>(\d+)""")
private val AUTO_LINK =
    Regex(
        pattern = """(?:https?://|www\.|t\.me/)[^\s<>"']+""",
        option = RegexOption.IGNORE_CASE,
    )
private val URL_TRAILING_PUNCTUATION = charArrayOf('.', ',', ';', ':', '!', '?', ')', ']', '}')
private val BLOCK_TAGS = setOf("p", "div", "blockquote", "pre", "table", "tr", "td", "th", "li")
private val INVISIBLE_TAGS = setOf("style", "script", "template", "noscript")
private val RED_COLOR_DECLARATIONS =
    setOf(
        "color:red",
        "color:#f00",
        "color:#ff0000",
        "color:rgb(255,0,0)",
    )

package com.solthariel.pawchan.thread

import androidx.annotation.StringRes
import com.solthariel.pawchan.feature.thread.R.string as L

internal enum class ThreadSearchFlag(
    val token: String,
    @param:StringRes val title: Int,
) {
    MY("m", L.ui_search_flag_my),
    REPLIES("r", L.ui_search_flag_replies),
    ATTACHMENTS("a", L.ui_search_flag_attachments),
    DELETED("d", L.ui_search_flag_deleted),
    EDITED("e", L.ui_search_flag_edited),
    NEW("n", L.ui_search_flag_new),
    OP("op", L.ui_search_flag_author),
}

internal data class ThreadSearchTerm(
    val text: String,
    val excluded: Boolean,
    val flag: ThreadSearchFlag?,
)

internal fun parseThreadSearch(query: String): List<ThreadSearchTerm> =
    SEARCH_PART
        .findAll(query)
        .map { match ->
            val raw = match.value
            val excluded = raw.startsWith("-") || raw.startsWith(":-")
            val text =
                raw
                    .removePrefix(":")
                    .removePrefix("-")
                    .removeSurrounding("\"")
                    .lowercase()
            ThreadSearchTerm(
                text,
                excluded,
                if (raw.startsWith(":")) ThreadSearchFlag.entries.find { it.token == text } else null,
            )
        }.toList()

internal fun matchesThreadSearch(
    post: ThreadPostUi,
    terms: List<ThreadSearchTerm>,
    flag: ThreadSearchFlag?,
): Boolean {
    if (post.metadata.hidden || (flag != null && !post.matchesFlag(flag))) return false
    val text =
        listOf(
            post.id.toString(),
            post.author.orEmpty(),
            post.metadata.display.subject
                .orEmpty(),
            post.document.plainText,
        ).joinToString(" ")
            .lowercase()
    return terms.all { term ->
        val found = term.flag?.let(post::matchesFlag) ?: text.contains(term.text)
        if (term.excluded) !found else found
    }
}

/**
 * An empty query without a flag lists every visible post. The count is already known, so it is shown at once
 * instead of waiting for the background search.
 */
internal fun visiblePostIds(posts: List<ThreadPostUi>): List<Long> = posts.filter { !it.metadata.hidden }.map { it.id }

private fun ThreadPostUi.matchesFlag(flag: ThreadSearchFlag): Boolean =
    when (flag) {
        ThreadSearchFlag.MY -> metadata.changes.own
        ThreadSearchFlag.REPLIES -> metadata.changes.replyToMe
        ThreadSearchFlag.ATTACHMENTS -> attachments.isNotEmpty()
        ThreadSearchFlag.DELETED -> metadata.changes.deleted
        ThreadSearchFlag.EDITED -> metadata.changes.edited
        ThreadSearchFlag.NEW -> metadata.changes.new
        ThreadSearchFlag.OP -> metadata.changes.originalPoster
    }

private val SEARCH_PART = Regex("(?::?-)?\"[^\"]*\"|[^\\s]+")

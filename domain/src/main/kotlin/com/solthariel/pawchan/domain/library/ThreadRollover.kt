package com.solthariel.pawchan.domain.library

import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import java.net.URI

/** Ссылки на более новые треды той же доски, независимо от текста поста. */
fun rolloverCandidates(snapshot: ThreadSnapshot): List<ThreadAddress> =
    snapshot.posts
        .filterNot { it.deleted }
        .flatMap { post -> post.rolloverTargets(snapshot.address) }
        .distinct()

/** Не угадываем лимит, когда сервер его не сообщил. */
fun rolloverReady(
    old: ThreadSnapshot,
    bumpLimit: Int?,
): Boolean {
    val limit = bumpLimit?.takeIf { it > 0 } ?: return false
    // Count replies only: a conservative boundary across sites with differing counters.
    val replies = old.posts.count { !it.deleted && it.address.post.value != old.address.thread.value }
    return replies >= limit
}

/** Оба признака обязательны: подходящий заголовок и ссылка из ОП на старый тред. */
fun confirmsRollover(
    old: ThreadSnapshot,
    next: ThreadSnapshot,
): Boolean {
    val active = !next.flags.closed && !next.flags.archived
    val newerOnSameBoard =
        next.address.board == old.address.board && next.address.thread.value > old.address.thread.value
    val opening = next.posts.firstOrNull { it.address.post.value == next.address.thread.value }
    val linkedFromOpening = opening != null && old.address in opening.rolloverTargetsIncludingOlder(next.address)
    return active && newerOnSameBoard && sameTopic(old.subject, next.subject) && linkedFromOpening
}

fun sameTopic(
    first: String?,
    second: String?,
): Boolean {
    val a = normalizedSubject(first)
    val b = normalizedSubject(second)
    return a.isNotEmpty() && a == b
}

fun BoardAddress.followsRollovers(): Boolean = board.value != "b"

private fun BoardPost.rolloverTargets(old: ThreadAddress): Set<ThreadAddress> =
    rolloverTargetsIncludingOlder(old).filter { it.thread.value > old.thread.value }.toSet()

private fun BoardPost.rolloverTargetsIncludingOlder(current: ThreadAddress): Set<ThreadAddress> =
    content.document.runs
        .mapNotNull { run ->
            when (val link = run.link) {
                is PostLink.Reference -> link.thread
                is PostLink.External -> externalThread(link.url.value, current)
                is PostLink.Web -> null
                null -> null
            }
        }.filter { it.board == current.board }
        .toSet()

private fun externalThread(
    url: String,
    current: ThreadAddress,
): ThreadAddress? {
    val uri =
        try {
            URI(url)
        } catch (_: IllegalArgumentException) {
            null
        } ?: return null
    val match = trustedThreadPath(uri, current)
    val id =
        match
            ?.takeIf { it.groupValues[1].equals(current.board.board.value, ignoreCase = true) }
            ?.groupValues
            ?.get(2)
            ?.toLongOrNull()
            ?.let(com.solthariel.pawchan.domain.model.ThreadId::parse)
    return id?.let { ThreadAddress(current.board, it) }
}

private fun trustedThreadPath(
    uri: URI,
    current: ThreadAddress,
): MatchResult? {
    val host = uri.host?.lowercase()
    val path = uri.path
    val safe = uri.scheme == "https" && uri.userInfo == null && uri.port == -1 && path != null
    return if (!safe) {
        null
    } else {
        when (current.site.value) {
            "dvach" -> if (host in DVACH_HOSTS) DVACH_PATH.matchEntire(requireNotNull(path)) else null
            "4chan" -> if (host in FOUR_CHAN_HOSTS) FOUR_CHAN_PATH.matchEntire(requireNotNull(path)) else null
            else -> null
        }
    }
}

private fun normalizedSubject(subject: String?): String =
    subject
        .orEmpty()
        .lowercase()
        .trim()
        .replace(EDITION, "")
        .replace(WHITESPACE, " ")
        .trim()

private val EDITION = Regex("\\s*[№#]\\s*\\d+\\s*$")
private val WHITESPACE = Regex("\\s+")
private val DVACH_HOSTS = setOf("2ch.hk", "2ch.su", "2ch.pm", "2ch.org", "2ch.life")
private val FOUR_CHAN_HOSTS = setOf("boards.4chan.org", "boards.4channel.org")
private val DVACH_PATH = Regex("/([a-zA-Z0-9_]+)/res/(\\d+)\\.html")
private val FOUR_CHAN_PATH = Regex("/([a-zA-Z0-9_]+)/thread/(\\d+)(?:/.*)?")

/** Стабильный ключ треда для настроек автопереката. */
fun ThreadAddress.rolloverKey(): String = "${site.value}/${board.board.value}/${thread.value}"

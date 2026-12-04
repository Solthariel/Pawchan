package com.solthariel.pawchan.domain.library

import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadSnapshot

/**
 * Посты со словом «перекат», «перекот», «new thread» или «next thread» и ссылкой на более новый тред
 * той же доски.
 * Лучший кандидат первым: объявленный ОП, затем с большим числом упоминаний, затем самый ранний.
 */
fun rolloverCandidates(snapshot: ThreadSnapshot): List<RolloverCandidate> {
    val posts = snapshot.posts.filter { !it.deleted && it.announcesRollover() }
    val links = posts.flatMap { post -> post.rolloverTargets(snapshot.address).map { target -> target to post } }
    return links
        .groupBy({ it.first }, { it.second })
        .map { (thread, sources) ->
            RolloverCandidate(
                thread = thread,
                mentions = sources.distinctBy { it.address }.size,
                byOriginalPoster = sources.any { it.content.metadata.originalPoster },
                firstPost = sources.minOf { it.address.post.value },
            )
        }.sortedWith(
            compareByDescending<RolloverCandidate> { it.byOriginalPoster }
                .thenByDescending { it.mentions }
                .thenBy { it.firstPost },
        )
}

/** Новый тред, на который ведут посты-перекаты старого. */
data class RolloverCandidate(
    val thread: ThreadAddress,
    /** Сколько разных постов-перекатов ведут сюда. */
    val mentions: Int,
    /** Перекат объявил автор старого треда. */
    val byOriginalPoster: Boolean,
    /** Номер первого такого поста: из равных побеждает ранний перекат. */
    val firstPost: Long,
)

/**
 * Хватает ли признаков, чтобы уйти за кандидатом. Тред, дошедший до бамп-лимита, закрытый или архивный,
 * перекатывается за лучшим кандидатом. Ранний перекат (например, на 200 постах при лимите 500) засчитывается,
 * только если его объявил ОП или на новый тред ведут два разных поста.
 */
fun rolloverReady(
    old: ThreadSnapshot,
    candidate: RolloverCandidate,
    bumpLimit: Int?,
): Boolean {
    val limit = bumpLimit?.takeIf { it > 0 } ?: DEFAULT_BUMP_LIMIT
    val finished = old.flags.closed || old.flags.archived || old.posts.count { !it.deleted } >= limit
    return finished || candidate.byOriginalPoster || candidate.mentions >= STRONG_MENTIONS
}

/** Новый тред продолжает старый: открыт, с той же доски и ссылается на старый, совпадает темой или перекат от ОП. */
fun confirmsRollover(
    old: ThreadSnapshot,
    next: ThreadSnapshot,
    byOriginalPoster: Boolean,
): Boolean {
    val open = !next.flags.closed && !next.flags.archived && next.address.board == old.address.board
    val opening = next.posts.firstOrNull()
    val runs = opening?.content?.document?.runs ?: emptyList()
    val linksBack = runs.any { (it.link as? PostLink.Reference)?.thread == old.address }
    return open && (byOriginalPoster || linksBack || sameTopic(old.subject, next.subject))
}

/** Общая тема: есть общее слово названия, кроме чисел, коротких слов и «тред». «Аниме №12» и «Аниме №13» — одна. */
fun sameTopic(
    first: String?,
    second: String?,
): Boolean {
    val words = topicWords(first)
    return words.isNotEmpty() && topicWords(second).any { it in words }
}

/** Перекаты — обычай тематических досок; в /b/ «перекат» чаще шутка, туда автоперекат не ходит. */
fun BoardAddress.followsRollovers(): Boolean = board.value != RANDOM_BOARD

/** Ссылки поста на более новые треды той же доски. */
private fun BoardPost.rolloverTargets(old: ThreadAddress): Set<ThreadAddress> {
    val references = content.document.runs.mapNotNull { (it.link as? PostLink.Reference)?.thread }
    return references.filter { it.board == old.board && it.thread.value > old.thread.value }.toSet()
}

private fun BoardPost.announcesRollover(): Boolean {
    val text = content.document.plainText.lowercase()
    return ROLLOVER_WORDS.any { it in text }
}

private fun topicWords(subject: String?): Set<String> {
    val words = subject.orEmpty().lowercase().split(NON_WORD)
    return words.filter { it.length >= MIN_TOPIC_WORD && it.any(Char::isLetter) && it !in TOPIC_STOP_WORDS }.toSet()
}

/** Бамп-лимит 2ch по умолчанию, если доска не прислала свой. */
private const val DEFAULT_BUMP_LIMIT = 500
private const val STRONG_MENTIONS = 2
private const val MIN_TOPIC_WORD = 4
private const val RANDOM_BOARD = "b"
private val ROLLOVER_WORDS = listOf("перекат", "перекот", "new thread", "next thread")
private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")
private val TOPIC_STOP_WORDS = setOf("тред", "треда", "треды", "thread", "general", "общий", "новый", "перекат")

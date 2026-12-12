package com.solthariel.pawchan.domain.filter

import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.domain.model.PostTextRun

/**
 * The document without the text of [matches] (positions in [PostDocument.plainText]) and the spaces and marks they
 * leave orphaned. A match that touches an ordinary web link removes the whole link, so no half address stays behind.
 * `>>N` references and server-marked answers keep their text whole: a match inside one is ignored.
 */
fun PostDocument.withoutMatches(matches: List<IntRange>): PostDocument {
    val spans = runSpans()
    val plan =
        pointCutPlan(
            plainText,
            matches,
            links = spans.filter { it.run.link.isCuttableLink() }.map { it.range },
            kept = spans.filter { it.keepsText }.map { it.range },
        )
    return if (plan.deleted.isEmpty()) this else PostDocument(spans.mapNotNull { it.after(plan.deleted) })
}

private class RunSpan(
    val run: PostTextRun,
    val range: IntRange,
) {
    val keepsText: Boolean = run.monkeyBlock != null || run.link is PostLink.Reference

    /** The run without the deleted characters; a link goes whole or stays whole. */
    fun after(deleted: List<IntRange>): PostTextRun? =
        when {
            keepsText -> run
            run.link != null -> run.takeUnless { range.all { position -> deleted.any { position in it } } }
            else -> run.withoutRanges(range.first, deleted)
        }
}

private fun PostDocument.runSpans(): List<RunSpan> {
    var offset = 0
    return runs.map { run ->
        val start = offset
        offset += run.text.length
        RunSpan(run, start until offset)
    }
}

private fun PostLink?.isCuttableLink(): Boolean = this is PostLink.Web || this is PostLink.External

private fun PostTextRun.withoutRanges(
    start: Int,
    ranges: List<IntRange>,
): PostTextRun? {
    val kept = StringBuilder()
    text.forEachIndexed { index, char ->
        val position = start + index
        if (ranges.none { position in it }) kept.append(char)
    }
    return if (kept.isEmpty()) null else copy(text = kept.toString())
}

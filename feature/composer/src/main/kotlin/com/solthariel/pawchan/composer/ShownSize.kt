package com.solthariel.pawchan.composer

import com.solthariel.pawchan.core.ui.formatByteSizeForUi

/** What the size slot of the attachment summary shows: [text] and whether it is the settled result. */
internal data class ShownSize(
    val text: String,
    val settled: Boolean,
)

/**
 * While the output size is being measured the slot keeps the last known size (dimmed) instead of a bare "…", so the
 * centred row does not jump back and forth; only the settled result may change the width.
 */
internal fun shownReencodingSize(
    calculating: Boolean,
    bytes: Long?,
    lastKnown: String?,
): ShownSize {
    if (calculating) return ShownSize(lastKnown ?: "…", false)
    return ShownSize(bytes?.let(::formatByteSizeForUi) ?: "?", true)
}

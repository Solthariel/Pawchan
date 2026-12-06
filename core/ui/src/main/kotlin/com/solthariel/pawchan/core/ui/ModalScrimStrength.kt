package com.solthariel.pawchan.core.ui

/** Historical normal dim and the user-selected stronger media dim, each drawn once. */
enum class ModalScrimStrength {
    STANDARD,
    MEDIA,
    NONE,
    ;

    fun alpha(): Float =
        when (this) {
            STANDARD -> MODAL_SCRIM_ALPHA
            MEDIA -> MEDIA_SCRIM_ALPHA
            NONE -> 0f
        }
}

/** Theme.Material backgroundDimAmount inherited by the original native dialogs. */
internal const val MODAL_SCRIM_ALPHA = 0.6f

/** User-selected rounding of the old combined media backdrop (approximately 88.8%). */
private const val MEDIA_SCRIM_ALPHA = 0.9f

/**
 * Opacity a full-screen backdrop must draw so the page ends up dimmed by [target] when it already carries [behind].
 * The page scrim stays where it is, so opening or closing a viewer never shows the page undimmed.
 */
fun scrimOverDim(
    target: Float,
    behind: Float,
): Float = if (behind >= target) 0f else 1f - (1f - target) / (1f - behind)

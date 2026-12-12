package com.solthariel.pawchan.media

import kotlin.math.max
import kotlin.math.min

/**
 * Pixel size at which the viewer decodes a long image (thread screenshot, comic strip, panorama): its own size, so the
 * text stays sharp at 1:1 zoom. Other images are decoded to the size of the screen, as before.
 */
internal data class ViewerDecodeSize(
    val width: Int,
    val height: Int,
) {
    /** A hardware bitmap larger than the GPU texture limit is not drawn, so such images stay software bitmaps. */
    val allowsHardware: Boolean get() = width <= HARDWARE_BITMAP_MAX_SIDE && height <= HARDWARE_BITMAP_MAX_SIDE
}

/** The own size of a long image that fits the pixel budget; null for everything else and for unknown dimensions. */
internal fun viewerDecodeSize(
    width: Int,
    height: Int,
): ViewerDecodeSize? {
    if (width <= 0 || height <= 0) return null
    val ratio = max(width, height).toFloat() / min(width, height)
    val withinBudget = width.toLong() * height <= LONG_IMAGE_MAX_PIXELS
    return if (ratio >= LONG_IMAGE_MIN_RATIO && withinBudget) ViewerDecodeSize(width, height) else null
}

private const val LONG_IMAGE_MIN_RATIO = 2.5f
private const val LONG_IMAGE_MAX_PIXELS = 16_000_000L
private const val HARDWARE_BITMAP_MAX_SIDE = 4096

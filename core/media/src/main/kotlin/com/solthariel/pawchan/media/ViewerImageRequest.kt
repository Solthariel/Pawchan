package com.solthariel.pawchan.media

import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.maxBitmapSize
import coil3.size.Size
import coil3.size.SizeResolver

/**
 * The request for a viewer page: the size of the screen, or the image's own size for a long image. Coil caps a
 * bitmap at 4096 px by default and would shrink and blur a long screenshot, so the cap is lifted to the image's
 * own size.
 */
internal fun ImageRequest.forViewer(
    resolver: SizeResolver,
    decode: ViewerDecodeSize?,
): ImageRequest {
    val builder = newBuilder()
    if (decode == null) return builder.size(resolver).build()
    val size = Size(decode.width, decode.height)
    return builder
        .size(size)
        .maxBitmapSize(size)
        .allowHardware(decode.allowsHardware)
        .build()
}

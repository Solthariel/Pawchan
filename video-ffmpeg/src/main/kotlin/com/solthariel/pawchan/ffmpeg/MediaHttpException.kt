package com.solthariel.pawchan.ffmpeg

import java.io.IOException

/** The media server answered the sequential GET with [status] instead of 200. */
class MediaHttpException(
    val status: Int,
) : IOException("Video HTTP $status")

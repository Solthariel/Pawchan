package com.solthariel.pawchan.threads

import androidx.compose.runtime.staticCompositionLocalOf

internal data class ThreadsPanel(
    val onFullScreen: () -> Unit,
)

internal val LocalThreadsPanel = staticCompositionLocalOf<ThreadsPanel?> { null }

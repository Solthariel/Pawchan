package com.solthariel.pawchan.thread

import androidx.compose.runtime.compositionLocalOf

/**
 * Автоприкрепление этого треда: включено ли оно, есть ли папка загрузок и куда открыть выбор папки доски.
 * Приложение хранит папки и порядок, тред только показывает пункты меню.
 */
data class ThreadAutoAttachAction(
    val available: Boolean,
    val enabled: Boolean,
    val toggle: () -> Unit,
    val chooseFolder: () -> Unit,
    /** Без папки загрузок пункт меню сам открывает её выбор. */
    val chooseDownloads: () -> Unit,
)

val LocalThreadAutoAttach = compositionLocalOf<ThreadAutoAttachAction?> { null }

package com.solthariel.pawchan.thread

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Переход из треда к правилам автоскрытия (раздел настроек). Даёт приложение; без него кнопки
 * «Открыть автоскрытие» в окне «Скрытые посты» нет.
 */
val LocalOpenAutohide = staticCompositionLocalOf<(() -> Unit)?> { null }

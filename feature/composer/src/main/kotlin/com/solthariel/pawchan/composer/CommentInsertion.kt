package com.solthariel.pawchan.composer

import androidx.compose.runtime.staticCompositionLocalOf

/** Что вставляет кнопка бота: имя и пробел, чтобы сразу писать вопрос. */
internal const val MONKEY_MENTION = "@monkey "

/**
 * Вставляет [insertion] на место курсора (или заменяет выделение) и ставит курсор за вставкой.
 * Перед вставкой нужен пробел, если слева слово, а не начало строки или пробел.
 */
internal fun insertAtCursor(
    edit: CommentEdit,
    insertion: String,
): CommentEdit {
    val start = minOf(edit.selectionStart, edit.selectionEnd).coerceIn(0, edit.text.length)
    val end = maxOf(edit.selectionStart, edit.selectionEnd).coerceIn(start, edit.text.length)
    val before = edit.text.substring(0, start)
    val gap = if (before.isNotEmpty() && !before.last().isWhitespace()) " " else ""
    val caret = before.length + gap.length + insertion.length
    return CommentEdit(before + gap + insertion + edit.text.substring(end), caret, caret)
}

/**
 * Мост от нижней капсулы к полю комментария: курсор и выделение знает только поле, а кнопка стоит вне его.
 * Поле регистрирует [target], пока оно на экране; без поля вставка ничего не делает.
 */
internal class ComposerInsertion {
    var target: ((String) -> Unit)? = null

    fun insert(text: String) = target?.invoke(text)
}

internal val LocalComposerInsertion = staticCompositionLocalOf<ComposerInsertion?> { null }

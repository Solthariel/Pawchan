package com.solthariel.pawchan.threads

/** Выделение включается через меню; галочка показывается только у выбранной строки. */
internal data class ThreadRowMode(
    val selecting: Boolean = false,
    val selected: Boolean = false,
)

package com.solthariel.pawchan.library

/** Where the search of the threads looks: the titles, the text of the posts that were loaded, or both. */
internal enum class ThreadSearchScope {
    ALL,
    TITLES,
    TEXT,
    ;

    val usesTitles: Boolean
        get() = this != TEXT

    val usesText: Boolean
        get() = this != TITLES
}

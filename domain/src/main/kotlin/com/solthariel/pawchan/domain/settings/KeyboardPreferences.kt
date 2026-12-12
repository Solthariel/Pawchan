package com.solthariel.pawchan.domain.settings

/** Independent automatic focus for the three existing field groups; all three are off until the user turns one on. */
data class KeyboardPreferences(
    val search: Boolean = DEFAULT_AUTO_OPEN_KEYBOARD,
    val board: Boolean = DEFAULT_AUTO_OPEN_KEYBOARD,
    val composer: Boolean = DEFAULT_AUTO_OPEN_KEYBOARD,
)

const val DEFAULT_AUTO_OPEN_KEYBOARD = false

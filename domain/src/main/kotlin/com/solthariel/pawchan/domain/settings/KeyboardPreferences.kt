package com.solthariel.pawchan.domain.settings

/** Independent automatic focus for the three existing field groups. */
data class KeyboardPreferences(
    val search: Boolean = true,
    val board: Boolean = true,
    val composer: Boolean = true,
)

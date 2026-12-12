package com.solthariel.pawchan.composer

/** What the editor header reports back: closing the screen and changing the draft. */
internal data class ComposerHeaderActions(
    val onClose: () -> Unit,
    val onChange: (ComposerDraftState) -> Unit,
)

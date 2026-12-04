package com.solthariel.pawchan

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.solthariel.pawchan.composer.commentKeyboardOptions
import org.junit.Assert.assertEquals
import org.junit.Test

class ComposerCommentKeyboardTest {
    @Test
    fun keyboardKeepsItsOldBehaviourUnlessCapitalizationIsEnabled() {
        assertEquals(KeyboardOptions.Default, commentKeyboardOptions(capitalize = false))
        assertEquals(KeyboardCapitalization.Sentences, commentKeyboardOptions(capitalize = true).capitalization)
    }
}

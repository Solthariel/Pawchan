package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.solthariel.pawchan.domain.settings.KeyboardPreferences
import com.solthariel.pawchan.settings.KeyboardSettingsDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class KeyboardDialogRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun independentlyChangesAndSavesOneGroup() {
        val saved = mutableStateOf(KeyboardPreferences())
        compose.setContent {
            MaterialTheme { KeyboardSettingsDialog(saved.value, { saved.value = it }, {}) }
        }
        compose
            .onNodeWithText("Поиск")
            .assertIsOff()
            .performClick()
            .assertIsOn()
        compose.onNodeWithText("Выбор доски").assertIsOff()
        compose.onNodeWithText("Новое сообщение").assertIsOff()
        compose.onNodeWithText("Готово").performClick()
        compose.runOnIdle { assertEquals(KeyboardPreferences(search = true), saved.value) }
    }

    @Test fun cancelDoesNotSaveDraft() {
        val saved = mutableStateOf(KeyboardPreferences())
        val visible = mutableStateOf(true)
        compose.setContent {
            MaterialTheme {
                if (visible.value) KeyboardSettingsDialog(saved.value, { saved.value = it }, { visible.value = false })
            }
        }
        compose.onNodeWithText("Новое сообщение").performClick()
        compose.onNodeWithText("Отмена").performClick()
        compose.runOnIdle { assertEquals(KeyboardPreferences(), saved.value) }
    }
}

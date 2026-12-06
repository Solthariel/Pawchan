package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.solthariel.pawchan.settings.SettingsItem
import com.solthariel.pawchan.settings.SettingsItemRow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Короткое выбранное значение стоит справа от названия, длинное остаётся под ним. */
class SettingsValueRowRuntimeTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(option: String) {
        compose.setContent {
            MaterialTheme {
                SettingsItemRow(SettingsItem.Choice("Интервал проверки", listOf(option, "Другое"), 0) {})
            }
        }
    }

    @Test
    fun aShortValueIsOnTheRightOnTheSameLine() {
        show("15 минут")
        val title = bounds("Интервал проверки")
        val value = bounds("15 минут")
        assertTrue("value starts after the title ends", value.left >= title.right)
        assertTrue("value shares the title line", value.top < title.bottom)
    }

    @Test
    fun aLongValueStaysBelowTheTitle() {
        val long = "Поиск · Доска · Отправка сообщения"
        show(long)
        val title = bounds("Интервал проверки")
        val value = bounds(long)
        assertTrue("long value sits under the title", value.top >= title.bottom)
    }

    private fun bounds(text: String): androidx.compose.ui.geometry.Rect =
        compose
            .onNodeWithText(text, useUnmergedTree = true)
            .fetchSemanticsNode()
            .boundsInRoot
}

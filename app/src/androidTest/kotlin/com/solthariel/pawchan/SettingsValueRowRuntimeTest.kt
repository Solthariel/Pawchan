package com.solthariel.pawchan

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.solthariel.pawchan.settings.SettingsItem
import com.solthariel.pawchan.settings.SettingsItemRow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** Значение выбора, короткое или длинное, всегда стоит под названием. */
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
    fun aShortValueIsBelowTheTitleToo() {
        show("15 минут")
        val title = bounds("Интервал проверки")
        val value = bounds("15 минут")
        assertTrue("short value sits under the title", value.top >= title.bottom)
        assertTrue("value starts at the title's left edge", kotlin.math.abs(value.left - title.left) < 1f)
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

package com.solthariel.pawchan

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.settings.SettingsItem
import com.solthariel.pawchan.settings.SettingsItemRow
import org.junit.Rule
import org.junit.Test

class SettingsSummaryLineRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun longSummaryIsCutToOneLineAndKeepsTheTwoLineRowHeight() {
        val long = "Очень длинное описание строки настроек ".repeat(LONG_REPEATS)
        compose.setContent {
            MaterialTheme {
                Column(Modifier.width(320.dp)) {
                    SettingsItemRow(SettingsItem.Action("Короткая строка", "Коротко", onClick = {}))
                    SettingsItemRow(SettingsItem.Action("Длинная строка", long, onClick = {}))
                    SettingsItemRow(SettingsItem.Toggle("Длинный переключатель", long, false) {})
                }
            }
        }
        compose.onNode(hasText("Короткая строка") and hasClickAction()).assertHeightIsEqualTo(72.dp)
        compose.onNode(hasText("Длинная строка") and hasClickAction()).assertHeightIsEqualTo(72.dp)
        compose.onNode(hasText("Длинный переключатель") and hasClickAction()).assertHeightIsEqualTo(72.dp)
    }

    private companion object {
        const val LONG_REPEATS = 8
    }
}

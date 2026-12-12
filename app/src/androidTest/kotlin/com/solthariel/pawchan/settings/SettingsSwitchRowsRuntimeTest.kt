package com.solthariel.pawchan.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import com.solthariel.pawchan.domain.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Every switch of the settings screens, drawn as a real row: it shows its state and reports the opposite value.
 * A dependent switch that is gray keeps its state, is not enabled and reports nothing.
 */
class SettingsSwitchRowsRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test fun everySwitchRowMirrorsItsStateAndReportsTheOppositeValueOnClick() {
        var content = emptyMap<SettingsSection, List<SettingsGroup>>()
        var row by mutableStateOf<SettingsItem>(SettingsItem.Toggle("Пусто", null, false) {})
        compose.setContent {
            MaterialTheme {
                val groups =
                    settingsContent(
                        SettingsUiState(app = AppSettings()),
                        SettingsActions({}, {}, {}),
                        SettingsEnvironment(null, {}),
                    )
                SideEffect { content = groups }
                SettingsItemRow(row)
            }
        }
        val toggles = compose.runOnIdle { toggleItems(content) }
        assertTrue("only ${toggles.size} switches were found", toggles.size >= MIN_SWITCHES)
        // Зависимый тумблер при настройках по умолчанию серый («Оставлять старый тред» без перекатов).
        assertTrue("no disabled switch was found", toggles.any { !it.enabled })
        toggles.forEach { toggle ->
            val received = mutableListOf<Boolean>()
            compose.runOnIdle { row = toggle.copy(onChange = { received += it }) }
            val node = compose.onNode(hasText(toggle.title) and isToggleable())
            if (toggle.checked) node.assertIsOn() else node.assertIsOff()
            if (toggle.enabled) node.assertIsEnabled() else node.assertIsNotEnabled()
            node.performClick()
            val expected = if (toggle.enabled) listOf(!toggle.checked) else emptyList()
            compose.runOnIdle { assertEquals(toggle.title, expected, received) }
        }
    }

    private fun toggleItems(content: Map<SettingsSection, List<SettingsGroup>>): List<SettingsItem.Toggle> {
        val groups = content.values.flatten()
        val items = groups.flatMap { it.items }
        return items.filterIsInstance<SettingsItem.Toggle>()
    }

    private companion object {
        const val MIN_SWITCHES = 25
    }
}

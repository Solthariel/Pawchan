package com.solthariel.pawchan.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import com.solthariel.pawchan.R
import com.solthariel.pawchan.domain.settings.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Drives every switch, choice and scale of the real settings screens, so a control that is wired to the wrong
 * field, to nothing, or to two things at once fails here by name instead of surprising a user.
 */
class SettingsControlsMatrixRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private var app by mutableStateOf(AppSettings())
    private var content = emptyMap<SettingsSection, List<SettingsGroup>>()

    private data class Control(
        val key: String,
        val item: SettingsItem,
    )

    @Test fun everySwitchChangesItsOwnSettingAndNothingElse() {
        show()
        val keys = keysOf<SettingsItem.Toggle>()
        assertTrue("only ${keys.size} switches were found", keys.size >= MIN_SWITCHES)
        assertEquals(emptyList<String>(), keys.flatMap { checkSwitch(it) })
    }

    @Test fun everyScaleStoresTheValueItShows() {
        show()
        val keys = keysOf<SettingsItem.Scale>()
        assertTrue("only ${keys.size} scales were found", keys.size >= MIN_SCALES)
        assertEquals(emptyList<String>(), keys.flatMap { checkScale(it) })
    }

    @Test fun everyChoiceStoresTheOptionItShows() {
        show()
        val keys = keysOf<SettingsItem.Choice>()
        assertTrue("only ${keys.size} choices were found", keys.size >= MIN_CHOICES)
        assertEquals(emptyList<String>(), keys.flatMap { checkChoice(it) })
    }

    @Test fun controlTitlesAreUniqueInsideTheirGroup() {
        show()
        val duplicates =
            compose.runOnIdle {
                content.flatMap { (section, groups) ->
                    groups.flatMap { group ->
                        group.items
                            .groupingBy { it.title }
                            .eachCount()
                            .filter { it.value > 1 }
                            .keys
                            .map { "${section.name}/${group.title}/$it" }
                    }
                }
            }
        assertEquals(emptyList<String>(), duplicates)
    }

    private fun checkSwitch(key: String): List<String> {
        reset()
        val original = snapshot()
        val before = switches()
        val old = before.getValue(key)
        drive(key) { (it as SettingsItem.Toggle).onChange(!old) }
        val after = switches()
        val problems = mutableListOf<String>()
        if (snapshot() == original) problems += "$key: the setting did not change"
        if (after[key] != !old) problems += "$key: the switch does not show the new value"
        val others = before.filter { (other, value) -> other != key && after[other]?.let { it != value } == true }
        if (others.isNotEmpty()) problems += "$key: also flipped ${others.keys}"
        drive(key) { (it as SettingsItem.Toggle).onChange(old) }
        if (snapshot() != original) problems += "$key: turning it back did not restore the setting"
        return problems
    }

    private fun checkScale(key: String): List<String> {
        reset()
        val original = snapshot()
        val scale = control<SettingsItem.Scale>(key)
        val target = if (scale.value == scale.range.last) scale.range.first else scale.range.last
        drive(key) { (it as SettingsItem.Scale).onChange(target) }
        val shown = control<SettingsItem.Scale>(key).value
        return buildList {
            if (snapshot() == original) add("$key: the value did not change")
            if (shown != target) add("$key: shows $shown after being set to $target")
        }
    }

    private fun checkChoice(key: String): List<String> {
        reset()
        val original = snapshot()
        val choice = control<SettingsItem.Choice>(key)
        val target = (choice.selected + 1).mod(choice.options.size)
        drive(key) { (it as SettingsItem.Choice).onSelect(target) }
        val shown = control<SettingsItem.Choice>(key).selected
        return buildList {
            if (snapshot() == original) add("$key: the option did not change")
            if (shown != target) add("$key: shows option $shown after choosing $target")
        }
    }

    private fun show() {
        compose.setContent {
            MaterialTheme {
                val groups =
                    settingsContent(
                        SettingsUiState(app = app),
                        SettingsActions({}, { change -> app = change(app) }, {}),
                        SettingsEnvironment(null, {}),
                    )
                SideEffect { content = groups }
            }
        }
        compose.waitForIdle()
    }

    private fun reset() {
        compose.runOnIdle { app = AppSettings() }
        compose.waitForIdle()
    }

    private fun snapshot(): AppSettings = compose.runOnIdle { app }

    private fun switches(): Map<String, Boolean> =
        compose.runOnIdle {
            val toggles = controls().filter { it.item is SettingsItem.Toggle }
            toggles.associate { it.key to (it.item as SettingsItem.Toggle).checked }
        }

    private fun drive(
        key: String,
        action: (SettingsItem) -> Unit,
    ) {
        compose.runOnIdle { action(controls().first { it.key == key }.item) }
        compose.waitForIdle()
    }

    private inline fun <reified T : SettingsItem> control(key: String): T =
        compose.runOnIdle { controls().first { it.key == key }.item as T }

    private inline fun <reified T : SettingsItem> keysOf(): List<String> =
        compose.runOnIdle { controls().filter { it.item is T }.map { it.key } }

    /** Controls that touch the system (permission, language, mirror host, theme) are covered by their own tests. */
    private fun controls(): List<Control> {
        val seen = mutableMapOf<String, Int>()
        val skipped = skippedTitles()
        return content.flatMap { (section, groups) ->
            groups.flatMap { group ->
                group.items.filter { it.title !in skipped }.map { item ->
                    val base = "${section.name}/${group.title}/${item.title}"
                    val count = (seen[base] ?: 0) + 1
                    seen[base] = count
                    Control(if (count == 1) base else "$base#$count", item)
                }
            }
        }
    }

    private fun skippedTitles(): Set<String> {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val ids =
            listOf(
                R.string.ui_reply_notifications,
                R.string.ui_new_post_notifications,
                R.string.interface_language,
                R.string.ui_site_mirror,
                R.string.ui_theme_mode,
            )
        return ids.map { context.getString(it) }.toSet()
    }

    private companion object {
        const val MIN_SWITCHES = 25
        const val MIN_SCALES = 3
        const val MIN_CHOICES = 8
    }
}

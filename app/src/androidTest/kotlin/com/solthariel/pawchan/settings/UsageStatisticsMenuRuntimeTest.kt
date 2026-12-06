package com.solthariel.pawchan.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import com.solthariel.pawchan.R
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class UsageStatisticsMenuRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val postCount = context.getString(R.string.ui_postcount_statistics_on_sending)
    private val reset = context.getString(R.string.ui_reset_statistics)
    private val menu = context.getString(R.string.ui_statistics_menu)

    @Test fun postCountItemFlipsTheSettingEachTimeAndClosesTheMenu() {
        val changes = mutableListOf<Boolean>()
        var enabled by mutableStateOf(false)
        compose.setContent {
            MaterialTheme { UsageStatisticsMenu(enabled, null, { changes += it }, {}) }
        }
        compose.onNodeWithContentDescription(menu).performClick()
        compose.onNodeWithText(postCount).performClick()
        compose.onNodeWithText(postCount).assertDoesNotExist()
        compose.runOnIdle { enabled = true }
        compose.onNodeWithContentDescription(menu).performClick()
        compose.onNodeWithText(postCount).performClick()
        compose.runOnIdle { assertEquals(listOf(true, false), changes) }
    }

    @Test fun resetItemCallsResetAndClosesTheMenu() {
        var resets = 0
        compose.setContent { MaterialTheme { UsageStatisticsMenu(false, null, {}, { resets++ }) } }
        compose.onNodeWithContentDescription(menu).performClick()
        compose.onNodeWithText(reset).performClick()
        compose.onNodeWithText(reset).assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, resets) }
    }

    @Test fun theMenuStaysClosedUntilTheButtonIsPressed() {
        compose.setContent { MaterialTheme { UsageStatisticsMenu(false, null, {}, {}) } }
        compose.onNodeWithText(postCount).assertDoesNotExist()
        compose.onNodeWithText(reset).assertDoesNotExist()
        compose.onNodeWithContentDescription(menu).performClick()
        compose.onNodeWithText(postCount).assertExists()
        compose.onNodeWithText(reset).assertExists()
    }
}

package com.solthariel.pawchan.settings

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.solthariel.pawchan.core.ui.AppNoticeHost
import com.solthariel.pawchan.data.maintenance.BackupProtection
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BackupPasswordDialogRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private val confirmed = mutableListOf<String?>()
    private var closed = 0
    private val password = "p".repeat(BackupProtection.MIN_PASSWORD_CHARS + 3)

    @Test fun newBackupStartsProtectedAndNeedsTwoMatchingPasswords() {
        show(creating = true)
        compose.onNode(isToggleable()).assertIsOn()
        compose.onNodeWithText(CONTINUE).assertIsNotEnabled()
        compose.onNodeWithText(PASSWORD).performTextInput(password)
        compose.onNodeWithText(CONTINUE).assertIsNotEnabled()
        compose.onNodeWithText(REPEAT).performTextInput(password + "x")
        compose.onNodeWithText(CONTINUE).assertIsNotEnabled()
    }

    @Test fun matchingPasswordsConfirmWithThePassword() {
        show(creating = true)
        compose.onNodeWithText(PASSWORD).performTextInput(password)
        compose.onNodeWithText(REPEAT).performTextInput(password)
        compose.onNodeWithText(CONTINUE).assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(listOf<String?>(password), confirmed) }
    }

    @Test fun switchingProtectionOffHidesThePasswordAndConfirmsWithoutOne() {
        show(creating = true)
        compose.onNode(isToggleable()).performClick().assertIsOff()
        compose.onNodeWithText(PASSWORD).assertDoesNotExist()
        compose.onNodeWithText(REPEAT).assertDoesNotExist()
        compose.onNodeWithText(CONTINUE).assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(listOf<String?>(null), confirmed) }
    }

    @Test fun openingABackupAsksForOnePasswordAndHasNoSwitch() {
        show(creating = false)
        compose.onAllNodes(isToggleable()).assertCountEquals(0)
        compose.onNodeWithText(REPEAT).assertDoesNotExist()
        compose.onNodeWithText(OPEN).assertIsNotEnabled()
        compose.onNodeWithText(PASSWORD).performTextInput(password)
        compose.onNodeWithText(OPEN).assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals(listOf<String?>(password), confirmed) }
    }

    @Test fun cancelClosesWithoutConfirming() {
        show(creating = true)
        compose.onNodeWithText(CANCEL).performClick()
        compose.runOnIdle {
            assertEquals(1, closed)
            assertEquals(emptyList<String?>(), confirmed)
        }
    }

    @Test fun aBusyDialogLocksTheSwitchAndBothButtons() {
        show(creating = true, busy = true)
        compose.onNode(isToggleable()).assertIsNotEnabled()
        compose.onNodeWithText(PROCESSING).assertIsNotEnabled()
        compose.onNodeWithText(CANCEL).assertIsNotEnabled()
    }

    private fun show(
        creating: Boolean,
        busy: Boolean = false,
    ) {
        compose.setContent {
            MaterialTheme {
                AppNoticeHost {
                    BackupPasswordDialog(creating, busy, null, { closed++ }, { confirmed += it?.concatToString() })
                }
            }
        }
    }

    private companion object {
        const val PASSWORD = "Пароль"
        const val REPEAT = "Повторите пароль"
        const val CONTINUE = "Продолжить"
        const val OPEN = "Открыть"
        const val CANCEL = "Отмена"
        const val PROCESSING = "Обработка…"
    }
}

package com.solthariel.pawchan.security

import androidx.activity.compose.LocalActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.ViewModelStore
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AppLockStartupUiTest {
    @get:Rule val compose = createComposeRule()
    private val owner = ViewModelStore()
    private lateinit var store: ControlledStorage
    private lateinit var session: AppLockSession

    @Before fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        store = ControlledStorage(AppLockStore(context, "startup_ui_test"))
        compose.runOnIdle {
            session = AppLockSession(store)
            owner.put("lock", session)
        }
    }

    @After fun tearDown() {
        compose.runOnIdle { owner.clear() }
    }

    @Test fun unconfiguredPinNeverShowsUnlockScreen() {
        showHost()
        compose.onNodeWithText("Введите PIN-код").assertDoesNotExist()
        compose.onNodeWithText("Protected content").assertDoesNotExist()
        compose.runOnIdle { store.result.complete(LockConfiguration(enabled = false)) }
        compose.onNodeWithText("Protected content").assertIsDisplayed()
        compose.onNodeWithText("Введите PIN-код").assertDoesNotExist()
    }

    @Test fun configuredPinShowsUnlockOnlyAfterConfigurationIsKnown() {
        showHost()
        compose.onNodeWithText("Введите PIN-код").assertDoesNotExist()
        compose.onNodeWithText("Protected content").assertDoesNotExist()
        compose.runOnIdle { store.result.complete(LockConfiguration(enabled = true)) }
        compose.onNodeWithText("Введите PIN-код").assertIsDisplayed()
        compose.onNodeWithText("Protected content").assertDoesNotExist()
    }

    @Test fun failedReadShowsRetryWithoutExposingContentOrPin() {
        showHost()
        compose.runOnIdle { store.result.completeExceptionally(IllegalStateException("read failed")) }
        compose.onNodeWithText("Повторить").assertIsDisplayed()
        compose.onNodeWithText("Введите PIN-код").assertDoesNotExist()
        compose.onNodeWithText("Protected content").assertDoesNotExist()
        store.result = CompletableDeferred()
        compose.onNodeWithText("Повторить").performClick()
        compose.onNodeWithText("Введите PIN-код").assertDoesNotExist()
        compose.runOnIdle { store.result.complete(LockConfiguration(enabled = true)) }
        compose.onNodeWithText("Введите PIN-код").assertIsDisplayed()
        compose.onNodeWithText("Protected content").assertDoesNotExist()
    }

    private fun showHost() {
        compose.setContent {
            val activity = requireNotNull(LocalActivity.current)
            MaterialTheme { AppLockScreenHost(activity, session) { Text("Protected content") } }
        }
    }
}

private class ControlledStorage(
    delegate: AppLockStorage,
) : AppLockStorage by delegate {
    var result = CompletableDeferred<LockConfiguration>()

    override suspend fun read(): LockConfiguration = result.await()

    override suspend fun retryRemainingMillis(): Long = 0L
}

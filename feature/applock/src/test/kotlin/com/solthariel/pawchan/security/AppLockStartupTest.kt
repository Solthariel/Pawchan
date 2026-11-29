package com.solthariel.pawchan.security

import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AppLockStartupTest {
    @Test fun waitsForConfigurationAndNeverExposesProtectedContentEarly() =
        runTest {
            Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
            val owner = ViewModelStore()
            try {
                for (enabled in listOf(false, true)) {
                    val pending = CompletableDeferred<LockConfiguration>()
                    val store = FakeLockStorage(enabled).apply { onRead = { pending.await() } }
                    val model = AppLockSession(store) { testScheduler.currentTime }
                    owner.put("lock-$enabled", model)
                    assertTrue(model.isStartupPending)
                    assertFalse(model.isAccessAllowed())
                    pending.complete(LockConfiguration(enabled = enabled))
                    runCurrent()
                    assertFalse(model.isStartupPending)
                    assertTrue(model.state.value.ready)
                    assertTrue(model.isAccessAllowed() == !enabled)
                }
            } finally {
                owner.clear()
                Dispatchers.resetMain()
            }
        }

    @Test fun failedInitializationCanBeRetriedWithoutGrantingAccess() =
        runTest {
            Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
            val owner = ViewModelStore()
            try {
                val pending = CompletableDeferred<LockConfiguration>()
                val store = FakeLockStorage(true).apply { onRead = { pending.await() } }
                val model = AppLockSession(store) { testScheduler.currentTime }
                owner.put("lock", model)
                pending.completeExceptionally(IllegalStateException("storage unavailable"))
                runCurrent()
                assertFalse(model.isStartupPending)
                assertNotNull(model.state.value.error)
                assertFalse(model.isAccessAllowed())
                val retry = CompletableDeferred<LockConfiguration>()
                store.onRead = { retry.await() }
                model.retryInitialization()
                assertTrue(model.isStartupPending)
                assertFalse(model.isAccessAllowed())
                retry.complete(LockConfiguration(enabled = true))
                runCurrent()
                assertFalse(model.isStartupPending)
                assertTrue(model.state.value.ready)
                assertFalse(model.isAccessAllowed())
            } finally {
                owner.clear()
                Dispatchers.resetMain()
            }
        }

    @Test fun stalledInitializationFailsClosedInsteadOfKeepingSplashForever() =
        runTest {
            Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
            val owner = ViewModelStore()
            try {
                val pending = CompletableDeferred<LockConfiguration>()
                val store = FakeLockStorage(false).apply { onRead = { pending.await() } }
                val model = AppLockSession(store) { testScheduler.currentTime }
                owner.put("lock", model)
                advanceTimeBy(10_000L)
                runCurrent()
                assertFalse(model.isStartupPending)
                assertNotNull(model.state.value.error)
                assertFalse(model.isAccessAllowed())
            } finally {
                owner.clear()
                Dispatchers.resetMain()
            }
        }
}

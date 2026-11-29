package com.solthariel.pawchan.security

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withTimeoutOrNull

/** Loads the lock configuration without ever granting access on failure. */
internal class AppLockInitialization(
    private val store: AppLockStorage,
    private val state: MutableStateFlow<AppLockState>,
    private val operation: (suspend () -> Unit) -> Unit,
    private val retry: PinRetryCountdown,
) {
    fun start() {
        if (state.value.ready || state.value.busy) return
        state.value = state.value.copy(error = null)
        operation {
            val config =
                withTimeoutOrNull(STARTUP_TIMEOUT_MILLIS) { store.read() }
                    ?: error("App lock initialization timed out")
            state.value = state.value.copy(ready = true, configuration = config, locked = config.enabled)
            retry.start(store.retryRemainingMillis())
        }
    }
}

private const val STARTUP_TIMEOUT_MILLIS = 10_000L

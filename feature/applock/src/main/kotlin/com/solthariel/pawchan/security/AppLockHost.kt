package com.solthariel.pawchan.security

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.solthariel.pawchan.core.ui.modelLabel

internal val LocalAppLock = staticCompositionLocalOf<AppLockSession?> { null }

@Composable
fun AppLockScreenHost(
    activity: Activity,
    model: AppLockSession,
    content: @Composable (accessAllowed: Boolean) -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.ready, state.locked, state.configuration.biometric) {
        if (state.ready && state.locked && state.configuration.biometric) model.biometric(activity)
    }
    CompositionLocalProvider(
        LocalAppLock provides model,
    ) {
        Box(Modifier.fillMaxSize()) {
            // Do not create protected windows until startup has checked the lock configuration.
            // Once initialized, retain navigation and drafts across subsequent locks.
            if (state.ready) {
                val hidden = state.locked
                Box(if (hidden) Modifier.alpha(0f).clearAndSetSemantics { } else Modifier) { content(!hidden) }
            }
            when {
                !state.ready -> AppLockInitializingScreen(state, model.retryInitialization)
                state.locked -> LockedScreenDialog(activity, model, state)
            }
        }
    }
}

@Composable
internal fun AppLockInitializingScreen(
    state: AppLockState,
    onRetry: () -> Unit,
) {
    MaterialTheme(colorScheme = darkColorScheme()) {
        Surface(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val error = state.error
                if (error == null) {
                    CircularProgressIndicator()
                } else {
                    Text(modelLabel(error))
                    TextButton(onClick = onRetry, enabled = !state.busy) { Text(modelLabel("Повторить")) }
                }
            }
        }
    }
}

@Composable
private fun LockedScreenDialog(
    activity: Activity,
    model: AppLockSession,
    state: AppLockState,
) {
    Dialog(
        onDismissRequest = {},
        properties =
            DialogProperties(
                dismissOnBackPress = false,
                dismissOnClickOutside = false,
                securePolicy = SecureFlagPolicy.SecureOff,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
    ) {
        PinUnlockWindow()
        MaterialTheme(colorScheme = darkColorScheme()) {
            Surface(Modifier.fillMaxSize()) {
                PinUnlockContent(state, model.fingerprintAvailable, model::enterPin) { model.biometric(activity) }
            }
        }
    }
}

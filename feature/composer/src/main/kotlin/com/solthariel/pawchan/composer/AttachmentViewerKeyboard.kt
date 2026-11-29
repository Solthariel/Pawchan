package com.solthariel.pawchan.composer

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.flow.first

/** Avoid opening the viewer against the shrinking IME viewport. */
@Composable
internal fun rememberAttachmentViewerKeyboardReady(): Boolean {
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    var ready by remember { mutableStateOf(false) }
    LaunchedEffect(focus, keyboard, ime, density) {
        focus.clearFocus()
        keyboard?.hide()
        snapshotFlow { ime.getBottom(density) }.first { it == 0 }
        withFrameNanos { }
        ready = true
    }
    return ready
}

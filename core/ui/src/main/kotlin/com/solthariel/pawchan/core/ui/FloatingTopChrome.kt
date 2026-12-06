package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.dp

/** Supplied only by app screens whose content is laid out edge-to-edge under the top bar. */
val LocalFloatingTopStatusInset = staticCompositionLocalOf { 0.dp }
val LocalFloatingTopEnabled = staticCompositionLocalOf { false }
val LocalTopOverlayInset = staticCompositionLocalOf { 0.dp }
val LocalTopBarTransparency = staticCompositionLocalOf { 0 }

/** Only the background is translucent; actions and labels keep their full opacity. */
@Composable
fun FloatingTopChrome(
    toolbar: @Composable () -> Unit,
    opaque: Boolean = false,
    content: @Composable () -> Unit,
) {
    if (!LocalFloatingTopEnabled.current) {
        Column(Modifier.fillMaxSize()) {
            toolbar()
            Box(Modifier.weight(1f)) { content() }
        }
        return
    }
    val statusInset = LocalFloatingTopStatusInset.current
    val transparency = if (opaque) 0 else LocalTopBarTransparency.current
    val alpha = 1f - transparency.coerceIn(0, MAX_TRANSPARENCY) / MAX_TRANSPARENCY.toFloat()
    val background = MaterialTheme.colorScheme.background.copy(alpha = alpha)
    SubcomposeLayout(Modifier.fillMaxSize()) { constraints ->
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        // Measure the whole toolbar before composing the list, including variable-height tabs.
        val bar =
            subcompose(ChromeSlot.TOOLBAR) {
                Column(Modifier.fillMaxWidth().background(background)) {
                    Spacer(Modifier.height(statusInset))
                    toolbar()
                }
            }.single().measure(childConstraints)
        val topInset = bar.height.toDp()
        val body =
            subcompose(ChromeSlot.CONTENT) {
                CompositionLocalProvider(LocalTopOverlayInset provides topInset) {
                    Box(Modifier.fillMaxSize()) { content() }
                }
            }.single().measure(childConstraints)
        layout(constraints.maxWidth, constraints.maxHeight) {
            body.placeRelative(0, 0)
            bar.placeRelative(0, 0)
        }
    }
}

private enum class ChromeSlot { TOOLBAR, CONTENT }

private const val MAX_TRANSPARENCY = 100

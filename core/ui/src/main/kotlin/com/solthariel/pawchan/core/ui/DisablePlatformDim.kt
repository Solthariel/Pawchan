package com.solthariel.pawchan.core.ui

import android.view.WindowManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat

/** No platform scrim may multiply the host's own scrim. Dedicated opaque windows keep dim disabled on exit. */
@Composable
internal fun DisablePlatformDim(restoreDim: Boolean = true) {
    val view = LocalView.current
    val window = (view.parent as? DialogWindowProvider)?.window
    val background = modalSystemBarBackground(MaterialTheme.colorScheme.background)
    DisposableEffect(view, restoreDim) {
        val previous = window?.attributes?.dimAmount
        val contrast = window?.isNavigationBarContrastEnforced
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val lightNavigation = controller?.isAppearanceLightNavigationBars
        window?.let { WindowCompat.enableEdgeToEdge(it) }
        window?.isNavigationBarContrastEnforced = false
        val hadDim = window != null && window.attributes.flags and WindowManager.LayoutParams.FLAG_DIM_BEHIND != 0
        window?.setDimAmount(0f)
        window?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        onDispose {
            if (restoreDim) previous?.let { window.setDimAmount(it) }
            contrast?.let { window.isNavigationBarContrastEnforced = it }
            lightNavigation?.let { controller.isAppearanceLightNavigationBars = it }
            if (restoreDim && hadDim) window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
    }
    SideEffect {
        window?.let {
            val darkIcons = background.luminance() > LIGHT_NAVIGATION_THRESHOLD
            WindowCompat.getInsetsController(it, view).isAppearanceLightNavigationBars = darkIcons
        }
    }
}

/**
 * Окно открывается и закрывается сразу, без системной анимации (въезд снизу, затухание).
 * Полноэкранные окна делают это сами; остальным (например, капче) вызывается внутри содержимого окна.
 */
@Composable
fun DisableWindowAnimation() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window
    SideEffect { window?.setWindowAnimations(0) }
}

private const val LIGHT_NAVIGATION_THRESHOLD = 0.5f

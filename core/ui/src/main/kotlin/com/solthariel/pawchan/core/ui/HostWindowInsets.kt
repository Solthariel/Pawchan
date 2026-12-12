package com.solthariel.pawchan.core.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowInsets as PlatformWindowInsets

/** Нижний отступ окна-хозяина: больший из панели навигации и клавиатуры. */
internal fun Context.hostBottomInset(): Int {
    val navigation = hostInset(navigation = true)
    return windowBottomOcclusion(navigation, hostInset(navigation = false))
}

internal fun Context.hostInset(navigation: Boolean): Int {
    val type = if (navigation) PlatformWindowInsets.Type.navigationBars() else PlatformWindowInsets.Type.ime()
    return hostWindowInsets()?.getInsets(type)?.bottom ?: 0
}

private tailrec fun Context.hostWindowInsets(): PlatformWindowInsets? =
    when (this) {
        is Activity -> window.decorView.rootWindowInsets
        is ContextWrapper -> baseContext.hostWindowInsets()
        else -> null
    }

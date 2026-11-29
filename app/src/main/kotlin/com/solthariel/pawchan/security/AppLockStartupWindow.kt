package com.solthariel.pawchan.security

import android.app.Activity
import android.view.ViewTreeObserver

/** Prevent the first app frame until the lock configuration has been checked. */
internal fun keepStartupWindowUntilLockChecked(
    activity: Activity,
    session: AppLockSession,
) {
    val content = activity.window.decorView
    content.viewTreeObserver.addOnPreDrawListener(
        object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (session.isStartupPending) return false
                if (content.viewTreeObserver.isAlive) content.viewTreeObserver.removeOnPreDrawListener(this)
                return true
            }
        },
    )
}

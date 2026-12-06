package com.solthariel.pawchan.security

import android.content.res.Resources
import androidx.annotation.StringRes
import com.solthariel.pawchan.domain.security.AppLockDelay
import com.solthariel.pawchan.R.string as L

@get:StringRes
internal val AppLockDelay.labelRes: Int
    get() =
        when (this) {
            AppLockDelay.IMMEDIATE -> L.ui_lock_immediately
            AppLockDelay.SECONDS_30 -> L.ui_lock_after_30_seconds
            AppLockDelay.MINUTE_1 -> L.ui_lock_after_1_minute
            AppLockDelay.MINUTES_2 -> L.ui_lock_after_2_minutes
            AppLockDelay.MINUTES_5 -> L.ui_lock_after_5_minutes
            AppLockDelay.MINUTES_30 -> L.ui_lock_after_30_minutes
            AppLockDelay.HOUR_1 -> L.ui_lock_after_1_hour
            AppLockDelay.MINUTES_15 -> L.ui_lock_after_15_minutes
            AppLockDelay.HOURS_3 -> L.ui_lock_after_3_hours
            AppLockDelay.HOURS_6 -> L.ui_lock_after_6_hours
        }

internal fun AppLockDelay.label(resources: Resources): String = resources.getString(labelRes)

package com.solthariel.pawchan.core.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

/** Ordinary, post-click transitions only. No gesture progress or predictive-back handler. */
fun uiScreenEnter(forward: Boolean = true) =
    fadeIn(tween(SCREEN_MOTION_MS)) +
        slideInHorizontally(tween(SCREEN_MOTION_MS, easing = FastOutSlowInEasing)) { width ->
            if (forward) width / SCREEN_SHIFT_PART else -width / SCREEN_SHIFT_PART
        }

fun uiScreenExit(forward: Boolean = true) =
    fadeOut(tween(SCREEN_MOTION_MS)) +
        slideOutHorizontally(tween(SCREEN_MOTION_MS, easing = FastOutSlowInEasing)) { width ->
            if (forward) -width / SCREEN_SHIFT_PART else width / SCREEN_SHIFT_PART
        }

private const val SCREEN_MOTION_MS = 200
private const val SCREEN_SHIFT_PART = 8

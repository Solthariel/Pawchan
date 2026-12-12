package com.solthariel.pawchan.core.ui

import android.view.WindowManager
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.window.DialogWindowProvider

/** Each dialog owns its mode; nested dialogs never change their parent's window attributes. */
@Composable
fun KeepWindowBounds() {
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.parent as? DialogWindowProvider)?.window
        val previous = window?.attributes?.softInputMode
        window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING)
        onDispose { previous?.let { window.setSoftInputMode(it) } }
    }
}

/** The active editor may avoid IME; an unfocused background editor keeps its last inset. */
@Composable
fun Modifier.focusedWindowImePadding(): Modifier {
    val density = LocalDensity.current
    val focused = LocalWindowInfo.current.isWindowFocused
    val ime = WindowInsets.ime.getBottom(density)
    var lastFocusedInset by remember { mutableIntStateOf(ime) }
    SideEffect { if (focused) lastFocusedInset = ime }
    return padding(bottom = with(density) { (if (focused) ime else lastFocusedInset).toDp() })
}

/**
 * IME and navigation occupy overlapping regions. Preserve background windows' last active inset.
 *
 * Пока над окном открыт диалог ([keyboardIgnored]) и диалог уже забрал фокус, фон не держит прежний отступ с
 * клавиатурой, а считает её убранной: клавиатура в этот момент и сворачивается, и держать пустое место под ней
 * значит растянуть поле рывком в кадре закрытия диалога. До потери фокуса фон идёт за живой клавиатурой, иначе
 * панель форматирования уехала бы вниз за ещё видимую клавиатуру. Клавиатура диалога фон не двигает.
 */
@Composable
fun Modifier.focusedWindowBottomPadding(keyboardIgnored: Boolean = false): Modifier {
    val density = LocalDensity.current
    val focused = LocalWindowInfo.current.isWindowFocused
    val live = focused || keyboardIgnored
    val bottom =
        windowBottomOcclusion(
            navigation = WindowInsets.navigationBars.getBottom(density),
            ime = if (keyboardIgnored && !focused) 0 else WindowInsets.ime.getBottom(density),
        )
    val host = LocalView.current.context.hostBottomInset()
    var lastFocusedInset by remember { mutableIntStateOf(firstFrameBottomInset(bottom, host)) }
    SideEffect { if (live) lastFocusedInset = bottom }
    return padding(bottom = with(density) { (if (live) bottom else lastFocusedInset).toDp() })
}

/**
 * У только что открытого окна диалога отступы ещё не розданы и равны нулю, а через кадр, когда окно получает фокус,
 * появляются настоящие: содержимое по центру прыгало вверх на половину панели навигации. До первого фокуса берётся
 * отступ окна-хозяина, он и будет у диалога.
 */
internal fun firstFrameBottomInset(
    own: Int,
    host: Int,
): Int = maxOf(own, host)

/**
 * Отступ только панели навигации. Клавиатура окно диалога не двигает: диалог сам уходит от неё лишь тогда,
 * когда иначе был бы перекрыт ([focusedWindowKeyboardInset]), и не ездит вслед за анимацией клавиатуры.
 */
@Composable
fun Modifier.focusedWindowNavigationPadding(): Modifier {
    val density = LocalDensity.current
    val focused = LocalWindowInfo.current.isWindowFocused
    val navigation = WindowInsets.navigationBars.getBottom(density)
    val host = LocalView.current.context.hostInset(navigation = true)
    var lastFocusedInset by remember { mutableIntStateOf(firstFrameBottomInset(navigation, host)) }
    SideEffect { if (focused) lastFocusedInset = navigation }
    return padding(bottom = with(density) { (if (focused) navigation else lastFocusedInset).toDp() })
}

/**
 * Часть клавиатуры выше панели навигации, которая появилась уже после того, как окно получило фокус.
 * Клавиатура, что была на экране при открытии диалога, не в счёт: она сворачивается, и диалог не должен
 * подпрыгивать от неё. У окна без фокуса остаётся последнее значение.
 */
@Composable
fun focusedWindowKeyboardInset(): Dp {
    val density = LocalDensity.current
    val focused = LocalWindowInfo.current.isWindowFocused
    val navigation = WindowInsets.navigationBars.getBottom(density)
    val extra = keyboardAboveNavigation(navigation, WindowInsets.ime.getBottom(density))
    var inherited by remember { mutableStateOf<Int?>(null) }
    var lastFocusedInset by remember { mutableIntStateOf(0) }
    val baseline = keyboardBaseline(inherited, extra)
    SideEffect {
        if (focused) {
            inherited = baseline
            lastFocusedInset = extra - baseline
        }
    }
    return with(density) { (if (focused) extra - baseline else lastFocusedInset).toDp() }
}

/** Самая низкая клавиатура с первого кадра фокуса: пока она только опускается, лишнего отступа нет. */
internal fun keyboardBaseline(
    inherited: Int?,
    extra: Int,
): Int = if (inherited == null) extra else minOf(inherited, extra)

internal fun keyboardAboveNavigation(
    navigation: Int,
    ime: Int,
): Int = (ime - navigation).coerceAtLeast(0)

internal fun windowBottomOcclusion(
    navigation: Int,
    ime: Int,
): Int = maxOf(navigation, ime)

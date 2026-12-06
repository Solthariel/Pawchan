package com.solthariel.pawchan.media

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlinx.coroutines.CoroutineScope
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/** State of the current photo; platform scrollers and animations are owned by its composition. */
internal class ImageViewerMotion(
    scope: CoroutineScope,
    context: Context? = null,
    private val chrome: MediaChromeState = MediaChromeState(),
) {
    var transform by mutableStateOf(ImageTransform())
        private set
    var displacement by mutableStateOf(Offset.Zero)
        private set
    var closing by mutableStateOf(false)
        private set
    var viewport by mutableStateOf(ImageViewport(1f, 1f, 1f, 1f))
        private set
    var windowAlpha by mutableFloatStateOf(1f)
        private set
    var dismissing by mutableStateOf(false)
        private set
    val controlsVisible: Boolean get() = chrome.visible
    val pageGap: Float = ReferenceMediaMotion.PAGE_GAP_DP * (context?.resources?.displayMetrics?.density ?: 1f)
    val pageExtent: Float get() = viewport.width + pageGap

    // Затухание, уменьшение и фон идут за самим сдвигом: он уходит плавно и тогда, когда закрытие стало листанием.
    val imageAlpha: Float get() = ReferenceMediaMotion.imageAlpha(displacement.y, viewport.height)
    val imageScale: Float get() = transform.scale * ReferenceMediaMotion.imageScale(displacement.y, viewport.height)
    val backgroundAlpha: Float get() = ReferenceMediaMotion.backgroundAlpha(displacement.y, viewport.height)

    /** Ход пальца, которому отвечает сдвиг закрытия; null, пока файл не закрывают. */
    val closeTravel: Float? get() = if (closing) displacement.y / IMAGE_CLOSE_RESISTANCE else null

    /** Страницы, которые сейчас видны: номера относительно открытого файла. */
    val pageWindow: IntRange
        get() {
            val position = -displacement.x / pageExtent
            return floor(position).toInt()..ceil(position).toInt()
        }

    /** Страницу с открытым файлом унесли листанием целиком за экран. */
    val pagedAway: Boolean get() = abs(displacement.x) > pageExtent

    /** Переход, который доводила анимация, пойманная касанием: он добавится к решению нового жеста. */
    private var held = 0
    private val transitions = ImageViewerTransitions(scope, context, this)

    fun resize(value: ImageViewport) {
        if (value == viewport || dismissing) return
        val moving = displacement != Offset.Zero && viewport.width == value.width && viewport.height == value.height
        if (!moving) transitions.stop()
        val initial =
            (viewport.width == 1f && viewport.height == 1f) ||
                viewport.imageWidth != value.imageWidth || viewport.imageHeight != value.imageHeight
        viewport = value
        transform =
            (
                if (initial) {
                    ImageTransform(value.initialScale)
                } else {
                    transform.copy(scale = transform.scale.coerceIn(value.minimumScale, value.maximumScale))
                }
            ).bounded(value)
        if (!moving) {
            displacement = Offset.Zero
            closing = false
            windowAlpha = 1f
            dismissing = false
        }
    }

    fun stop() {
        transitions.stop()
    }

    /**
     * Касание ловит страницу или закрытие там, где они есть, и запоминает переход, который доводила анимация.
     * true: жест продолжает начатое движение, а не начинает новое.
     */
    fun hold(): Boolean {
        if (dismissing) return false
        held = transitions.hold()
        return held != 0 || displacement.x != 0f || closing
    }

    fun reset() {
        if (dismissing) return
        stop()
        held = 0
        windowAlpha = 1f
        dismissing = false
        frame(ImageTransform(viewport.initialScale), Offset.Zero, false)
    }

    fun toggleControls() {
        if (dismissing) return
        chrome.visible = !chrome.visible
    }

    fun setControlsVisible(visible: Boolean) {
        if (!dismissing) chrome.visible = visible
    }

    fun doubleTap(position: Offset) {
        if (dismissing) return
        stop()
        transitions.zoom(transform.doubleTap(position.x, position.y, viewport))
    }

    fun apply(
        session: ImageViewerGestureSession,
        navigation: MediaViewerNavigation,
    ) {
        val shift =
            when (session.mode) {
                ImageGestureMode.PAGE -> {
                    val reach = pageExtent
                    Offset(session.confine(-navigation.after * reach, navigation.before * reach), displacement.y)
                }

                ImageGestureMode.CLOSE -> {
                    transitions.stop()
                    Offset(0f, session.travelY * IMAGE_CLOSE_RESISTANCE)
                }

                else -> {
                    Offset(0f, if (closing) 0f else displacement.y)
                }
            }
        frame(session.transform, shift, session.mode == ImageGestureMode.CLOSE)
    }

    fun finish(
        result: ImageRelease,
        velocity: Offset,
        navigation: MediaViewerNavigation,
        onClose: () -> Unit,
    ) {
        if (dismissing) return
        // К решению этого жеста добавляется переход, который доводила пойманная страница; за края списка он не идёт.
        val steps = (held + result.pageStep).coerceIn(-navigation.before, navigation.after)
        held = 0
        val action = if (result == ImageRelease.CLOSE) onClose else navigation.turn(steps)
        transitions.release(result, velocity, steps, action)
    }

    fun fadeWindow(progress: Float) {
        dismissing = true
        val remaining = 1f - progress.coerceIn(0f, 1f)
        windowAlpha = remaining * remaining
    }

    fun frame(
        value: ImageTransform = transform,
        shift: Offset = displacement,
        close: Boolean = closing,
    ) {
        transform = value
        displacement = shift
        closing = close
    }
}

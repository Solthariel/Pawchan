package com.solthariel.pawchan.core.ui

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import kotlin.math.abs
import kotlin.math.roundToInt

const val DEFAULT_INTERFACE_SCALE = 100

const val MIN_INTERFACE_SCALE = 70
const val MAX_INTERFACE_SCALE = 130
const val INTERFACE_SCALE_STEP = 5

/** Шаги масштаба в процентах: от 70 до 130 через 5, так что 100% стоит ровно посередине, как у размера текста. */
val INTERFACE_SCALE_STEPS: List<Int> = (MIN_INTERFACE_SCALE..MAX_INTERFACE_SCALE step INTERFACE_SCALE_STEP).toList()

/** Текст не крупнее этого множителя: масштаб интерфейса складывается с системным размером шрифта. */
const val MAX_INTERFACE_TEXT_SCALE = 2f

/** Ближайший допустимый шаг; при равном расстоянии выбирается меньший. */
fun nearestInterfaceScale(percent: Int): Int = INTERFACE_SCALE_STEPS.minBy { abs(it - percent) }

/** Плотность и шрифт активности после применения масштаба интерфейса. */
data class DisplayScale(
    val densityDpi: Int,
    val fontScale: Float,
)

/**
 * Плотность и шрифт для активности при масштабе [percent]; null, когда менять нечего. Плотность растёт, как у
 * системного «Размера экрана»: окна, диалоги и меню получают её сами, без доработки каждого окна.
 * Шрифт ограничен [MAX_INTERFACE_TEXT_SCALE] вместе с масштабом: при 150% системный 2.0 станет 1.33.
 * Размеры в dp (`screenWidthDp`) система считает сама и в масштаб не включает: их не трогаем, иначе они
 * устареют при повороте экрана, который активность обрабатывает без пересоздания.
 */
fun scaledDisplay(
    densityDpi: Int,
    fontScale: Float,
    percent: Int,
): DisplayScale? {
    val scale = nearestInterfaceScale(percent) / PERCENT
    if (densityDpi <= 0 || scale == 1f) return null
    return DisplayScale(
        densityDpi = (densityDpi * scale).roundToInt(),
        fontScale = fontScale.coerceAtMost(MAX_INTERFACE_TEXT_SCALE / scale),
    )
}

/** Текущий масштаб и действие его смены; null в [LocalInterfaceScale] — окружение не умеет его менять. */
class InterfaceScaleChoice(
    val percent: Int,
    val onChange: (Int) -> Unit,
)

val LocalInterfaceScale = staticCompositionLocalOf<InterfaceScaleChoice?> { null }

/** Содержимое окна в размерах системы, без масштаба приложения: просмотрщик медиа сам подгоняет себя к экрану. */
@Composable
fun UnscaledInterface(content: @Composable () -> Unit) {
    val system = Resources.getSystem()
    val density = Density(system.displayMetrics.density, system.configuration.fontScale)
    CompositionLocalProvider(LocalDensity provides density, content = content)
}

private const val PERCENT = 100f

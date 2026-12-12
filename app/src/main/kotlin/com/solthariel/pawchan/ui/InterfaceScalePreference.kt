package com.solthariel.pawchan.ui

import android.app.Activity
import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import com.solthariel.pawchan.core.ui.DEFAULT_INTERFACE_SCALE
import com.solthariel.pawchan.core.ui.InterfaceScaleChoice
import com.solthariel.pawchan.core.ui.nearestInterfaceScale
import com.solthariel.pawchan.core.ui.scaledDisplay

/**
 * Масштаб интерфейса, как язык: хранится отдельно от общих настроек, потому что нужен до первого кадра и до
 * чтения хранилища. Активность получает контекст с изменённой плотностью, поэтому масштабируются разом и окно,
 * и диалоги, и меню; применяется перезапуском активности. В резервную копию он не входит: он зависит от экрана.
 */
internal object InterfaceScalePreference {
    internal const val STORE = "pawchan_interface_scale"
    internal const val KEY = "percent"

    fun selected(context: Context): Int =
        nearestInterfaceScale(
            context.getSharedPreferences(STORE, Context.MODE_PRIVATE).getInt(KEY, DEFAULT_INTERFACE_SCALE),
        )

    fun choose(
        activity: Activity,
        percent: Int,
    ) {
        val chosen = nearestInterfaceScale(percent)
        if (selected(activity) == chosen) return
        activity.getSharedPreferences(STORE, Context.MODE_PRIVATE).edit { putInt(KEY, chosen) }
        activity.recreate()
    }

    fun attach(base: Context): Context {
        val override = scaledOverride(base.resources.configuration, selected(base)) ?: return base
        return base.createConfigurationContext(override)
    }

    /**
     * Активность сама обрабатывает смену плотности, а поверх неё лежит наша: если система сменила «Размер
     * экрана», масштаб надо пересчитать от новой плотности, то есть пересоздать активность.
     */
    fun staleAfterDensityChange(
        context: Context,
        attachedDensityDpi: Int,
        newDensityDpi: Int,
    ): Boolean = selected(context) != DEFAULT_INTERFACE_SCALE && newDensityDpi != attachedDensityDpi
}

/** Только то, что меняет масштаб: остальные поля остаются неопределёнными и берутся из системной конфигурации. */
internal fun scaledOverride(
    base: Configuration,
    percent: Int,
): Configuration? =
    scaledDisplay(base.densityDpi, base.fontScale, percent)?.let { scaled ->
        Configuration().apply {
            densityDpi = scaled.densityDpi
            fontScale = scaled.fontScale
        }
    }

/** Выбор масштаба для экранов: текущее значение читается один раз, после смены активность пересоздаётся. */
@Composable
internal fun rememberInterfaceScale(): InterfaceScaleChoice {
    val context = LocalContext.current
    val activity = LocalActivity.current
    return remember(context, activity) {
        InterfaceScaleChoice(InterfaceScalePreference.selected(context)) { percent ->
            activity?.let { InterfaceScalePreference.choose(it, percent) }
        }
    }
}

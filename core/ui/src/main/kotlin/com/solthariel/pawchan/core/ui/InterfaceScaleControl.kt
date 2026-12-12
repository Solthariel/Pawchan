package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import kotlin.math.roundToInt

/**
 * Ступенчатый ползунок масштаба: выглядит так же, как ползунок размера текста (название сверху, дорожка на всю
 * ширину, без кнопок по бокам). Новый масштаб применяется, когда палец отпущен, иначе окно перестраивалось бы
 * под пальцем. С [preview] под ползунком стоит живой пример выбранного шага, как «Пример текста поста» у размера
 * текста: он меняется, пока палец ведёт ползунок.
 */
@Composable
fun InterfaceScaleControl(
    modifier: Modifier = Modifier,
    preview: Boolean = false,
) {
    val choice = LocalInterfaceScale.current ?: return
    val last = INTERFACE_SCALE_STEPS.lastIndex
    var index by remember(choice.percent) {
        mutableIntStateOf(INTERFACE_SCALE_STEPS.indexOf(nearestInterfaceScale(choice.percent)))
    }
    val label = stringResource(R.string.core_ui_interface_scale, INTERFACE_SCALE_STEPS[index])
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, modifier = Modifier.fillMaxWidth())
        CompactSlider(
            value = index.toFloat(),
            onValueChange = { index = it.roundToInt().coerceIn(0, last) },
            valueRange = 0f..last.toFloat(),
            steps = last - 1,
            onValueChangeFinished = {
                val percent = INTERFACE_SCALE_STEPS[index]
                if (percent != choice.percent) choice.onChange(percent)
            },
            label = label,
        )
        if (preview) InterfaceScalePreview(INTERFACE_SCALE_STEPS[index], nearestInterfaceScale(choice.percent))
    }
}

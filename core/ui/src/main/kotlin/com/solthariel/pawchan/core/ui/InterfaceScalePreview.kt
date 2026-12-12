package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

const val INTERFACE_SCALE_PREVIEW_TAG = "interface-scale-preview"

/** Высота примера в его собственных dp: строка треда с кружком, двумя строками текста и счётчиком. */
private val PREVIEW_ROW_HEIGHT = 72.dp

/** Во сколько раз пример крупнее (или мельче) того, что на экране сейчас: масштаб применится только на отпускании. */
internal fun interfaceScalePreviewFactor(
    percent: Int,
    current: Int,
): Float = percent.toFloat() / current.coerceAtLeast(1)

/**
 * Высота рамки не зависит от выбранного шага, только от масштаба, в котором открыт экран: самый крупный шаг
 * помещается целиком, а ползунок над рамкой не сдвигается под пальцем.
 */
internal fun interfaceScalePreviewHeight(current: Int): Dp {
    val largest = interfaceScalePreviewFactor(MAX_INTERFACE_SCALE, current)
    return PREVIEW_ROW_HEIGHT * largest
}

/**
 * Живой пример выбранного масштаба, как «Пример текста поста» у размера текста: строка того же вида, что в списках,
 * в плотности выбранного шага. Окно не перестраивается, пока палец на ползунке; пример только показывает, что будет.
 * Звуковому диктору пример не нужен: он убран из дерева семантики.
 */
@Composable
internal fun InterfaceScalePreview(
    percent: Int,
    current: Int,
    modifier: Modifier = Modifier,
) {
    val base = LocalDensity.current
    val factor = interfaceScalePreviewFactor(percent, current)
    val scaled = remember(base, factor) { Density(base.density * factor, base.fontScale) }
    Box(
        modifier
            .fillMaxWidth()
            .height(interfaceScalePreviewHeight(current))
            .clipToBounds()
            .clearAndSetSemantics { testTag = INTERFACE_SCALE_PREVIEW_TAG },
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalDensity provides scaled) { PreviewRow() }
    }
}

@Composable
private fun PreviewRow() {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = colors.surfaceContainerHigh) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).background(colors.primaryContainer, CircleShape), Alignment.Center) {
                Text("P", color = colors.onPrimaryContainer, style = MaterialTheme.typography.labelLarge)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Pawchan", maxLines = 1, style = MaterialTheme.typography.titleMedium)
                val body = MaterialTheme.typography.bodyMedium
                Text(">>1024 · 12:34", maxLines = 1, color = colors.onSurfaceVariant, style = body)
            }
            Spacer(Modifier.width(12.dp))
            Text("12", color = colors.primary, style = MaterialTheme.typography.labelLarge)
        }
    }
}

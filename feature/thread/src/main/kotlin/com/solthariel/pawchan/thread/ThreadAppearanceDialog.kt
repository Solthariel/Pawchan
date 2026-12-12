package com.solthariel.pawchan.thread

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.AppDialog
import com.solthariel.pawchan.core.ui.AppDialogStyle
import com.solthariel.pawchan.core.ui.AppearanceScale
import com.solthariel.pawchan.core.ui.AppearanceSlider
import com.solthariel.pawchan.core.ui.InterfaceScaleControl
import com.solthariel.pawchan.feature.thread.R.string as L

@Composable
internal fun ThreadAppearanceDialog(
    value: ThreadAppearance,
    onChange: (ThreadAppearance) -> Unit,
    onClose: () -> Unit,
) {
    val res = LocalResources.current

    AppDialog(onClose) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(AppDialogStyle.contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                res.getString(L.ui_appearance_0983),
                Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge,
            )
            AppearanceSlider(
                res.getString(L.ui_post_text_sp, value.textSize),
                value.textSize,
                AppearanceScale(MIN_TEXT_SIZE..MAX_TEXT_SIZE, DEFAULT_THREAD_TEXT_SIZE, "sp"),
            ) { onChange(value.copy(textSize = it)) }
            InterfaceScaleControl()
            TextButton(
                onClick = { onChange(ThreadAppearance()) },
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 8.dp),
            ) { Text(res.getString(L.ui_default)) }
        }
    }
}

private const val MIN_TEXT_SIZE = 6
private const val MAX_TEXT_SIZE = 18

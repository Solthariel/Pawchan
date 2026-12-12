package com.solthariel.pawchan.composer

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.solthariel.pawchan.core.ui.APP_TOOLBAR_BUTTON_SIZE
import com.solthariel.pawchan.feature.composer.R

/** Слева в капсуле, зеркально кнопке вложения: нажатие вставляет «@monkey » в место курсора. */
@Composable
internal fun ComposerMonkeyButton(
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(R.string.monkey_insert)
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        modifier =
            Modifier
                .size(APP_TOOLBAR_BUTTON_SIZE)
                .testTag("composer-monkey-button")
                .semantics { contentDescription = label },
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
    ) {
        Text("@", style = MaterialTheme.typography.titleMedium)
    }
}

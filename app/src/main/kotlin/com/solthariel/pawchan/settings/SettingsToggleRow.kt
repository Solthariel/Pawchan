package com.solthariel.pawchan.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.AnnotatedString
import com.solthariel.pawchan.core.ui.CompactSwitch
import com.solthariel.pawchan.core.ui.SWITCH_TRACK_FIELD

/**
 * Тумблер настройки; зависимый от другой выключенной настройки стоит серым и не нажимается. Для TalkBack и тестов
 * он остаётся тумблером со своим значением, только недоступным.
 */
@Composable
internal fun SettingsToggleRow(item: SettingsItem.Toggle) {
    val on = item.enabled
    val look =
        if (on) {
            Modifier
        } else {
            // ListItem сам склеивает свой текст в отдельный узел, поэтому серая строка называет себя сама.
            Modifier.alpha(DISABLED_ROW_ALPHA).clearAndSetSemantics {
                this[SemanticsProperties.Text] = listOfNotNull(item.title, item.summary).map { AnnotatedString(it) }
                toggleableState = ToggleableState(item.checked)
                role = Role.Switch
                disabled()
            }
        }
    Box(look) {
        SettingsRow(
            item.title,
            item.summary,
            onClick = if (on) ({ item.onChange(!item.checked) }) else null,
            toggleState = item.checked.takeIf { on },
        ) {
            CompactSwitch(
                checked = item.checked,
                modifier = Modifier.offset(x = SWITCH_TRACK_FIELD),
                onCheckedChange = item.onChange.takeIf { on },
            )
        }
    }
}

private const val DISABLED_ROW_ALPHA = 0.38f

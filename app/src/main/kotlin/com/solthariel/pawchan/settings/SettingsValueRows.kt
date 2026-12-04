package com.solthariel.pawchan.settings

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Карточка строк «название — значение»: так выглядят и «Версии компонентов», и «Статистика». */
@Composable
internal fun SettingsValueCard(rows: List<Pair<String, String>>) {
    SettingsGroupFrame {
        rows.forEachIndexed { index, (name, value) ->
            if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            UsageValueRow(name, value)
        }
    }
}

/** Название слева, значение серым справа на той же строке. Имя осталось от статистики, где строка появилась. */
@Composable
internal fun UsageValueRow(
    label: String,
    value: String,
) {
    SettingsRow(label, null, onClick = null) {
        Text(
            value,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
        )
    }
}

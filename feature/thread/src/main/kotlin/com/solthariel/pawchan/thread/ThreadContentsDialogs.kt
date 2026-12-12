package com.solthariel.pawchan.thread

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.solthariel.pawchan.core.ui.modelLabel
import kotlinx.coroutines.launch
import com.solthariel.pawchan.core.ui.AppAlertDialog as AlertDialog
import com.solthariel.pawchan.feature.thread.R.string as L

/**
 * «Скрытые посты»: правила скрытия этого треда, каждое можно убрать. Ниже строка только для чтения:
 * сколько постов спрятало автоскрытие и сколько порезало точечно, с переходом к его правилам.
 * «Ничего не скрыто» пишется, только когда нет ни правил треда, ни следов автоскрытия.
 */
@Composable
internal fun HiddenPostRulesDialog(
    preferences: ThreadPostPreferencesController,
    autohide: ThreadAutohideCount,
    onOpenAutohide: (() -> Unit)?,
    onClose: () -> Unit,
) {
    val res = LocalResources.current

    val rules by preferences.currentRules.collectAsStateWithLifecycle()
    val list = rules?.hiddenRules().orEmpty()
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(res.getString(L.ui_hidden_posts)) },
        text = {
            if (list.isEmpty() && autohide.isEmpty) {
                Text(res.getString(L.ui_nothing_is_hidden_in_this))
            } else {
                Column(Modifier.heightIn(max = RULES_MAX_HEIGHT).verticalScroll(rememberScrollState())) {
                    list.forEach { rule ->
                        HiddenRuleRow(rule) { scope.launch { preferences.remove(rule) } }
                    }
                    if (!autohide.isEmpty) AutohideLine(autohide)
                }
            }
        },
        confirmButton =
            onOpenAutohide?.let { open ->
                {
                    TextButton(
                        onClick = {
                            onClose()
                            open()
                        },
                        modifier = Modifier.testTag(OPEN_AUTOHIDE_TAG),
                    ) { Text(res.getString(L.ui_open_autohide)) }
                }
            },
    )
}

@Composable
private fun AutohideLine(count: ThreadAutohideCount) {
    val res = LocalResources.current

    Text(
        res.getString(L.ui_autohide_in_this_thread, count.hidden, count.pointCuts),
        Modifier.padding(vertical = 8.dp).testTag(AUTOHIDE_LINE_TAG),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Следы автоскрытия в треде: спрятанные правилом или sage посты и посты с точечным вырезом. */
internal data class ThreadAutohideCount(
    val hidden: Int,
    val pointCuts: Int,
) {
    val isEmpty: Boolean
        get() = hidden == 0 && pointCuts == 0
}

/** Убранные из ленты (`omittedPosts`) считаются вместе со свёрнутыми на месте, без двойного счёта. */
internal fun ThreadUiState.Content.autohideCount(): ThreadAutohideCount {
    val filters = presentation.contentFilters
    val folded = posts.count { it.metadata.contentFilterLabel != null }
    return ThreadAutohideCount(folded + filters.omittedPosts.size, filters.pointCutPosts)
}

internal const val AUTOHIDE_LINE_TAG = "hidden-rules-autohide-line"
internal const val OPEN_AUTOHIDE_TAG = "hidden-rules-open-autohide"

@Composable
private fun HiddenRuleRow(
    rule: HiddenPostRule,
    onRemove: () -> Unit,
) {
    val res = LocalResources.current

    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            modelLabel(rule.title),
            Modifier.weight(1f).padding(vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        TextButton(onClick = onRemove) { Text(res.getString(L.ui_show)) }
    }
}

private val RULES_MAX_HEIGHT = 360.dp

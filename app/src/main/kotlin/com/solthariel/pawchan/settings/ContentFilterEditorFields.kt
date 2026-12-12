package com.solthariel.pawchan.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.CompactSwitch
import com.solthariel.pawchan.core.ui.SWITCH_TRACK_FIELD
import com.solthariel.pawchan.core.ui.UiChoiceSegments
import com.solthariel.pawchan.core.ui.modelLabel
import com.solthariel.pawchan.domain.filter.ContentFilterMode
import com.solthariel.pawchan.domain.filter.FilterBoundary
import com.solthariel.pawchan.R.string as L

@Composable
internal fun FilterEditorFields(draft: ContentFilterDraft) {
    val res = LocalResources.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterLineInput(res.getString(L.ui_boards), draft.boards, {
                draft.boards = it
            }, Modifier.weight(1f), singleLine = true)
            FilterLineInput(res.getString(L.ui_threads), draft.threadIds, {
                draft.threadIds = it
            }, Modifier.weight(1f), singleLine = true)
        }
        FilterOptionGroup(
            res.getString(L.ui_where_to_hide),
            FilterPostScope.entries.map { it.name to modelLabel(it.label) },
            draft.postScope,
        ) { draft.postScope = it }
        FilterOptionGroup(
            res.getString(L.ui_how_to_search),
            FILTER_EDITOR_MODES.map { it.name to filterModeLabel(it) },
            draft.mode,
        ) { draft.selectMode(ContentFilterMode.valueOf(it)) }
        FilterRegexMode(draft)
        Text(filterModeHint(draft.mode), style = MaterialTheme.typography.bodySmall)
        FilterLineInput(res.getString(L.ui_what_to_search), draft.text, { draft.text = it })
        if (draft.mode != ContentFilterMode.JAVA_REGEX.name) FilterBoundaryChoice(draft)
        FilterLineInput(res.getString(L.ui_do_not_hide_if_there), draft.exceptions, { draft.exceptions = it })
        Text(
            res.getString(L.ui_separate_exceptions_with_commas_or),
            style = MaterialTheme.typography.bodySmall,
        )
        FilterPointHiding(draft)
    }
}

/** Внизу редактора: правило не скрывает пост, а вырезает из него найденное; «Все условия» для этого не годится. */
@Composable
private fun FilterPointHiding(draft: ContentFilterDraft) {
    val res = LocalResources.current

    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("filter-point-hiding")
            .toggleable(draft.pointHiding, role = Role.Switch) { draft.pointHiding = it },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(res.getString(L.ui_point_hiding), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        CompactSwitch(
            checked = draft.pointHiding,
            modifier = Modifier.offset(x = SWITCH_TRACK_FIELD),
            onCheckedChange = { draft.pointHiding = it },
        )
    }
    Text(res.getString(L.ui_point_hiding_hint), style = MaterialTheme.typography.bodySmall)
}

/** Отдельной строкой под тремя обычными режимами: четыре подписи в один ряд не помещаются. */
@Composable
private fun FilterRegexMode(draft: ContentFilterDraft) {
    val selected = if (draft.mode == ContentFilterMode.JAVA_REGEX.name) 0 else -1
    Box(Modifier.fillMaxWidth().testTag("filter-regex-mode")) {
        UiChoiceSegments(listOf(filterModeLabel(ContentFilterMode.JAVA_REGEX)), selected, true, wrapLabels = true) {
            draft.selectMode(ContentFilterMode.JAVA_REGEX)
        }
    }
}

/** Границы слова в выражении задаёт оно само, поэтому выбор показан только в обычных режимах. */
@Composable
private fun FilterBoundaryChoice(draft: ContentFilterDraft) {
    val res = LocalResources.current

    FilterOptionGroup(
        res.getString(L.ui_match),
        listOf(
            FilterBoundary.WORD.name to res.getString(L.ui_whole_word),
            FilterBoundary.PART.name to res.getString(L.ui_part_of_word),
        ),
        draft.boundary,
    ) { draft.boundary = it }
    Text(filterBoundaryHint(draft.boundary), style = MaterialTheme.typography.bodySmall)
}

internal val FILTER_EDITOR_MODES =
    listOf(ContentFilterMode.PHRASE, ContentFilterMode.ANY_TERM, ContentFilterMode.ALL_TERMS)

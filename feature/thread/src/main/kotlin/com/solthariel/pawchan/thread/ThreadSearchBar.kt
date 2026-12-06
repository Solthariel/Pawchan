package com.solthariel.pawchan.thread

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.APP_COMPACT_TOOLBAR_BUTTON_WIDTH
import com.solthariel.pawchan.core.ui.APP_TOOLBAR_BUTTON_SIZE
import com.solthariel.pawchan.core.ui.APP_TOOLBAR_HORIZONTAL_INSET
import com.solthariel.pawchan.core.ui.APP_TOP_BAR_HEIGHT
import com.solthariel.pawchan.core.ui.FocusWhenOpened
import com.solthariel.pawchan.core.ui.UiCompactToolbarButton
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.core.ui.UiSpacing
import com.solthariel.pawchan.feature.thread.R.string as L

@Composable
internal fun ThreadSearchBar(
    tools: ThreadToolsState,
    content: ThreadUiState.Content?,
    onResult: (Int) -> Unit,
) {
    val res = LocalResources.current

    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val closeSearch = {
        focusManager.clearFocus()
        keyboard?.hide()
        tools.closeSearch()
    }
    BackHandler(onBack = closeSearch)
    FocusWhenOpened(focusRequester)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = APP_TOP_BAR_HEIGHT)
            .padding(horizontal = APP_TOOLBAR_HORIZONTAL_INSET),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThreadToolbarButton(UiIconKind.BACK, res.getString(L.ui_close_search), onClick = closeSearch)
        ThreadSearchField(tools, content, focusRequester)
        ThreadSearchNavigation(tools, onResult)
    }
}

@Composable
private fun RowScope.ThreadSearchField(
    tools: ThreadToolsState,
    content: ThreadUiState.Content?,
    focusRequester: FocusRequester,
) {
    val res = LocalResources.current

    com.solthariel.pawchan.core.ui.UiToolbarSearchLayout(
        Modifier.weight(1f).padding(horizontal = UiSpacing.extraSmall),
        if (tools.query.isNotEmpty()) ({ tools.search(content, "") }) else null,
    ) {
        BasicTextField(
            value = tools.query,
            onValueChange = { tools.search(content, it) },
            modifier =
                Modifier.weight(1f).focusRequester(focusRequester).semantics {
                    contentDescription = res.getString(L.ui_search_in_thread)
                },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorationBox = { inner -> ThreadSearchPlaceholder(tools, inner) },
        )
    }
}

@Composable
private fun ThreadSearchPlaceholder(
    tools: ThreadToolsState,
    inner: @Composable () -> Unit,
) {
    val res = LocalResources.current

    if (tools.query.isEmpty()) {
        Text(
            res.getString(tools.flag?.title ?: L.ui_search_in_thread),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
    inner()
}

@Composable
private fun RowScope.ThreadSearchNavigation(
    tools: ThreadToolsState,
    onResult: (Int) -> Unit,
) {
    val res = LocalResources.current

    Text(
        text = if (tools.results.isEmpty()) "0" else "${tools.resultIndex + 1}/${tools.results.size}",
        modifier =
            Modifier
                .padding(start = SEARCH_COUNTER_GAP)
                .widthIn(min = SEARCH_COUNTER_MIN_WIDTH)
                .testTag(SEARCH_COUNTER_TAG),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
        textAlign = TextAlign.Center,
        maxLines = 1,
    )
    UiCompactToolbarButton(
        kind = UiIconKind.BACK,
        description = res.getString(L.ui_previous_match),
        enabled = tools.results.isNotEmpty(),
        onClick = { onResult(-1) },
    )
    UiCompactToolbarButton(
        kind = UiIconKind.BACK,
        description = res.getString(L.ui_next_match),
        rotationDegrees = FORWARD_ARROW_DEGREES,
        enabled = tools.results.isNotEmpty(),
        onClick = { onResult(1) },
    )
    Spacer(Modifier.width(SEARCH_END_ALIGNMENT))
}

/** The counter sits 12 dp from the field (extraSmall of the field plus this gap) and about 12 dp from the arrow. */
private val SEARCH_COUNTER_GAP = UiSpacing.small
private val SEARCH_COUNTER_MIN_WIDTH = 36.dp

/** Puts the last arrow over the same column as the centre of every standard 48 dp toolbar button. */
private val SEARCH_END_ALIGNMENT = (APP_TOOLBAR_BUTTON_SIZE - APP_COMPACT_TOOLBAR_BUTTON_WIDTH) / 2
private const val FORWARD_ARROW_DEGREES = 180f
internal const val SEARCH_COUNTER_TAG = "thread-search-counter"

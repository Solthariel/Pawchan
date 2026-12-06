package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/** The same inline search geometry is shared by the catalog and filter list. */
@Composable
fun UiToolbarSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier,
    placeholder: String? = null,
    clearDescription: String? = null,
) {
    val resources = LocalResources.current
    val hint = placeholder ?: resources.getString(R.string.core_ui_search)
    val clear = clearDescription ?: resources.getString(R.string.core_ui_clear_search)
    UiToolbarSearchLayout(modifier, if (query.isNotEmpty()) ({ onQueryChange("") }) else null, clear) {
        ToolbarSearchInput(query, onQueryChange, focusRequester, hint, Modifier.weight(1f))
    }
}

@Composable
private fun ToolbarSearchInput(
    query: String,
    onChange: (String) -> Unit,
    focus: FocusRequester,
    placeholder: String,
    modifier: Modifier,
) {
    BasicTextField(
        value = query,
        onValueChange = onChange,
        modifier = modifier.focusRequester(focus).semantics { contentDescription = placeholder },
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        decorationBox = { inner ->
            if (query.isEmpty()) {
                Text(
                    placeholder,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            inner()
        },
    )
}

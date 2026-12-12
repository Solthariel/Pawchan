package com.solthariel.pawchan.catalog

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle

private val LABEL_SEPARATORS = charArrayOf(':', '：')

/** Splits "Label: value" at the first colon (the Japanese strings use the full-width one); null when there is none. */
internal fun splitInformationLine(text: String): Pair<String, String>? {
    val colon = text.indexOfAny(LABEL_SEPARATORS)
    if (colon <= 0 || colon == text.lastIndex) return null
    return text.substring(0, colon + 1) to text.substring(colon + 1).trim()
}

/** A parameter line of the board information: the label is muted, the value keeps the normal text colour. */
@Composable
internal fun BoardInformationLine(text: String) {
    val parts = splitInformationLine(text)
    if (parts == null) {
        Text(text)
    } else {
        val muted = MaterialTheme.colorScheme.onSurfaceVariant
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = muted)) { append(parts.first) }
                append(' ')
                append(parts.second)
            },
        )
    }
}

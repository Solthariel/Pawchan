package com.solthariel.pawchan.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.R
import com.solthariel.pawchan.core.ui.rememberCompactNotifier
import com.solthariel.pawchan.domain.boards.BoardInformation
import com.solthariel.pawchan.domain.model.isRateLimited
import com.solthariel.pawchan.core.ui.AppAlertDialog as AlertDialog

@Composable
internal fun CatalogMenuDialogs(menu: CatalogMenuBindings) {
    val notify = rememberCompactNotifier()
    val resources = LocalResources.current
    val saveFailed = menu.state.preferences.saveFailed
    LaunchedEffect(saveFailed) {
        if (saveFailed) {
            notify(resources.getString(R.string.board_save_failed))
            menu.onDismiss()
        }
    }
    val info = menu.state.information
    if (info != BoardInformationState.Closed) {
        AlertDialog(
            onDismissRequest = menu.onDismiss,
            title = { Text(stringResource(R.string.board_information)) },
            text = { InformationDialogBody(info) },
            confirmButton = { TextButton(onClick = menu.onDismiss) { Text(stringResource(R.string.ui_close)) } },
        )
    }
}

@Composable
private fun InformationDialogBody(state: BoardInformationState) {
    when (state) {
        BoardInformationState.Loading -> {
            Text(stringResource(R.string.board_information_loading))
        }

        is BoardInformationState.Content -> {
            BoardInformationBody(state.information)
        }

        is BoardInformationState.Error -> {
            Text(
                stringResource(
                    if (state.failure.isRateLimited) {
                        R.string.board_rate_limited
                    } else {
                        R.string.board_information_failed
                    },
                ),
            )
        }

        BoardInformationState.Closed -> {}
    }
}

@Composable
private fun BoardInformationBody(info: BoardInformation) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val parameters =
        listOfNotNull(
            info.defaultName?.let { stringResource(R.string.board_default_name, it) },
            info.bumpLimit?.let { stringResource(R.string.board_bump_limit, it) },
            info.maxCommentLength?.let { limit -> pluralStringResource(R.plurals.board_comment_limit, limit, limit) },
        )
    val subjects = info.configuration.subjectsEnabled
    val names = info.configuration.namesEnabled
    val flags =
        listOfNotNull(
            subjects?.let { enabledText(it, R.string.board_subjects_enabled, R.string.board_subjects_disabled) },
            names?.let { enabledText(it, R.string.board_names_enabled, R.string.board_names_disabled) },
        )
    // AppAlertDialog already scrolls its text slot.
    Column(verticalArrangement = Arrangement.spacedBy(INFORMATION_GROUP_GAP)) {
        Column(verticalArrangement = Arrangement.spacedBy(INFORMATION_LINE_GAP)) {
            Text(
                "/${info.address.board.value}/ — ${info.title}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            Text(info.description.ifBlank { stringResource(R.string.board_description_missing) }, color = muted)
        }
        if (parameters.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(INFORMATION_LINE_GAP)) {
                parameters.forEach { BoardInformationLine(it) }
            }
        }
        if (flags.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(INFORMATION_LINE_GAP)) {
                Text(
                    stringResource(R.string.board_configuration),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                flags.forEach { Text(it) }
            }
        }
    }
}

/** The strings carry a "• " marker from the old plain-text layout; the section header makes it redundant. */
@Composable
private fun enabledText(
    enabled: Boolean,
    on: Int,
    off: Int,
): String = stringResource(if (enabled) on else off).removePrefix("• ")

private val INFORMATION_GROUP_GAP = 16.dp
private val INFORMATION_LINE_GAP = 4.dp

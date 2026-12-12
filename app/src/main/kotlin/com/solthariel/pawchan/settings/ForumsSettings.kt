package com.solthariel.pawchan.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import com.solthariel.pawchan.boards.ForumLayout
import com.solthariel.pawchan.boards.completeFor
import com.solthariel.pawchan.boards.visibleCount
import com.solthariel.pawchan.boards.visibleForums
import com.solthariel.pawchan.boards.withForumShown
import com.solthariel.pawchan.boards.withMovedForum
import com.solthariel.pawchan.core.ui.AppAlertDialogWithNeutral
import com.solthariel.pawchan.core.ui.DialogNeutralButton
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.infrastructure.sites.ForumBoardSource
import com.solthariel.pawchan.workspace.LocalWorkspace
import com.solthariel.pawchan.R.string as L

/** «Настроить форумы» в настройках: те же форумы и порядок, что и в меню экрана досок. */
@Composable
internal fun ForumsSettingRow(
    layout: ForumLayout,
    onChange: (ForumLayout) -> Unit,
) {
    val res = LocalResources.current
    val forums = LocalWorkspace.current?.sources.orEmpty()
    var open by rememberSaveable { mutableStateOf(false) }
    SettingsRow(
        res.getString(L.ui_configure_forums),
        forums.visibleForums(layout).joinToString(" · ") { it.title },
        onClick = { open = true },
    )
    if (open) ForumsDialog(forums, layout, onChange) { open = false }
}

/** ↑↓ меняют порядок форумов, глаз прячет форум; последний видимый спрятать нельзя. */
@Composable
internal fun ForumsDialog(
    forums: List<ForumBoardSource>,
    layout: ForumLayout,
    onConfirm: (ForumLayout) -> Unit,
    onDismiss: () -> Unit,
) {
    val res = LocalResources.current
    var draft by remember(layout) { mutableStateOf(layout.completeFor(forums)) }
    AppAlertDialogWithNeutral(
        onDismissRequest = onDismiss,
        title = { Text(res.getString(L.ui_configure_forums)) },
        text = { ForumsOrder(forums, draft) { draft = it } },
        neutralButton = {
            DialogNeutralButton({ draft = ForumLayout().completeFor(forums) }) { Text(res.getString(L.ui_reset)) }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(draft)
                onDismiss()
            }) { Text(res.getString(L.ui_done)) }
        },
    )
}

@Composable
private fun ForumsOrder(
    forums: List<ForumBoardSource>,
    layout: ForumLayout,
    onChange: (ForumLayout) -> Unit,
) {
    val titles = forums.associate { it.site.value to it.title }
    Column(Modifier.testTag("forums-order")) {
        layout.order.forEachIndexed { index, id ->
            val title = titles[id].orEmpty()
            val shown = id !in layout.hidden
            ReorderRow(
                title,
                index,
                layout.order.size,
                { delta -> onChange(layout.withMovedForum(index, delta)) },
                trailing = {
                    TabVisibility(title, shown, enabled = !shown || layout.visibleCount() > 1) { show ->
                        onChange(layout.withForumShown(id, show))
                    }
                },
            )
        }
    }
}

/** Сохраняет только порядок и видимость форумов; остальная навигация не трогается. */
internal fun AppSettings.withForums(layout: ForumLayout): AppSettings =
    withNavigation { navigation ->
        navigation.copy(layout = navigation.layout.copy(forums = layout.order, hiddenForums = layout.hidden))
    }

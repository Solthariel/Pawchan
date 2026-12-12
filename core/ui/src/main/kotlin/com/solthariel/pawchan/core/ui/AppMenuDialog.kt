package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Centered action lists share width, shape, scrolling and row typography. */
@Composable
fun AppMenuDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    AppDialog(onDismissRequest, modifier) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(8.dp), content = content)
    }
}

/** Заголовок меню по центру, как у всех всплывающих окон; поля слева и справа одинаковые. */
@Composable
fun AppMenuTitle(
    text: String,
    modifier: Modifier = Modifier,
    maxLines: Int = 2,
) {
    Text(
        text,
        modifier
            .fillMaxWidth()
            .padding(horizontal = APP_MENU_TITLE_START, vertical = 8.dp)
            .testTag(APP_MENU_TITLE_TAG),
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
    )
}

const val APP_MENU_TITLE_TAG = "app-menu-title"

/** Поле заголовка меню: вместе с 8 dp окна меню даёт те же 24 dp, что у содержимого остальных окон. */
internal val APP_MENU_TITLE_START = 16.dp

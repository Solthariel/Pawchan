package com.solthariel.pawchan.thread

import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.UiSpacing
import com.solthariel.pawchan.core.ui.postContainerShape
import com.solthariel.pawchan.feature.thread.R.string as L

/**
 * Скрытый пост выглядит одинаково при ручном и автоматическом скрытии и так же, как скрытый тред в каталоге:
 * плоская строка без заливки, текст на линии левого края остального содержимого. Нажатие показывает пост,
 * долгое открывает меню.
 */
@Composable
internal fun HiddenPostCard(
    post: ThreadPostUi,
    onShow: () -> Unit,
    onMenu: () -> Unit,
) {
    val res = LocalResources.current

    val shape = postContainerShape()
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .combinedClickable(onClick = onShow, onLongClick = onMenu),
        color = MaterialTheme.colorScheme.surface,
        shape = shape,
    ) {
        Box(
            Modifier.heightIn(min = HIDDEN_ROW_MIN_HEIGHT).padding(horizontal = UiSpacing.small),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                res.getString(L.ui_post_hidden, post.id),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val HIDDEN_ROW_MIN_HEIGHT = 48.dp

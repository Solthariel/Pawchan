package com.solthariel.pawchan.thread

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.solthariel.pawchan.core.ui.FAST_SCROLL_CONTENT_INSET
import com.solthariel.pawchan.core.ui.LocalTopOverlayInset
import com.solthariel.pawchan.core.ui.PostListSkeleton

/**
 * Первая загрузка треда из сети: каркас постов вместо пустого фона со спиннером.
 * Поля те же, что у настоящего списка (ThreadContent и ThreadShotRow): боковые FAST_SCROLL_CONTENT_INSET
 * и верхний отступ под панелью, иначе линии и блоки заглушки шире настоящих и при замене дёргаются.
 */
@Composable
internal fun ThreadLoadingSkeleton() {
    PostListSkeleton(
        Modifier
            .fillMaxSize()
            .padding(top = LocalTopOverlayInset.current)
            .padding(horizontal = FAST_SCROLL_CONTENT_INSET),
    )
}

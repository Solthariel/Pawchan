package com.solthariel.pawchan.thread

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.solthariel.pawchan.core.ui.PostListSkeleton

/** Первая загрузка треда из сети: каркас постов вместо пустого фона со спиннером. */
@Composable
internal fun ThreadLoadingSkeleton() {
    PostListSkeleton(Modifier.fillMaxSize())
}

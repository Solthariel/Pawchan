package com.solthariel.pawchan.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import coil3.ImageLoader

/** Stands in for the loader the app passes explicitly; composer images never use Coil's process-wide default. */
@Composable
fun rememberTestImageLoader(): ImageLoader {
    val context = LocalContext.current
    return remember(context) { ImageLoader.Builder(context).build() }
}

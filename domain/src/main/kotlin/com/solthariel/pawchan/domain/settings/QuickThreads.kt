package com.solthariel.pawchan.domain.settings

/**
 * Полоска быстрых вкладок над нижней панелью треда: миниатюры тредов, по одному нажатию переход.
 * Выключена по умолчанию. [favoritesFirst]: сначала избранное, свободные места добиваются страницами;
 * [favoritesOnly]: только избранное, страницы не показываются; иначе на полоске только открытые страницы.
 */
data class QuickThreads(
    val enabled: Boolean = false,
    val favoritesFirst: Boolean = false,
    val favoritesOnly: Boolean = false,
)

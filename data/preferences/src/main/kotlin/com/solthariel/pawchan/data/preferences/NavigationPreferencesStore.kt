package com.solthariel.pawchan.data.preferences

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.solthariel.pawchan.domain.settings.BottomBarButton
import com.solthariel.pawchan.domain.settings.DEFAULT_AUTO_OPEN_KEYBOARD
import com.solthariel.pawchan.domain.settings.KeyboardPreferences
import com.solthariel.pawchan.domain.settings.NavigationLayout
import com.solthariel.pawchan.domain.settings.NavigationPreferences
import com.solthariel.pawchan.domain.settings.QuickThreads
import com.solthariel.pawchan.domain.settings.ThreadsHubItem
import com.solthariel.pawchan.domain.settings.bottomBarOrderValue
import com.solthariel.pawchan.domain.settings.parseBottomBarOrder
import com.solthariel.pawchan.domain.settings.parseThreadsHubItems
import com.solthariel.pawchan.domain.settings.threadsHubValue

internal fun Preferences.readNavigation(): NavigationPreferences =
    NavigationPreferences(
        this[BOTTOM_BAR_TRANSPARENCY] ?: NavigationPreferences.DEFAULT_BOTTOM_BAR_TRANSPARENCY,
        this[TOP_BAR_TRANSPARENCY] ?: NavigationPreferences.DEFAULT_TOP_BAR_TRANSPARENCY,
        layout =
            NavigationLayout(
                this[BOTTOM_BAR_ORDER]?.let(::parseBottomBarOrder) ?: BottomBarButton.entries,
                this[THREADS_ORDER]?.let(::parseThreadsHubItems) ?: ThreadsHubItem.entries,
                this[THREADS_IN_MENU]?.let(::parseThreadsHubItems)?.toSet().orEmpty(),
                this[FORUM_ORDER]?.let(::parseForumIds).orEmpty(),
                this[HIDDEN_FORUMS]?.let(::parseForumIds)?.toSet().orEmpty(),
                QuickThreads(
                    this[QUICK_THREADS] ?: false,
                    this[QUICK_THREADS_FAVORITES] ?: false,
                    this[QUICK_THREADS_FAVORITES_ONLY] ?: false,
                ),
            ),
        keyboard = readKeyboardPreferences(),
        forumSwipe = this[FORUM_SWIPE] ?: NavigationPreferences.DEFAULT_FORUM_SWIPE,
        threadPreviews = this[THREAD_PREVIEWS] ?: NavigationPreferences.DEFAULT_THREAD_PREVIEWS,
        threadsPanel = this[THREADS_PANEL] ?: false,
    ).normalized()

private fun parseForumIds(value: String): List<String> = value.split(',').map(String::trim).filter(String::isNotEmpty)

private fun Preferences.readKeyboardPreferences(): KeyboardPreferences {
    val legacy = this[AUTO_OPEN_KEYBOARD] ?: DEFAULT_AUTO_OPEN_KEYBOARD
    return KeyboardPreferences(
        search = this[KEYBOARD_SEARCH] ?: legacy,
        board = this[KEYBOARD_BOARD] ?: legacy,
        composer = this[KEYBOARD_COMPOSER] ?: legacy,
    )
}

internal fun MutablePreferences.writeNavigation(value: NavigationPreferences) {
    val normalized = value.normalized()
    this[BOTTOM_BAR_TRANSPARENCY] = normalized.bottomBarTransparencyPercent
    this[TOP_BAR_TRANSPARENCY] = normalized.topBarTransparencyPercent
    this[BOTTOM_BAR_ORDER] = normalized.bottomBarOrder.bottomBarOrderValue()
    this[THREADS_ORDER] = normalized.layout.threads.threadsHubValue()
    this[THREADS_IN_MENU] = normalized.layout.threadsInMenu.threadsHubValue()
    this[KEYBOARD_SEARCH] = normalized.keyboard.search
    this[KEYBOARD_BOARD] = normalized.keyboard.board
    this[KEYBOARD_COMPOSER] = normalized.keyboard.composer
    this[AUTO_OPEN_KEYBOARD] = normalized.keyboard.search && normalized.keyboard.board && normalized.keyboard.composer
    this[FORUM_SWIPE] = normalized.forumSwipe
    this[THREAD_PREVIEWS] = normalized.threadPreviews
    this[THREADS_PANEL] = normalized.threadsPanel
    val layout = normalized.layout
    this[FORUM_ORDER] = layout.forums.joinToString(",")
    this[HIDDEN_FORUMS] = layout.hiddenForums.sorted().joinToString(",")
    this[QUICK_THREADS] = layout.quickThreads.enabled
    this[QUICK_THREADS_FAVORITES] = layout.quickThreads.favoritesFirst
    this[QUICK_THREADS_FAVORITES_ONLY] = layout.quickThreads.favoritesOnly
}

private val TOP_BAR_TRANSPARENCY = intPreferencesKey("navigation_top_bar_transparency_percent")
private val BOTTOM_BAR_TRANSPARENCY = intPreferencesKey("navigation_bottom_bar_transparency_percent")
private val BOTTOM_BAR_ORDER = stringPreferencesKey("navigation_bottom_bar_order")
private val AUTO_OPEN_KEYBOARD = booleanPreferencesKey("navigation_auto_open_keyboard")
private val THREADS_ORDER = stringPreferencesKey("navigation_threads_order")
private val THREADS_IN_MENU = stringPreferencesKey("navigation_threads_in_menu")

private val KEYBOARD_SEARCH = booleanPreferencesKey("navigation_keyboard_search")
private val KEYBOARD_BOARD = booleanPreferencesKey("navigation_keyboard_board")
private val KEYBOARD_COMPOSER = booleanPreferencesKey("navigation_keyboard_composer")
private val FORUM_SWIPE = booleanPreferencesKey("navigation_forum_swipe")

private val THREAD_PREVIEWS = booleanPreferencesKey("navigation_thread_previews")
private val THREADS_PANEL = booleanPreferencesKey("navigation_threads_panel")
private val FORUM_ORDER = stringPreferencesKey("navigation_forum_order")
private val HIDDEN_FORUMS = stringPreferencesKey("navigation_hidden_forums")
private val QUICK_THREADS = booleanPreferencesKey("navigation_quick_threads")
private val QUICK_THREADS_FAVORITES = booleanPreferencesKey("navigation_quick_threads_favorites")
private val QUICK_THREADS_FAVORITES_ONLY = booleanPreferencesKey("navigation_quick_threads_favorites_only")

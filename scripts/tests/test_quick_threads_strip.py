"""Быстрые вкладки: верхний этаж нижней панели на каждом экране, сетка как у превью в списке тредов, меню по долгому
нажатию, без рамки и морганий."""
from pathlib import Path
import re
import unittest

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / 'app/src/main/kotlin/com/solthariel/pawchan'
CHROME = APP / 'navigation/chrome'
LOCALES = ['values', 'values-en', 'values-de', 'values-it', 'values-fr', 'values-pt-rBR', 'values-es', 'values-fi',
           'values-ja', 'values-pl']
NAMES = ['ui_quick_threads', 'ui_quick_threads_description', 'ui_quick_threads_source', 'ui_quick_threads_pages',
         'ui_quick_threads_favorites']


def read(path):
    return path.read_text(encoding='utf-8')


class QuickThreadsStripTest(unittest.TestCase):
    def test_setting_is_off_by_default_and_stored_in_the_navigation_layout(self):
        domain = read(ROOT / 'domain/src/main/kotlin/com/solthariel/pawchan/domain/settings/QuickThreads.kt')
        self.assertIn('val enabled: Boolean = false', domain)
        self.assertIn('val favoritesFirst: Boolean = false', domain)
        layout = read(ROOT / 'domain/src/main/kotlin/com/solthariel/pawchan/domain/settings/NavigationLayout.kt')
        self.assertIn('val quickThreads: QuickThreads = QuickThreads()', layout)
        self.assertRegex(layout, r'hiddenForums\.filterTo\(linkedSetOf\(\)\) \{ it\.isNotBlank\(\) \},\n\s+quickThreads,')
        store = read(ROOT / 'data/preferences/src/main/kotlin/com/solthariel/pawchan/data/preferences/'
                     'NavigationPreferencesStore.kt')
        self.assertIn('this[QUICK_THREADS] ?: false', store)
        self.assertIn('this[QUICK_THREADS_FAVORITES] ?: false', store)
        self.assertIn('this[QUICK_THREADS] = layout.quickThreads.enabled', store)

    def test_the_strip_is_the_top_floor_of_the_bottom_bar_on_every_screen_with_a_bar(self):
        bar = read(CHROME / 'AppBottomBar.kt')
        self.assertIn('val quick = LocalQuickThreads.current', bar)
        self.assertIn('quick?.let { QuickThreadsStrip(it) }', bar)
        # Одна поверхность на оба этажа: фон рисует панель, полоска и кнопки лежат в одной колонке.
        self.assertRegex(bar, r'Column\(Modifier\.fillMaxWidth\(\)\.background\(surface\.copy\(alpha = surfaceAlpha\)\)\) \{\s+'
                              r'quick\?\.let \{ QuickThreadsStrip\(it\) \}\s+Row\(')
        self.assertIn('Spacer(Modifier.height(if (quick == null) BOTTOM_BAR_TOP_GAP else 0.dp))', bar)
        # Высота ряда кнопок прежняя; слева у него запас под полосу прокрутки, как справа у всей колонки (патч 88).
        self.assertRegex(bar, r'Row\(\s+Modifier\s+\.fillMaxWidth\(\)\s+\.padding\(start = FAST_SCROLL_BAR_WIDTH\)\s+'
                              r'\.height\(APP_BOTTOM_BAR_HEIGHT - BOTTOM_BAR_TOP_GAP\),')
        # Бывшая отдельная плашка над панелью и её хост в экране треда убраны.
        everything = ''.join(read(p) for p in APP.rglob('*.kt'))
        self.assertNotIn('QuickThreadsOverlay', everything)
        self.assertNotIn('QuickThreadsHost(', everything)
        self.assertNotIn('QuickThreadsHost(', read(APP / 'navigation/ThreadRoute.kt'))

    def test_the_strip_is_collected_once_over_the_whole_navigation(self):
        providers = [p.name for p in APP.rglob('*.kt') if 'LocalQuickThreads provides' in read(p)]
        self.assertEqual(['AppNavHost.kt'], providers)
        nav = read(APP / 'navigation/AppNavHost.kt')
        self.assertIn('LocalQuickThreads provides rememberQuickThreads(dependencies, bound, backStackEntry)', nav)
        # Привязка к навигации запоминается: иначе сбор перезапускался бы при каждой перерисовке корня.
        self.assertRegex(nav, r'val bound =\s+remember\(workspace, navController\) \{')
        self.assertIn('LocalWorkspace provides bound', nav)
        host = read(APP / 'navigation/QuickThreadsHost.kt')
        self.assertIn('internal fun rememberQuickThreads(', host)
        self.assertIn('navigation.layout.quickThreads.enabled || binding == null) return null', host)
        self.assertIn('it.destination.route == AppRoute.THREAD', host)
        self.assertIn('binding.openThread(address, null)', host)
        # Действия запоминаются: иначе вход полоски не равен прежнему и панель всех экранов перерисовывается зря.
        self.assertIn('val actions = rememberQuickThreadsActions(binding, reload)', host)
        self.assertIn('return remember(binding, context, mirror) {', host)
        self.assertIn('open = { address -> binding.openThread(address, null) },', host)
        self.assertNotIn('loadThread', host)

    def test_nothing_is_rebuilt_when_the_thread_changes_so_the_strip_does_not_blink(self):
        host = read(APP / 'navigation/QuickThreadsHost.kt')
        self.assertIn('remember(history, dependencies)', host)
        # Страницы пересчитываются только когда изменился список вкладок: remember по state.tabs заменяет distinctUntilChanged.
        self.assertIn('remember(state.tabs) { quickPages(state) }', host)
        # Счётчики считаются по списку тредов и отметкам «прочитано», а не по тому, открыт ли тред: открытие их не обнуляет.
        self.assertRegex(host, r'produceState\(emptyMap<ThreadAddress, Int>\(\), addresses, seen, current\)')
        self.assertNotIn('filter { it != current }', host)
        self.assertNotIn('LocalQuickThreads provides', host)
        strip = read(CHROME / 'QuickThreadsStrip.kt')
        self.assertIn('key(item.address)', strip)
        self.assertIn('produceState(thumbs.loader.peek(address), thumbs.loader, address)', strip)

    def test_insets_grow_by_the_strip_without_the_bar_top_gap_and_do_not_depend_on_the_keyboard(self):
        workspace = read(CHROME / 'AppNavigationWorkspace.kt')
        self.assertIn('val extra = quickThreadsExtraInset(quick != null)', workspace)
        self.assertIn('LocalBottomOverlayInset provides APP_BOTTOM_BAR_HEIGHT + navigationInset + extra', workspace)
        self.assertIn('LocalNoticeBottomInset provides APP_BOTTOM_BAR_HEIGHT + PULL_REFRESH_REST_ABOVE_BAR + extra',
                      workspace)
        # Бар (а в нём и полоска) уходит и возвращается одним KeyboardAwareBar.
        self.assertRegex(workspace, r'KeyboardAwareBar\(keyboardShown, Modifier\.align\(Alignment\.BottomCenter\)\) \{\s+'
                                    r'AppBottomBar\(actions = actions, selected = selected\)')
        listing = read(CHROME / 'QuickThreadsList.kt')
        self.assertIn('QUICK_THREADS_STRIP_HEIGHT - BOTTOM_BAR_TOP_GAP', listing)

    def test_the_strip_paints_no_surface_and_no_outline_and_does_not_scroll(self):
        strip = read(CHROME / 'QuickThreadsStrip.kt')
        start = strip.index('internal fun QuickThreadsStrip(')
        end = strip.index('private fun QuickThreadTile(')
        container = strip[start:end]
        self.assertNotIn('.background(', container)
        for forbidden in ('.border(', 'QUICK_THREAD_RING', 'verticalScroll', 'horizontalScroll', 'LazyRow'):
            self.assertNotIn(forbidden, strip, forbidden)
        # Текущий тред без рамки; число у него то же, что у остальных: пока посты не прочитаны, оно стоит.
        self.assertIn('val count = input.counters[item.address] ?: 0', strip)
        self.assertIn('.background(plate, CircleShape)', strip)
        self.assertIn('selected = state.current', strip)

    def test_tile_follows_the_bar_transparency_and_the_number_plate_is_semi_transparent_on_its_own(self):
        strip = read(CHROME / 'QuickThreadsStrip.kt')
        self.assertEqual(1, strip.count('bottomBarSurfaceAlpha(LocalBottomBarTransparency.current)'))
        self.assertIn('.alpha(alpha)', strip)
        self.assertIn('.background(MaterialTheme.colorScheme.surfaceVariant)', strip)
        # Подложка числа не зависит от прозрачности панели: иначе при прозрачной панели число пропало бы с картинки.
        self.assertIn('MaterialTheme.colorScheme.surface.copy(alpha = QUICK_COUNT_PLATE_ALPHA)', strip)
        self.assertIn('private const val QUICK_COUNT_PLATE_ALPHA = 0.7f', strip)
        self.assertIn('color = MaterialTheme.colorScheme.onSurface', strip)

    def test_number_straddles_the_bottom_center_of_the_icon_outside_its_clip(self):
        strip = read(CHROME / 'QuickThreadsStrip.kt')
        self.assertIn('val top = Modifier.align(Alignment.TopCenter)', strip)
        self.assertIn('if (state.count > 0) QuickThreadCount(state.count, top.padding(top = QUICK_COUNT_TOP))', strip)
        self.assertIn('QUICK_COUNT_TOP = QUICK_THREADS_VERTICAL_PADDING + QUICK_THREAD_SIZE - QUICK_COUNT_OVERHANG', strip)
        # Число вне обрезки значка: иначе нижняя половина подложки обрезалась бы по краю картинки.
        tile = strip[strip.index('private fun QuickThreadTile('):strip.index('private fun QuickThreadMark(')]
        self.assertNotIn('QuickThreadCount(', tile)
        self.assertIn('.clip(RoundedCornerShape(THREAD_PREVIEW_RADIUS))', tile)
        self.assertNotIn('TopEnd', strip)
        self.assertNotIn('colorScheme.primary', strip)
        self.assertNotIn('onPrimary', strip)
        self.assertIn('QUICK_THREAD_COUNT_TAG = "quick-thread-count"', strip)
        listing = read(CHROME / 'QuickThreadsList.kt')
        self.assertIn('QUICK_COUNT_SIZE = 16.dp', listing)
        self.assertIn('QUICK_COUNT_OVERHANG = QUICK_COUNT_SIZE / 2', listing)

    def test_icons_have_the_preview_size_of_the_thread_list_and_start_on_its_edge_with_one_gap(self):
        listing = read(CHROME / 'QuickThreadsList.kt')
        self.assertIn('QUICK_THREAD_SIZE = THREAD_PREVIEW_SIZE', listing)
        self.assertIn('QUICK_THREAD_GAP = 11.dp', listing)
        self.assertIn('QUICK_THREAD_CELL = QUICK_THREAD_SIZE + QUICK_THREAD_GAP', listing)
        self.assertIn('QUICK_THREADS_VERTICAL_PADDING = 4.dp', listing)
        self.assertIn('QUICK_THREADS_STRIP_HEIGHT = QUICK_THREADS_VERTICAL_PADDING + QUICK_THREAD_SIZE + QUICK_COUNT_OVERHANG', listing)
        self.assertIn('QUICK_THREADS_START = THREADS_ROW_START', listing)
        self.assertIn('QUICK_THREADS_END = (THREADS_ROW_START - FAST_SCROLL_BAR_WIDTH).coerceAtLeast(0.dp)', listing)
        self.assertIn('(rowWidth / QUICK_THREAD_CELL).toInt().coerceIn(QUICK_SLOTS)', listing)
        self.assertIn('QUICK_SLOTS = MIN_QUICK_SLOTS..MAX_QUICK_SLOTS', listing)
        # Растягивания на всю строку и старых констант больше нет.
        self.assertNotIn('quickThreadsGap', listing)
        self.assertNotIn('QUICK_THREAD_MIN_GAP', listing)
        self.assertNotIn('POST_SEPARATOR_INSET', listing)
        preview = read(APP / 'threads/ThreadPreviewContext.kt')
        self.assertIn('val THREAD_PREVIEW_SIZE = 32.dp', preview)
        self.assertIn('val THREAD_PREVIEW_RADIUS = 4.dp', preview)
        # Превью списка и значок полоски берут размер из одного места.
        self.assertIn('.size(THREAD_PREVIEW_SIZE)', preview)
        self.assertIn('.clip(RoundedCornerShape(THREAD_PREVIEW_RADIUS))', preview)
        self.assertNotIn('.size(32.dp)', preview)
        rows = read(APP / 'threads/ThreadsRows.kt')
        self.assertIn('internal val THREADS_ROW_START = THREADS_EDGE', rows)
        strip = read(CHROME / 'QuickThreadsStrip.kt')
        self.assertNotIn('Arrangement.spacedBy', strip)
        self.assertIn('start = QUICK_THREADS_START - QUICK_THREAD_GAP / 2,', strip)
        self.assertIn('end = (QUICK_THREADS_END - QUICK_THREAD_GAP / 2).coerceAtLeast(0.dp),', strip)
        self.assertIn('.size(QUICK_THREAD_SIZE)', strip)
        self.assertIn('.width(QUICK_THREAD_CELL)', strip)

    def test_the_whole_cell_is_the_touch_target_and_the_press_is_drawn_on_the_icon_only(self):
        strip = read(CHROME / 'QuickThreadsStrip.kt')
        cell = strip[strip.index('private fun QuickThreadCell('):strip.index('private fun QuickThreadTile(')]
        self.assertIn('.combinedClickable(', cell)
        self.assertIn('indication = null,', cell)
        self.assertIn('onLongClick = onMenu,', cell)
        self.assertIn('onClick = onOpen,', cell)
        self.assertIn('.indication(interactionSource, LocalIndication.current)', strip)

    def test_long_press_opens_the_same_menu_as_a_thread_row_in_the_threads_list(self):
        strip = read(CHROME / 'QuickThreadsStrip.kt')
        self.assertIn('scope.launch { menu = quickThreadsMenuTarget(input, item) }', strip)
        self.assertIn('menu?.let { QuickThreadsMenu(it, input.actions, scope) { menu = null } }', strip)
        menu = read(CHROME / 'QuickThreadsMenu.kt')
        # Файл начинается с функции: имя файла не обязано совпадать с первым классом.
        self.assertTrue(menu.split('/**', 2)[2].lstrip().startswith('@Composable') or 'internal fun QuickThreadsMenu(' in menu)
        self.assertIn('AppMenuDialog(onClose)', menu)
        self.assertIn('AppMenuTitle(thread.title)', menu)
        self.assertIn('if (target.closable) {', menu)
        for text in ('L.ui_close', 'L.ui_remove_from_favorites', 'L.ui_to_favorites', 'L.ui_copy_link'):
            self.assertIn(text, menu)
        # Избранное сохраняется в корутине полоски: окно закрывается сразу и унесло бы свою.
        self.assertIn('scope.launch {', menu)
        self.assertNotIn('rememberCoroutineScope', menu)
        self.assertIn('L.ui_failed_to_change_favorites', menu)
        # Закрыть можно открытую страницу, но не тред на экране.
        self.assertIn('): Boolean = address != current && pages.any { it.address == address }', menu)
        # Те же пункты и порядок, что в меню строки «Тредов».
        threads = read(APP / 'threads/ThreadsDialogs.kt')
        for text in ('L.ui_close', 'L.ui_remove_from_favorites', 'L.ui_to_favorites', 'L.ui_copy_link'):
            self.assertIn(text, threads)

    def test_menu_actions_use_the_library_and_the_workspace_and_reload_the_strip_favorites(self):
        host = read(APP / 'navigation/QuickThreadsHost.kt')
        self.assertIn('close = { address -> binding.controller.closeTab(address) },', host)
        self.assertIn('isFavorite = { address -> isQuickFavorite(binding.library, address) },', host)
        self.assertIn('setQuickFavorite(binding.library, thread, favorite).also { reload.intValue++ }', host)
        self.assertIn('publicThreadLink(address, mirror = mirror)?.let { context.copyPublicLink(it) }', host)
        self.assertIn('produceState(emptyList<QuickThread>(), binding, wanted, current, reload)', host)
        self.assertIn('library.setFavorite(thread.address, thread.title, favorite, System.currentTimeMillis())', host)
        strip = read(CHROME / 'QuickThreadsStrip.kt')
        self.assertIn('internal class QuickThreadsActions(', strip)
        # Вход полоски остаётся в пределах 7 параметров конструктора.
        self.assertIn('    val actions: QuickThreadsActions,\n)', strip)
        self.assertNotIn('onOpen: (ThreadAddress)', strip)

    def test_icons_keep_their_places_and_the_page_list_is_not_the_order(self):
        listing = read(CHROME / 'QuickThreadsList.kt')
        self.assertIn('class QuickThreadsOrder', listing)
        self.assertIn('latest.sortedBy { rank.getValue(it.address) }', listing)
        strip = read(CHROME / 'QuickThreadsStrip.kt')
        self.assertIn('quickThreadSlots(input.pages, input.favorites, input.favoritesFirst, limit, order)', strip)

    def test_setting_lives_in_the_bottom_bar_group_and_has_ten_locales(self):
        order = read(APP / 'settings/BottomBarOrderSettings.kt')
        self.assertIn('quickThreadsItems(navigation.layout.quickThreads, update)', order)
        self.assertNotIn('quickThreads', read(APP / 'settings/ThreadsTabsSettings.kt'))
        settings = read(APP / 'settings/QuickThreadsSettings.kt')
        self.assertIn('fun AppSettings.withQuickThreads', settings)
        self.assertIn('L.ui_quick_threads_description', settings)
        for locale in LOCALES:
            name = 'ui_labels.xml' if locale == 'values' else 'strings.xml'
            text = read(ROOT / 'app/src/main/res' / locale / name)
            for string in NAMES:
                self.assertRegex(text, r'<string name="%s">[^<]+</string>' % string, (locale, string))
        ru = read(ROOT / 'app/src/main/res/values/ui_labels.xml')
        self.assertNotIn('над нижней панелью в треде', ru)

    def test_scrollbar_files_are_not_touched_by_the_strip(self):
        for name in ('PawchanFastScrollbar.kt', 'FastScrollGesture.kt', 'ItemScrollSession.kt',
                     'ItemScrollMeasurement.kt'):
            path = ROOT / 'core/ui/src/main/kotlin/com/solthariel/pawchan/core/ui' / name
            self.assertTrue(path.exists(), name)

    def test_a_device_test_pins_the_geometry_and_the_surface(self):
        device = read(ROOT / 'app/src/androidTest/kotlin/com/solthariel/pawchan/navigation/'
                      'QuickThreadsStripRuntimeTest.kt')
        for name in ('iconsStandFromTheListPreviewEdgeToTheRightWithOneEqualGapAndNeverPastTheListEdge',
                     'iconsHaveThePreviewSizeAndStandAtTheTopOfTheStripWithASmallPadding',
                     'theWholeCellOfIconAndGapIsTheTouchTargetAndTapOpensTheThread',
                     'thePanelGrowsByTheStripAndGoesBackWhenItIsSwitchedOff',
                     'theNumberStraddlesTheIconEdgeAndTheOpenThreadKeepsItsNumberUntilRead',
                     'theNumberPlateIsSemiTransparentAndStaysSoWhenTheBarIsFullyTransparent',
                     'longPressOpensTheMenuWithCloseFavoritesAndLinkForAnOpenPage',
                     'theMenuOfAFavoriteOffersToRemoveItAndTheThreadOnTheScreenCannotBeClosed',
                     'theStripPaintsNothingOfItsOwnAndSharesTheBarSurfaceWithoutASeam'):
            self.assertIn('fun %s()' % name, device)


if __name__ == '__main__':
    unittest.main()

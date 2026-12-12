package com.solthariel.pawchan.settings

import android.content.res.Resources
import com.solthariel.pawchan.R

internal fun Resources.settingsLabel(label: String): String {
    val id = settingLabels[label]
    return if (id != null) getString(id) else countedSettingLabel(label) ?: label
}

/** «15 минут», «30 секунд»: единицы склоняются правилами языка. */
private fun Resources.countedSettingLabel(label: String): String? =
    COUNTED_LABEL.matchEntire(label)?.destructured?.let { (number, unit) ->
        val plural = if (unit == "минут") R.plurals.ui_minutes_count else R.plurals.ui_seconds_count
        number.toIntOrNull()?.let { count -> getQuantityString(plural, count, count) }
    }

private val COUNTED_LABEL = Regex("""(\d+) (минут|секунд)""")

private val settingLabels =
    mapOf(
        "Sage по умолчанию" to R.string.ui_sage_by_default,
        "Анимация открытия изображений" to R.string.ui_animate_image_opening,
        "Автозапуск при открытии" to R.string.ui_autostart_when_opened,
        "Автозапуск при перелистывании" to R.string.ui_autostart_when_swiping,
        "Автоскрытие" to R.string.ui_auto_hide,
        "Без мобильного интернета" to R.string.ui_no_mobile_data,
        "В 2 раза меньше" to R.string.ui_half_as_much,
        "В 4 раза меньше" to R.string.ui_a_quarter_as_much,
        "В 8 раз меньше" to R.string.ui_an_eighth_as_much,
        "Версия, обновления и статистика" to R.string.ui_section_about_summary,
        "Видео, галерея и загрузки" to R.string.ui_section_media_summary,
        "Запуск, чтение и блокировка" to R.string.ui_section_general_summary,
        "Зеркало сайта и прокси" to R.string.ui_section_network_summary,
        "Кэш и резервные копии" to R.string.ui_section_storage_summary,
        "Первая буква предложения" to R.string.ui_capitalize_hint,
        "В каталоге и на экране досок" to R.string.ui_forum_swipe_summary,
        "Версии компонентов" to R.string.ui_component_versions,
        "Версия" to R.string.ui_version_be04,
        "Вопрос автора остаётся" to R.string.ui_only_on_the_author_s,
        "Видео без звука" to R.string.ui_video_without_sound,
        "Начальная скорость видео" to R.string.ui_video_start_speed,
        "Включая отслеживаемые треды" to R.string.ui_including_watched_threads,
        "Выводить скрытые посты" to R.string.ui_show_hidden_posts,
        "Выводить скрытые треды" to R.string.ui_show_hidden_threads,
        "Галерея и видео" to R.string.ui_gallery_and_video,
        "Если поддерживается сайтом" to R.string.ui_if_supported_by_the_site,
        "Зеркало сайта" to R.string.ui_site_mirror,
        "Интервал обновления" to R.string.ui_refresh_interval,
        "Интервал проверки" to R.string.ui_check_interval,
        "Интерфейс" to R.string.ui_interface,
        "Исходный" to R.string.ui_original_7f21,
        "Как в системе" to R.string.ui_system_default,
        "Каталог" to R.string.catalog,
        "Качество JPEG" to R.string.ui_jpeg_quality,
        "Кэш" to R.string.ui_cache,
        "Легче" to R.string.ui_lighter,
        "Лимит кэша" to R.string.ui_cache_limit,
        "Лицензии" to R.string.ui_licenses,
        "Медиа" to R.string.ui_media,
        "Межстрочный интервал" to R.string.ui_line_spacing,
        "Масштаб интерфейса" to R.string.ui_interface_scale,
        "На отслеживаемые посты" to R.string.ui_watched_posts,
        "Насыщенность" to R.string.ui_saturation,
        "Начинать с заглавной" to R.string.ui_capitalize_sentences,
        "Не перекодировать" to R.string.ui_do_not_transcode,
        "Не при сворачивании" to R.string.ui_not_on_collapse,
        "О программе" to R.string.ui_about,
        "Обновление" to R.string.ui_update,
        "Обновлять избранное" to R.string.ui_refresh_favorites,
        "Обновлять открытый тред" to R.string.ui_refresh_open_thread,
        "Обновлять сохранённые копии" to R.string.ui_refresh_saved_copies,
        "Общие" to R.string.ui_general,
        "Обычная" to R.string.ui_regular,
        "Обычный" to R.string.ui_normal,
        "Остановить" to R.string.ui_stop,
        "Ответы" to R.string.ui_replies,
        "Открытый тред" to R.string.ui_open_thread,
        "Отображение" to R.string.ui_display,
        "Отправка" to R.string.ui_sending,
        "Оформление" to R.string.ui_appearance,
        "Очистить кэш" to R.string.ui_clear_cache,
        "Очищать кэш при выходе" to R.string.ui_clear_cache_on_exit,
        "Перейти к просмотренному посту" to R.string.ui_go_to_viewed_post,
        "Перекодирование изображений" to R.string.ui_image_transcoding,
        "Плеер запоминает выбор" to R.string.ui_the_player_remembers_the_selection,
        "Плотнее" to R.string.ui_denser,
        "Повторить" to R.string.ui_retry,
        "Подключение" to R.string.ui_connection,
        "Позиция треда после галереи" to R.string.ui_thread_position_after_gallery,
        "После окончания видео" to R.string.ui_after_video_ends,
        "Последний релиз" to R.string.ui_latest_release,
        "Посты, обновление и уведомления" to R.string.ui_section_threads_summary,
        "Правила скрытия постов и тредов" to R.string.ui_post_and_thread_hiding_rules,
        "Предзагружать следующее видео" to R.string.ui_preload_next_video,
        "Выключена" to R.string.ui_disabled,
        "Только Wi-Fi" to R.string.ui_wi_fi_only,
        "Любая сеть" to R.string.ui_any_network,
        "Как часто обновлять копии" to R.string.ui_copies_interval,
        "С каждой проверкой" to R.string.ui_copies_every_check,
        "Раз в час" to R.string.ui_copies_hourly,
        "Раз в 6 часов" to R.string.ui_copies_six_hours,
        "Раз в сутки" to R.string.ui_copies_daily,
        "Приложение" to R.string.ui_application,
        "Проверить обновления" to R.string.ui_check_for_updates,
        "Искать ответы на мои посты" to R.string.ui_check_my_replies,
        "Только по Wi-Fi" to R.string.ui_check_over_wi_fi,
        "Настроить форумы" to R.string.ui_configure_forums,
        "Проект" to R.string.ui_project,
        "Прозрачность верхней панели" to R.string.ui_top_bar_opacity,
        "Прозрачность нижней панели" to R.string.ui_bottom_bar_opacity,
        "Прозрачность панелей" to R.string.ui_panel_opacity,
        "Размер изображения" to R.string.ui_image_size,
        "Размер текста" to R.string.ui_text_size,
        "Режим темы" to R.string.ui_theme_mode,
        "Релизы на GitHub" to R.string.ui_github_releases,
        "Свёрнутые карточки в каталоге" to R.string.ui_show_collapsed_cards_in_catalog,
        "Свёрнутые карточки в треде" to R.string.ui_show_collapsed_cards_of_replies,
        "Светлый" to R.string.ui_light,
        "Сеть" to R.string.ui_network,
        "Системный" to R.string.ui_system,
        "Скрывать ответы @monkey" to R.string.ui_hide_monkey_replies,
        "Скрывать стикеры" to R.string.ui_hide_stickers,
        "Скрывать посты с sage" to R.string.ui_hide_sage_posts,
        "Ответы с пометкой sage, кроме OP" to R.string.ui_hide_sage_posts_summary,
        "Следовать за перекатами" to R.string.ui_follow_rollovers,
        "Автоперекат" to R.string.ui_rollover_settings,
        "Оставлять старый тред в избранном" to R.string.ui_rollover_keep_old,
        "Только выбранные треды из избранного" to R.string.ui_rollover_selected_only,
        "Треды с автоперекатом" to R.string.ui_rollover_threads,
        "Мёртвые вкладки" to R.string.ui_dead_tabs_group,
        "Закрывать вкладки мёртвых тредов" to R.string.ui_dead_tabs_title,
        "Не закрывать" to R.string.ui_dead_tabs_off,
        "Удалённые" to R.string.ui_dead_tabs_deleted,
        "Удалённые и архивные" to R.string.ui_dead_tabs_archived,
        "Удалённые, архивные и закрытые" to R.string.ui_dead_tabs_closed,
        "Смена форума свайпом" to R.string.ui_forum_swipe,
        "Список изменений" to R.string.ui_change_log,
        "Статистика" to R.string.ui_statistics,
        "Текст постов остаётся" to R.string.ui_post_text_remains,
        "Техническая информация" to R.string.ui_technical_information,
        "Треды и каталог" to R.string.ui_threads_and_catalog,
        "Тёмный" to R.string.ui_dark_masculine,
        "Показывать уведомление об ответе" to R.string.ui_reply_notifications,
        "Сначала включите следование за перекатами" to R.string.ui_keep_old_needs_follow,
        "Увеличенный" to R.string.ui_enlarged,
        "Фоновая проверка" to R.string.ui_background_check,
        "Форма ответа и вложения" to R.string.ui_section_posting_summary,
        "Формат" to R.string.ui_format,
        "Хранилище" to R.string.ui_storage,
        "Цветовая палитра" to R.string.ui_color_palette,
        "Шрифт" to R.string.ui_font,
        "Шрифт приложения" to R.string.ui_app_font,
        "Язык, тема, шрифт и панели" to R.string.ui_section_interface_summary,
        "Диагностика" to R.string.ui_diagnostics_group,
        "Отчёты о сбоях" to R.string.ui_crash_reports,
        "Поделиться журналом" to R.string.ui_share_journal,
    )

internal fun SettingsItem.localized(resources: Resources): SettingsItem {
    val name = resources.settingsLabel(title)
    return when (this) {
        is SettingsItem.Toggle -> copy(title = name, summary = summary?.let(resources::settingsLabel))
        is SettingsItem.Choice -> copy(title = name, options = options.map(resources::settingsLabel))
        is SettingsItem.Scale -> copy(title = name)
        is SettingsItem.Action -> copy(title = name)
        is SettingsItem.Custom -> copy(title = name)
    }
}

internal fun List<SettingsGroup>.localized(resources: Resources): List<SettingsGroup> =
    filter { it.items.isNotEmpty() }.map { group ->
        group.copy(
            title = resources.settingsLabel(group.title),
            items = group.items.map { it.localized(resources) },
        )
    }

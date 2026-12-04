package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.MediaPreferences
import com.solthariel.pawchan.domain.settings.VideoCompletion

internal fun mediaBehaviorGroups(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
): List<SettingsGroup> {
    val media = app.behavior.client.media
    val change: ((MediaPreferences) -> MediaPreferences) -> Unit = { transform ->
        update { current -> current.withClient { it.copy(media = transform(it.media)) } }
    }
    return listOf(
        SettingsGroup(
            "Галерея и видео",
            listOf(
                SettingsItem.Toggle(
                    "Видео без звука",
                    "Плеер запоминает выбор",
                    app.behavior.videoStartMuted,
                ) { on ->
                    update { it.copy(behavior = it.behavior.copy(videoStartMuted = on)) }
                },
                SettingsItem.Toggle("Автозапуск при открытии", null, media.playOnOpen) { on ->
                    change { it.copy(playOnOpen = on) }
                },
                SettingsItem.Toggle("Автозапуск при перелистывании", null, media.playAfterScroll) { on ->
                    change { it.copy(playAfterScroll = on) }
                },
                SettingsItem.Toggle(
                    "Позиция треда после галереи",
                    "Перейти к просмотренному посту",
                    media.syncThreadPosition,
                ) { on ->
                    change {
                        it.copy(syncThreadPosition = on)
                    }
                },
                SettingsItem.Toggle(
                    "После окончания видео",
                    if (media.completion == VideoCompletion.REPEAT) "Повторить" else "Остановить",
                    media.completion == VideoCompletion.REPEAT,
                ) { on ->
                    change {
                        it.copy(completion = if (on) VideoCompletion.REPEAT else VideoCompletion.STOP)
                    }
                },
                SettingsItem.Toggle(
                    "Предзагружать следующее видео",
                    "Тратит больше трафика",
                    media.preloadVideo,
                ) { on ->
                    change {
                        it.copy(preloadVideo = on)
                    }
                },
            ),
        ),
    )
}

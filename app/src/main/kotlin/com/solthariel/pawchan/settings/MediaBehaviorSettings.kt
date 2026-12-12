package com.solthariel.pawchan.settings

import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.ImagePreload
import com.solthariel.pawchan.domain.settings.MediaPreferences
import com.solthariel.pawchan.domain.settings.VideoCompletion
import com.solthariel.pawchan.domain.settings.VideoPlaybackSpeed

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
                SettingsItem.Toggle("Анимация открытия изображений", null, media.images.animateOpening) { on ->
                    change { it.copy(images = it.images.copy(animateOpening = on)) }
                },
                SettingsItem.Toggle(
                    "Видео без звука",
                    "Плеер запоминает выбор",
                    app.behavior.videoStartMuted,
                ) { on ->
                    update { it.copy(behavior = it.behavior.copy(videoStartMuted = on)) }
                },
                videoStartSpeedChoice(media, change),
                SettingsItem.Toggle("Автозапуск при открытии", null, media.autoplay.onOpen) { on ->
                    change { it.copy(autoplay = it.autoplay.copy(onOpen = on)) }
                },
                SettingsItem.Toggle("Автозапуск при перелистывании", null, media.autoplay.afterScroll) { on ->
                    change { it.copy(autoplay = it.autoplay.copy(afterScroll = on)) }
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
                SettingsItem.Choice(
                    "Предзагружать следующее видео",
                    listOf("Выключена", "Только Wi-Fi", "Любая сеть"),
                    media.preloadVideo.ordinal,
                ) { index ->
                    change { it.copy(preloadVideo = ImagePreload.entries[index]) }
                },
            ),
        ),
    )
}

private fun videoStartSpeedChoice(
    media: MediaPreferences,
    change: ((MediaPreferences) -> MediaPreferences) -> Unit,
): SettingsItem.Choice =
    SettingsItem.Choice(
        "Начальная скорость видео",
        VideoPlaybackSpeed.entries.map { it.label },
        media.startSpeed.ordinal,
    ) { index -> change { it.copy(startSpeed = VideoPlaybackSpeed.entries[index]) } }

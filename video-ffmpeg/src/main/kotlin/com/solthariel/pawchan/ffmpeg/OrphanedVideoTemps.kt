package com.solthariel.pawchan.ffmpeg

import java.io.File

internal const val VIDEO_TEMP_PREFIX = "neko-ffmpeg-"
internal const val VIDEO_TEMP_SUFFIX = ".media"

/**
 * Файл загрузки видео удаляет его владелец, как только закрыт плеер. Если процесс убили посреди загрузки,
 * файл (до гигабайта) остаётся в кэше навсегда. При запуске приложения плееров ещё нет, поэтому каждый такой файл,
 * созданный до [startedAt], осиротел; созданное позже принадлежит уже открытому видео и не трогается.
 * [startedAt] обязателен: его берут в самом начале запуска, а не там, где работа дошла до рабочего потока.
 * Возвращает число удалённых файлов.
 */
fun deleteOrphanedVideoTemps(
    directory: File,
    startedAt: Long,
): Int =
    directory
        .listFiles { file -> isVideoTemp(file) && file.lastModified() < startedAt }
        .orEmpty()
        .count { it.delete() }

private fun isVideoTemp(file: File): Boolean =
    file.isFile && file.name.startsWith(VIDEO_TEMP_PREFIX) && file.name.endsWith(VIDEO_TEMP_SUFFIX)

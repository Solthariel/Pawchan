package com.solthariel.pawchan.media.video

import com.solthariel.pawchan.ffmpeg.DownloadedVideoStore
import java.io.File
import java.math.BigInteger
import java.security.MessageDigest

/**
 * Целиком скачанные видео просмотрщика: открыть тот же ролик снова можно без сети.
 * Имя файла — хэш адреса, в папку попадают только законченные файлы (перенос из временной папки, она та же файловая
 * система), поэтому оборванной загрузки здесь нет. Размер ограничен всегда: сверх лимита уходят давно не открывавшиеся
 * ролики, только что сохранённый остаётся. Исключение одно: ролик, который сейчас читает плеер ([borrow] без
 * [release]), не удаляется ни вытеснением, ни очисткой; очистка помечает его, и он исчезает, как только плеер его
 * отпустит.
 * Вызовы идут на потоках загрузки и плеера, не на главном.
 */
class VideoFileCache(
    private val directory: File,
    private val maxBytes: Long,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val lock = Any()
    private val readers = HashMap<String, Int>()
    private val doomed = HashSet<String>()

    /** Сохранённый ролик для [url] без закрепления: годится, чтобы посмотреть, есть ли он. */
    fun find(url: String): File? = synchronized(lock) { touch(fileFor(url)) }

    /** Ролик для [url], закреплённый за читателем до [release]; null, если его нет или он помечен на удаление. */
    fun borrow(url: String): File? =
        synchronized(lock) {
            val file = fileFor(url)
            val ready = if (file.name in doomed) null else touch(file)
            ready?.also { readers[it.name] = (readers[it.name] ?: 0) + 1 }
        }

    /** Читатель закончил с роликом: если очистка успела его пометить, файл удаляется сейчас. */
    fun release(url: String) {
        synchronized(lock) {
            val file = fileFor(url)
            val left = (readers[file.name] ?: 0) - 1
            if (left > 0) {
                readers[file.name] = left
            } else {
                readers.remove(file.name)
                if (doomed.remove(file.name)) file.delete()
            }
        }
    }

    /** Забирает законченный [file] переносом; false — не влез в лимит, такой уже есть или перенос не удался. */
    fun retain(
        url: String,
        file: File,
    ): Boolean =
        synchronized(lock) {
            val target = fileFor(url)
            val fits = file.length() in 1L..maxBytes && !target.exists()
            val moved = fits && (directory.isDirectory || directory.mkdirs()) && file.renameTo(target)
            if (moved) {
                doomed.remove(target.name)
                target.setLastModified(now())
                evictOldest(except = target)
            }
            moved
        }

    /** Удаляет все ролики, кроме читаемых сейчас: те помечаются и уходят при [release]; false — что-то не удалилось. */
    fun clear(): Boolean =
        synchronized(lock) {
            val (inUse, idle) = stored().partition { it.name in readers }
            doomed.addAll(inUse.map { it.name })
            val removed = idle.map(File::delete).all { it }
            if (inUse.isEmpty()) directory.delete()
            removed
        }

    /** Сколько места занимает кэш. */
    fun usedBytes(): Long = synchronized(lock) { stored().sumOf(File::length) }

    private fun evictOldest(except: File) {
        val oldestFirst = stored().sortedBy(File::lastModified)
        var total = oldestFirst.sumOf(File::length)
        oldestFirst
            .asSequence()
            .filter { it != except && it.name !in readers }
            .takeWhile { total > maxBytes }
            .forEach {
                val size = it.length()
                if (it.delete()) total -= size
            }
    }

    private fun touch(file: File): File? {
        val ready = file.takeIf { it.isFile && it.length() > 0L }
        ready?.setLastModified(now())
        return ready
    }

    private fun stored(): List<File> {
        val files = directory.listFiles { file -> file.isFile && file.name.endsWith(SUFFIX) }
        return files.orEmpty().toList()
    }

    private fun fileFor(url: String): File = File(directory, hash(url) + SUFFIX)
}

/** Хэш адреса одинаковой длины: в имени файла нет символов адреса и нет столкновений длинных адресов. */
private fun hash(url: String): String =
    BigInteger(1, MessageDigest.getInstance("SHA-256").digest(url.toByteArray(Charsets.UTF_8)))
        .toString(HEX_RADIX)
        .padStart(HASH_LENGTH, '0')

/** Плеер видит кэш только через узкий интерфейс источника; снаружи модуля тип плеера не виден. */
internal fun VideoFileCache.asStore(): DownloadedVideoStore =
    object : DownloadedVideoStore {
        override fun find(url: String): File? = this@asStore.borrow(url)

        override fun release(url: String) = this@asStore.release(url)

        override fun retain(
            url: String,
            file: File,
        ): Boolean = this@asStore.retain(url, file)
    }

private const val SUFFIX = ".media"
private const val HEX_RADIX = 16
private const val HASH_LENGTH = 64

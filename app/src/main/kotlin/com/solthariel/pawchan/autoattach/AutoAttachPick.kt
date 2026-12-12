package com.solthariel.pawchan.autoattach

/** Порядок выбора файла из папки автоприкрепления. */
internal enum class AutoAttachOrder { BY_DATE, BY_NAME, SHUFFLE }

/** Что делать, когда файлы в папке закончились. */
internal enum class AutoAttachEnd { RESTART, STOP }

/** Файл пака для выбора: имя уникально внутри пака, а между паками файлы различает имя пака. */
internal data class AutoFile(
    val name: String,
    val modified: Long,
    val pack: String = "",
) {
    val key: String get() = if (pack.isEmpty()) name else "$pack/$name"
}

/** Где остановились в папке: последний использованный файл и, для «вразброс», уже вышедшие за этот круг. */
internal data class AutoCursor(
    val lastName: String? = null,
    val lastModified: Long = 0L,
    val used: Set<String> = emptySet(),
    val lastPack: String = "",
)

/** Выбранный файл и то, где окажется курсор, когда пост с ним уйдёт. */
internal data class AutoPick(
    val file: AutoFile,
    val after: AutoCursor,
)

/**
 * Следующий файл папки. Курсор хранит имя и дату последнего использованного, а не номер: новые и удалённые файлы
 * ничего не сдвигают. [random] отдаёт число от 0 до n без n.
 */
internal fun pickAutoFile(
    files: List<AutoFile>,
    order: AutoAttachOrder,
    cursor: AutoCursor,
    end: AutoAttachEnd,
    random: (Int) -> Int,
): AutoPick? {
    if (files.isEmpty()) return null
    return when (order) {
        AutoAttachOrder.SHUFFLE -> pickShuffled(files, cursor, end, random)
        else -> pickInOrder(files.sortedWith { a, b -> compareFiles(order, a, b) }, order, cursor, end)
    }
}

private fun pickInOrder(
    sorted: List<AutoFile>,
    order: AutoAttachOrder,
    cursor: AutoCursor,
    end: AutoAttachEnd,
): AutoPick? {
    val last = cursor.lastName?.let { AutoFile(it, cursor.lastModified, cursor.lastPack) }
    val next = if (last == null) sorted.first() else sorted.firstOrNull { compareFiles(order, it, last) > 0 }
    val chosen = next ?: sorted.first().takeIf { end == AutoAttachEnd.RESTART }
    return chosen?.let { AutoPick(it, AutoCursor(it.name, it.modified, lastPack = it.pack)) }
}

private fun pickShuffled(
    files: List<AutoFile>,
    cursor: AutoCursor,
    end: AutoAttachEnd,
    random: (Int) -> Int,
): AutoPick? {
    val fresh = files.filter { it.key !in cursor.used }
    val lastKey = cursor.lastName?.let { AutoFile(it, 0L, cursor.lastPack).key }
    val restarting = fresh.isEmpty()
    if (restarting && end == AutoAttachEnd.STOP) return null
    val pool = if (restarting) files.filter { files.size == 1 || it.key != lastKey } else fresh
    val chosen = pool[random(pool.size).coerceIn(0, pool.lastIndex)]
    val used = if (restarting) setOf(chosen.key) else cursor.used + chosen.key
    return AutoPick(chosen, AutoCursor(chosen.name, chosen.modified, used, chosen.pack))
}

private fun compareFiles(
    order: AutoAttachOrder,
    a: AutoFile,
    b: AutoFile,
): Int =
    if (order == AutoAttachOrder.BY_DATE && a.modified != b.modified) {
        a.modified.compareTo(b.modified)
    } else {
        naturalCompare(a.name, b.name).takeIf { it != 0 }
            ?: a.pack.compareTo(b.pack).takeIf { it != 0 }
            ?: a.name.compareTo(b.name)
    }

private val NAME_CHUNK = Regex("\\d+|\\D+")

/** Имена по алфавиту без учёта регистра, числа по значению: «2» раньше «10». */
internal fun naturalCompare(
    a: String,
    b: String,
): Int {
    val left = NAME_CHUNK.findAll(a).map { it.value }.toList()
    val right = NAME_CHUNK.findAll(b).map { it.value }.toList()
    val different = left.zip(right).map { (x, y) -> compareChunks(x, y) }.firstOrNull { it != 0 }
    return different ?: left.size.compareTo(right.size)
}

private fun compareChunks(
    x: String,
    y: String,
): Int =
    if (x[0].isDigit() && y[0].isDigit()) {
        val first = x.trimStart('0')
        val second = y.trimStart('0')
        if (first.length != second.length) first.length.compareTo(second.length) else first.compareTo(second)
    } else {
        x.lowercase().compareTo(y.lowercase())
    }

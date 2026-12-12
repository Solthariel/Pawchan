package com.solthariel.pawchan.data.drafts

/**
 * Правки, которые превращают [old] в [new]. Совпадающие куски пропускаются, поэтому одиночная правка,
 * удаление, вставка и переезд элемента в конец описываются одной-двумя короткими правками. Перестановка
 * всего списка упирается в [MAX_SPLICES] и пишется одной заменой хвоста: дольше, но так же верно.
 */
internal fun <T> listSplices(
    old: List<T>,
    new: List<T>,
): List<Splice<T>> = SpliceScan(old, new).run()

/** Замена [removed] элементов, начиная с [at], на [inserted]; позиции считаются в уже исправленном списке. */
internal class Splice<T>(
    val at: Int,
    var removed: Int,
    val inserted: MutableList<T>,
)

private class SpliceScan<T>(
    private val old: List<T>,
    private val new: List<T>,
) {
    private val result = ArrayList<Splice<T>>()
    private var from = 0
    private var to = 0

    fun run(): List<Splice<T>> {
        skipEqual()
        while (from < old.size || to < new.size) {
            step()
            skipEqual()
        }
        return result
    }

    private fun skipEqual() {
        while (from < old.size && to < new.size && old[from] == new[to]) {
            from++
            to++
        }
    }

    private fun step() {
        when {
            result.size >= MAX_SPLICES || from == old.size || to == new.size -> replaceRest()
            from + 1 < old.size && old[from + 1] == new[to] -> dropOne()
            to + 1 < new.size && old[from] == new[to + 1] -> insertOne()
            else -> replaceOne()
        }
    }

    private fun dropOne() {
        emit(1, emptyList())
        from++
    }

    private fun insertOne() {
        emit(0, listOf(new[to]))
        to++
    }

    private fun replaceOne() {
        emit(1, listOf(new[to]))
        from++
        to++
    }

    private fun replaceRest() {
        emit(old.size - from, new.subList(to, new.size))
        from = old.size
        to = new.size
    }

    private fun emit(
        removed: Int,
        inserted: List<T>,
    ) {
        val last = result.lastOrNull()
        if (last != null && last.at + last.inserted.size == to) {
            last.removed += removed
            last.inserted.addAll(inserted)
        } else {
            result += Splice(to, removed, ArrayList(inserted))
        }
    }
}

private const val MAX_SPLICES = 64

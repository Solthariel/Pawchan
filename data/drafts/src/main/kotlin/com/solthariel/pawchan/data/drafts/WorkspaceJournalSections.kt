package com.solthariel.pawchan.data.drafts

import com.solthariel.pawchan.domain.workspace.WorkspaceState
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/** Все списочные разделы снимка; остальное (маршруты и будущие поля) журнал пишет «шапкой» целиком. */
internal val journalSections: List<JournalSection<*>> by lazy {
    listOf(
        listSection("posts", WorkspaceState::posts) { state, values -> state.copy(posts = values) },
        listSection("replies", WorkspaceState::replies) { state, values -> state.copy(replies = values) },
        listSection("tabs", WorkspaceState::tabs) { state, values -> state.copy(tabs = values) },
        listSection("media", WorkspaceState::media) { state, values -> state.copy(media = values) },
        listSection("copies", WorkspaceState::copies) { state, values -> state.copy(copies = values) },
        setSection("hiddenThreads", { it.marks.hidden }) { state, values ->
            state.copy(marks = state.marks.copy(hidden = values))
        },
        setSection("dismissedReplies", { it.marks.dismissedReplies }) { state, values ->
            state.copy(marks = state.marks.copy(dismissedReplies = values))
        },
        mapSection("arhivach", { it.marks.arhivach }) { state, values ->
            state.copy(marks = state.marks.copy(arhivach = values))
        },
        mapSection("seen", { it.marks.seen }) { state, values -> state.copy(marks = state.marks.copy(seen = values)) },
        mapSection("readingReturns", { it.marks.readingReturns }) { state, values ->
            state.copy(marks = state.marks.copy(readingReturns = values))
        },
    )
}

/** Пустой снимок: основа, в которую подставляется один раздел, чтобы раскодировать его элементы. */
internal val emptyWorkspaceJson: JsonObject by lazy { encodeWorkspaceJson(WorkspaceState()) }

/**
 * Раздел workspace.json, который журнал пишет по элементам. [name] совпадает с ключом снимка, а элементы
 * кодируются тем же кодеком, что и снимок: формат журнала не может разойтись с форматом файла.
 */
internal class JournalSection<T>(
    val name: String,
    private val source: (WorkspaceState) -> Any,
    private val items: (WorkspaceState) -> List<T>,
    private val withItems: (WorkspaceState, List<T>) -> WorkspaceState,
) {
    /** Позиционные правки раздела или null, если раздел не менялся. */
    fun changes(
        old: WorkspaceState,
        new: WorkspaceState,
    ): JsonArray? {
        val splices = if (source(old) === source(new)) emptyList() else listSplices(items(old), items(new))
        return splices.takeIf { it.isNotEmpty() }?.let { found -> JsonArray(found.map { encodeSplice(it) }) }
    }

    fun applyChanges(
        state: WorkspaceState,
        changes: JsonArray,
    ): WorkspaceState {
        val values = items(state).toMutableList()
        changes.forEach { change -> applySplice(values, change.jsonArray) }
        return withItems(state, values)
    }

    fun clear(state: WorkspaceState): WorkspaceState = withItems(state, emptyList())

    fun copy(
        from: WorkspaceState,
        into: WorkspaceState,
    ): WorkspaceState = withItems(into, items(from))

    private fun encodeSplice(splice: Splice<T>): JsonArray {
        val inserted = encodeWorkspaceJson(withItems(WorkspaceState(), splice.inserted)).getValue(name).jsonArray
        return JsonArray(listOf(JsonPrimitive(splice.at), JsonPrimitive(splice.removed), inserted))
    }

    private fun applySplice(
        values: MutableList<T>,
        change: JsonArray,
    ) {
        val at = change[0].jsonPrimitive.int
        val removed = change[1].jsonPrimitive.int
        require(at >= 0 && removed >= 0 && at + removed <= values.size) { "Damaged workspace journal" }
        val root = JsonObject(emptyWorkspaceJson + (name to change[2].jsonArray))
        values.subList(at, at + removed).clear()
        values.addAll(at, items(decodeWorkspaceJson(root)))
    }
}

private fun <T> listSection(
    name: String,
    items: (WorkspaceState) -> List<T>,
    withItems: (WorkspaceState, List<T>) -> WorkspaceState,
): JournalSection<T> = JournalSection(name, items, items, withItems)

private fun <T> setSection(
    name: String,
    items: (WorkspaceState) -> Set<T>,
    withItems: (WorkspaceState, Set<T>) -> WorkspaceState,
): JournalSection<T> =
    JournalSection(name, items, { items(it).toList() }) { state, values ->
        withItems(state, values.toSet())
    }

private fun <K, V> mapSection(
    name: String,
    items: (WorkspaceState) -> Map<K, V>,
    withItems: (WorkspaceState, Map<K, V>) -> WorkspaceState,
): JournalSection<Pair<K, V>> =
    JournalSection(name, items, { items(it).toList() }) { state, values ->
        withItems(state, values.toMap())
    }

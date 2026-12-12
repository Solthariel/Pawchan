package com.solthariel.pawchan.data.drafts

import com.solthariel.pawchan.domain.workspace.WorkspaceState
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/**
 * Одна запись журнала: позиционные правки изменившихся разделов и, если менялось что-то вне списков,
 * «шапка» снимка целиком. Пустая запись значит, что писать нечего.
 */
internal fun journalRecord(
    old: WorkspaceState,
    new: WorkspaceState,
): JsonObject =
    buildJsonObject {
        journalSections.forEach { section ->
            section.changes(old, new)?.let { changes -> put(section.name, changes) }
        }
        val head = new.withoutSections()
        if (old.withoutSections() != head) put(HEAD_KEY, encodeHead(head))
    }

/** Применяет запись к состоянию, от которого она была посчитана. */
internal fun WorkspaceState.withJournalRecord(record: JsonObject): WorkspaceState {
    val changed =
        journalSections.fold(this) { state, section ->
            record[section.name]?.let { section.applyChanges(state, it.jsonArray) } ?: state
        }
    val head = record[HEAD_KEY]?.jsonObject ?: return changed
    val decoded = decodeWorkspaceJson(JsonObject(emptyWorkspaceJson + head))
    return journalSections.fold(decoded) { state, section -> section.copy(changed, state) }
}

private fun WorkspaceState.withoutSections(): WorkspaceState =
    journalSections.fold(this) { state, section ->
        section.clear(state)
    }

private fun encodeHead(head: WorkspaceState): JsonObject {
    val names = journalSections.mapTo(HashSet()) { it.name }
    return JsonObject(encodeWorkspaceJson(head).filterKeys { it !in names && it != VERSION_KEY })
}

private const val HEAD_KEY = "head"
private const val VERSION_KEY = "version"

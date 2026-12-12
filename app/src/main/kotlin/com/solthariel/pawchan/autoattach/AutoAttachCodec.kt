package com.solthariel.pawchan.autoattach

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

internal fun encodeAutoAttach(state: AutoAttachState): String =
    buildJsonObject {
        put("packs", JsonArray(state.packs.sorted().map { JsonPrimitive(it) }))
        put("hide", state.hideFromGallery)
        put("order", state.order.name)
        put("end", state.end.name)
        put("boards", JsonObject(state.boards.mapValues { packsJson(it.value) }))
        put("threads", JsonObject(state.threads.mapValues { JsonPrimitive(it.value) }))
        put("cursors", JsonObject(state.cursors.mapValues { cursorJson(it.value) }))
    }.toString()

/** Испорченный или чужой файл читается как пустое состояние, а не роняет приложение. */
internal fun decodeAutoAttach(text: String): AutoAttachState =
    try {
        val root = Json.parseToJsonElement(text).jsonObject
        AutoAttachState(
            packs = root.packs(),
            hideFromGallery = (root["hide"] as? JsonPrimitive)?.booleanOrNull ?: true,
            order = root.choice("order", AutoAttachOrder.BY_DATE),
            end = root.choice("end", AutoAttachEnd.RESTART),
            boards = root.section("boards").pairs(::packsOf),
            threads = root.section("threads").pairs { it.number() },
            cursors = root.section("cursors").pairs { (it as? JsonObject)?.let(::cursorOf) },
        )
    } catch (_: IllegalArgumentException) {
        AutoAttachState()
    }

private fun cursorJson(cursor: AutoCursor): JsonObject =
    buildJsonObject {
        put("name", cursor.lastName)
        put("modified", cursor.lastModified)
        put("used", JsonArray(cursor.used.map { JsonPrimitive(it) }))
        put("pack", cursor.lastPack)
    }

private fun cursorOf(item: JsonObject): AutoCursor =
    AutoCursor(
        lastName = item.text("name"),
        lastModified = item["modified"]?.number() ?: 0L,
        used = (item["used"] as? JsonArray).orEmpty().mapNotNull { it.text() }.toSet(),
        lastPack = item.text("pack").orEmpty(),
    )

private fun packsJson(packs: Set<String>): JsonArray = JsonArray(packs.sorted().map { JsonPrimitive(it) })

/** Набор паков читается и из списка, и из одного имени старого файла с одной папкой. */
private fun packsOf(element: JsonElement): Set<String>? =
    (element as? JsonArray)?.mapNotNull { it.text() }?.toSet() ?: element.text()?.let { setOf(it) }

private fun JsonObject.packs(): Set<String> = (this["packs"] ?: this["folder"])?.let(::packsOf).orEmpty()

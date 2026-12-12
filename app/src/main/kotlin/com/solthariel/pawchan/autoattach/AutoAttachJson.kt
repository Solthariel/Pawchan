package com.solthariel.pawchan.autoattach

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

internal fun JsonElement.text(): String? = (this as? JsonPrimitive)?.contentOrNull

internal fun JsonElement.number(): Long? = (this as? JsonPrimitive)?.longOrNull

/** Значения, которые не читаются, пропускаются вместе со своим ключом. */
internal fun <T : Any> Map<String, JsonElement>.pairs(read: (JsonElement) -> T?): Map<String, T> =
    mapNotNull { (key, value) -> read(value)?.let { key to it } }.toMap()

internal fun JsonObject.text(key: String): String? = this[key]?.text()

internal fun JsonObject.section(key: String): Map<String, JsonElement> = (this[key] as? JsonObject).orEmpty()

internal inline fun <reified E : Enum<E>> JsonObject.choice(
    key: String,
    default: E,
): E {
    val name = text(key)
    return enumValues<E>().firstOrNull { it.name == name } ?: default
}

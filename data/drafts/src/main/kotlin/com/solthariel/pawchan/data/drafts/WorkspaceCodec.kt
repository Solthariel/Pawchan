package com.solthariel.pawchan.data.drafts

import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.workspace.OpenThread
import com.solthariel.pawchan.domain.workspace.StoredPost
import com.solthariel.pawchan.domain.workspace.StoredReply
import com.solthariel.pawchan.domain.workspace.ThreadEnding
import com.solthariel.pawchan.domain.workspace.ThreadEndingKind
import com.solthariel.pawchan.domain.workspace.ThreadMarks
import com.solthariel.pawchan.domain.workspace.WorkspaceRoutes
import com.solthariel.pawchan.domain.workspace.WorkspaceState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

internal fun encodeWorkspace(state: WorkspaceState): String = encodeWorkspaceJson(state).toString()

/** Корень workspace.json; журнал кодирует через него и отдельные элементы, чтобы формат не расходился. */
internal fun encodeWorkspaceJson(state: WorkspaceState): JsonObject =
    buildJsonObject {
        put("version", 1)
        put("route", state.lastRoute?.let(::JsonPrimitive) ?: JsonNull)
        put("base", state.baseRoute?.let(::JsonPrimitive) ?: JsonNull)
        put("reading", state.readingRoute?.let(::JsonPrimitive) ?: JsonNull)
        put(
            "posts",
            JsonArray(
                state.posts.map {
                    buildJsonObject {
                        put("post", it.post.encodePost())
                        put("title", it.title?.let(::JsonPrimitive) ?: JsonNull)
                        put("own", it.own)
                        put("tracking", it.tracking)
                    }
                },
            ),
        )
        put(
            "replies",
            JsonArray(
                state.replies.map {
                    buildJsonObject {
                        put("post", it.post.encodePost())
                        put("title", it.title?.let(::JsonPrimitive) ?: JsonNull)
                        put("unread", it.unread)
                    }
                },
            ),
        )
        put(
            "tabs",
            JsonArray(
                state.tabs.map { it.encodeTab() },
            ),
        )
        put("hiddenThreads", JsonArray(state.marks.hidden.map { it.encodeAddress() }))
        put("arhivach", encodeArhivachLinks(state.marks.arhivach))
        put("seen", encodeSeenThreads(state.marks.seen))
        put("readingReturns", encodeReadingReturns(state.marks.readingReturns))
        put("dismissedReplies", JsonArray(state.marks.dismissedReplies.map { it.encodeAddress() }))
        put("media", JsonArray(state.media.map { it.encodeMedia() }))
        put(
            "copies",
            JsonArray(
                state.copies.map {
                    it.encodeCopy()
                },
            ),
        )
    }

internal fun decodeWorkspace(text: String): WorkspaceState {
    val root = Json.parseToJsonElement(text).jsonObject
    return decodeWorkspaceJson(root)
}

internal fun decodeWorkspaceJson(root: JsonObject): WorkspaceState {
    require(root.requiredValue("version").jsonPrimitive.int == 1) { "Unsupported workspace version" }
    return WorkspaceState(
        posts =
            root.requiredValue("posts").jsonArray.map { element ->
                val item = element.jsonObject
                StoredPost(
                    item.requiredValue("post").jsonObject.decodePost(),
                    item.nullableString("title"),
                    item.boolean("own"),
                    item["tracking"]?.jsonPrimitive?.booleanOrNull != false,
                )
            },
        replies =
            root.requiredValue("replies").jsonArray.map { element ->
                val item = element.jsonObject
                StoredReply(
                    item.requiredValue("post").jsonObject.decodePost(),
                    item.nullableString("title"),
                    item.boolean("unread"),
                )
            },
        tabs =
            root.requiredValue("tabs").jsonArray.map { it.jsonObject.decodeTab() },
        media = root.requiredValue("media").jsonArray.map { it.jsonObject.decodeMedia() },
        copies =
            root.requiredValue("copies").jsonArray.map { element ->
                val item = element.jsonObject
                item.decodeCopy()
            },
        routes =
            WorkspaceRoutes(
                root.nullableString("route"),
                root.nullableString("base"),
                root.nullableString("reading"),
            ),
        marks = root.decodeMarks(),
    )
}

private fun encodeSeenThreads(seen: Map<ThreadAddress, Long>): JsonArray =
    JsonArray(
        seen.map { (address, post) ->
            buildJsonObject {
                put("address", address.encodeAddress())
                put("post", post)
            }
        },
    )

private fun decodeSeenThreads(element: kotlinx.serialization.json.JsonElement?): Map<ThreadAddress, Long> =
    element
        ?.jsonArray
        ?.associate { item ->
            val value = item.jsonObject
            value.requiredValue("address").jsonObject.decodeAddress() to value.requiredValue("post").jsonPrimitive.long
        }.orEmpty()

private fun encodeArhivachLinks(links: Map<ThreadAddress, String>): JsonArray =
    JsonArray(
        links.map { (address, url) ->
            buildJsonObject {
                put("address", address.encodeAddress())
                put("url", url)
            }
        },
    )

private fun JsonObject.decodeMarks(): ThreadMarks =
    ThreadMarks(
        hidden =
            this["hiddenThreads"]
                ?.jsonArray
                ?.map { it.jsonObject.decodeAddress() }
                ?.toSet()
                .orEmpty(),
        arhivach =
            this["arhivach"]
                ?.jsonArray
                ?.associate { element ->
                    val item = element.jsonObject
                    item.requiredValue("address").jsonObject.decodeAddress() to
                        item.requiredValue("url").jsonPrimitive.content
                }.orEmpty(),
        seen = decodeSeenThreads(this["seen"]),
        readingReturns = decodeReadingReturns(this["readingReturns"]),
        dismissedReplies =
            this["dismissedReplies"]
                ?.jsonArray
                ?.map { it.jsonObject.decodeAddress() }
                ?.toSet()
                .orEmpty(),
    )

private fun OpenThread.encodeTab(): JsonObject =
    buildJsonObject {
        put("address", address.encodeAddress())
        put("title", title?.let(::JsonPrimitive) ?: JsonNull)
        put("postId", postId?.let(::JsonPrimitive) ?: JsonNull)
        put("offset", offset)
        if (visitedAt != 0L) put("visitedAt", visitedAt)
        ending?.let { end ->
            put(
                "ending",
                buildJsonObject {
                    put("kind", end.kind.name)
                    put("since", end.since)
                    put("confirmed", end.confirmed)
                },
            )
        }
    }

private fun JsonObject.decodeTab(): OpenThread =
    OpenThread(
        requiredValue("address").jsonObject.decodeAddress(),
        nullableString("title"),
        this["postId"]?.jsonPrimitive?.longOrNull,
        requiredValue("offset").jsonPrimitive.int,
        this["visitedAt"]?.jsonPrimitive?.longOrNull ?: 0L,
        (this["ending"] as? JsonObject)?.decodeEnding(),
    )

/** Неизвестный вид конца (файл из будущей версии) читается как «конца нет»: вкладку это не закроет. */
private fun JsonObject.decodeEnding(): ThreadEnding? {
    val kind = ThreadEndingKind.entries.firstOrNull { it.name == nullableString("kind") } ?: return null
    return ThreadEnding(
        kind,
        requiredValue("since").jsonPrimitive.long,
        this["confirmed"]?.jsonPrimitive?.booleanOrNull == true,
    )
}

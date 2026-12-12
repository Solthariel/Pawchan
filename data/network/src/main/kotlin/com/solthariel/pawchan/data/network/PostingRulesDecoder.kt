package com.solthariel.pawchan.data.network

import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.posting.PostingFailure
import com.solthariel.pawchan.domain.posting.PostingFeatures
import com.solthariel.pawchan.domain.posting.PostingIdentityRules
import com.solthariel.pawchan.domain.posting.PostingOutcome
import com.solthariel.pawchan.domain.posting.PostingRules
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

internal fun decodePostingRules(
    board: BoardAddress,
    payload: String,
): PostingOutcome<PostingRules> {
    val root = Json.parseToJsonElement(payload) as? JsonObject
    val metadata = root?.get("board") as? JsonObject
    if (metadata == null || (metadata["id"] as? JsonPrimitive)?.contentOrNull != board.board.value) {
        return PostingOutcome.Failure(PostingFailure.InvalidResponse)
    }
    val defaults = PostingRules()
    val extensions =
        (metadata["file_types"] as? JsonArray)
            ?.mapNotNull {
                (it as? JsonPrimitive)?.contentOrNull?.lowercase()
            }?.toSet() ?: defaults.extensions
    val maxBytes = (metadata["max_files_size"] as? JsonPrimitive)?.intOrNull?.toLong()?.times(BYTES_PER_KIBIBYTE)
    // Dvach's regular post contract permits four files when the payload has no per-post count.
    val fileCount = (metadata["max_files_count"] as? JsonPrimitive)?.intOrNull ?: defaults.maxFiles
    val commentLimit = (metadata["max_comment"] as? JsonPrimitive)?.intOrNull ?: defaults.maxCommentLength
    return PostingOutcome.Success(
        PostingRules(
            maxFiles = if (extensions.isEmpty()) 0 else fileCount.coerceIn(0, PostingRules.MAX_LOCAL_FILES),
            maxTotalFileBytes =
                maxBytes?.coerceIn(1, PostingRules.MAX_TOTAL_BYTES)?.toInt() ?: defaults.maxTotalFileBytes,
            maxCommentLength = commentLimit.coerceIn(1, defaults.maxCommentLength),
            identity =
                PostingIdentityRules(
                    namesEnabled = metadata.flag("enable_names") ?: true,
                    icons = decodePostingIcons(metadata),
                ),
            features =
                PostingFeatures(
                    subject = metadata.flag("enable_subject") ?: true,
                    sage = metadata.flag("enable_sage") ?: true,
                    tags = metadata.containsKey("tags"),
                    attachmentSpoilers = true,
                    monkey = board.board.value == MONKEY_FREE_BOARD,
                ),
            extensions = extensions + if ("jpg" in extensions) setOf("jpeg") else emptySet(),
        ),
    )
}

private const val BYTES_PER_KIBIBYTE = 1024

/** Бот @monkey на 2ch бесплатен только в /b/; на остальных досках он требует пасскод. */
private const val MONKEY_FREE_BOARD = "b"

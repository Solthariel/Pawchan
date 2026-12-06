package com.solthariel.pawchan.data.drafts

import com.solthariel.pawchan.domain.drafts.DraftText
import com.solthariel.pawchan.domain.drafts.MediaDraftOptions
import com.solthariel.pawchan.domain.posting.PostingOptions
import com.solthariel.pawchan.domain.posting.PostingRules
import com.solthariel.pawchan.domain.posting.ReplyAttachment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.IOException

class DraftIndexCodecTest {
    private val hash = "a".repeat(HASH_LENGTH)

    private fun media(
        mediaHash: String = hash,
        bytes: Long = 10L,
        optional: Boolean = true,
    ): CachedDraftMedia =
        CachedDraftMedia(
            hash = mediaHash,
            name = "pic.png",
            mime = if (optional) "image/png" else null,
            bytes = bytes,
            options = MediaDraftOptions(),
            dimensions = if (optional) "10x20" else null,
            preview = if (optional) CachedDraftPreview(hash, 5L) else null,
        )

    private fun record(
        key: String = "dvach/b/1",
        files: List<CachedDraftMedia> = listOf(media()),
    ): DraftRecord =
        DraftRecord(
            key = key,
            text = DraftText("subject", "comment", "sage"),
            options = PostingOptions("Neko", sage = true, tag = "t"),
            media = files,
        )

    private fun rejected(records: List<DraftRecord>) {
        assertThrows(IOException::class.java) { decodeStoredDraftIndex(encodeDraftIndex(records)) }
    }

    @Test fun everyFieldSurvivesAnEncodeDecodeRoundTrip() {
        val records = listOf(record("dvach/b/1"), record("dvach/po/2", listOf(media(optional = false))))
        assertEquals(records, decodeDraftIndex(encodeDraftIndex(records)))
    }

    @Test fun anEmptyIndexIsValid() {
        assertEquals(emptyList<DraftRecord>(), decodeStoredDraftIndex(encodeDraftIndex(emptyList())))
    }

    @Test fun theDraftLimitIsInclusive() {
        val records = (1..MAX_DRAFTS).map { record("dvach/b/$it") }
        assertEquals(records, decodeStoredDraftIndex(encodeDraftIndex(records)))
        rejected(records + record("dvach/b/${MAX_DRAFTS + 1}"))
    }

    @Test fun theLocalFileLimitIsInclusive() {
        val full = listOf(record(files = List(PostingRules.MAX_LOCAL_FILES) { media() }))
        assertEquals(full, decodeStoredDraftIndex(encodeDraftIndex(full)))
        rejected(listOf(record(files = full.single().media + media())))
    }

    @Test fun aMalformedFileHashIsRejected() {
        rejected(listOf(record(files = listOf(media(mediaHash = "A".repeat(HASH_LENGTH))))))
        rejected(listOf(record(files = listOf(media(mediaHash = "a".repeat(HASH_LENGTH - 1))))))
        rejected(listOf(record(files = listOf(media(mediaHash = "g".repeat(HASH_LENGTH))))))
    }

    @Test fun fileSizesOutsideTheAllowedRangeAreRejected() {
        rejected(listOf(record(files = listOf(media(bytes = 0L)))))
        rejected(listOf(record(files = listOf(media(bytes = ReplyAttachment.MAX_ATTACHMENT_BYTES + 1L)))))
        val largest = listOf(record(files = listOf(media(bytes = ReplyAttachment.MAX_ATTACHMENT_BYTES.toLong()))))
        assertEquals(largest, decodeStoredDraftIndex(encodeDraftIndex(largest)))
    }

    @Test fun anOversizedPreviewIsRejected() {
        val oversized = media().copy(preview = CachedDraftPreview(hash, MAX_PREVIEW_BYTES + 1L))
        rejected(listOf(record(files = listOf(oversized))))
    }

    @Test fun structurallyWrongContentBecomesAnIoFailure() {
        listOf("not json", "{}", "[1]", "[{}]", """[{"key":"k"}]""").forEach { content ->
            assertThrows(content, IOException::class.java) { decodeStoredDraftIndex(content) }
        }
    }

    private companion object {
        const val HASH_LENGTH = 64
    }
}

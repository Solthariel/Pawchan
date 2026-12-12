package com.solthariel.pawchan.data.drafts

import com.solthariel.pawchan.domain.model.AttachmentId
import com.solthariel.pawchan.domain.model.AttachmentSource
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.MediaAttachment
import com.solthariel.pawchan.domain.model.MediaKind
import com.solthariel.pawchan.domain.model.PostAddress
import com.solthariel.pawchan.domain.model.PostContent
import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostMetadata
import com.solthariel.pawchan.domain.model.PostTextRun
import com.solthariel.pawchan.domain.model.RemoteUrl
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadFlags
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.workspace.OpenThread
import com.solthariel.pawchan.domain.workspace.ReadingReturnPoint
import com.solthariel.pawchan.domain.workspace.StoredPost
import com.solthariel.pawchan.domain.workspace.StoredReply
import com.solthariel.pawchan.domain.workspace.ThreadCopy
import com.solthariel.pawchan.domain.workspace.ThreadMarks
import com.solthariel.pawchan.domain.workspace.WorkspaceRoutes
import com.solthariel.pawchan.domain.workspace.WorkspaceState
import org.junit.Assert.assertEquals

internal fun journalThread(number: Long): ThreadAddress =
    ThreadAddress(
        BoardAddress(requireNotNull(SiteId.parse("dvach")), requireNotNull(BoardId.parse("b"))),
        requireNotNull(ThreadId.parse(number)),
    )

internal fun journalPost(
    thread: ThreadAddress,
    id: Long,
): BoardPost =
    BoardPost(
        PostAddress(thread, requireNotNull(PostId.parse(id))),
        PostContent(PostDocument(listOf(PostTextRun("post $id"))), PostMetadata("name", "date", false)),
        emptyList(),
    )

internal fun journalCopy(
    thread: ThreadAddress,
    posts: Int,
    savedAt: Long,
): ThreadCopy {
    val rows = (1..posts).map { journalPost(thread, it.toLong()) }
    return ThreadCopy(ThreadSnapshot(thread, "copy", ThreadFlags(false, false, true), rows), savedAt)
}

internal fun journalMedia(url: String): MediaAttachment =
    MediaAttachment(
        requireNotNull(AttachmentId.parse("file")),
        "file.png",
        AttachmentSource(requireNotNull(RemoteUrl.parse(url)), null),
        null,
        MediaKind.IMAGE,
    )

/** Состояние, в котором заполнен каждый раздел снимка. */
internal fun fullWorkspace(): WorkspaceState {
    val first = journalThread(100)
    val second = journalThread(200)
    return WorkspaceState(
        posts = listOf(StoredPost(journalPost(first, 101), "own", own = true)),
        replies =
            listOf(
                StoredReply(journalPost(first, 102), "reply"),
                StoredReply(journalPost(second, 201), null, false),
            ),
        tabs = listOf(OpenThread(first, "first", 101, 12), OpenThread(second, null)),
        media = listOf(journalMedia("https://2ch.hk/b/src/1.png")),
        copies = listOf(journalCopy(second, 3, 77)),
        routes = WorkspaceRoutes("thread/dvach/b/100", "catalog/dvach/b", "thread/dvach/b/200"),
        marks =
            ThreadMarks(
                hidden = setOf(second),
                arhivach = mapOf(first to "https://arhivach.example/1"),
                seen = mapOf(first to 102L, second to 201L),
                dismissedReplies = setOf(second),
                readingReturns = mapOf(first to ReadingReturnPoint(101, 5)),
            ),
    )
}

/** Состояния совпадают так, как их видит файл: тем же кодеком, что пишет снимок. */
internal fun assertSameOnDisk(
    expected: WorkspaceState,
    actual: WorkspaceState,
) {
    assertEquals(encodeWorkspace(expected), encodeWorkspace(actual))
}

package com.solthariel.pawchan.library

import com.solthariel.pawchan.domain.boards.ArchivedThreadSummary
import com.solthariel.pawchan.domain.model.ThreadAddress
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

internal data class ArchiveThreadPresentation(
    val address: ThreadAddress,
    val subject: String,
    /** «№ треда»: слева в строке сведений, как в шапке поста. */
    val number: String,
    /** Дата создания; null — архив её не сообщил. */
    val created: String? = null,
    /** «Дата в архиве: …»; подпись переводит общий словарь подписей. */
    val archived: String? = null,
)

internal fun presentArchiveThread(
    thread: ArchivedThreadSummary,
    zone: ZoneId = ZoneId.systemDefault(),
): ArchiveThreadPresentation {
    val created =
        thread.timestampSeconds?.let {
            DateTimeFormatter.ofPattern("dd.MM.yy HH:mm").withZone(zone).format(Instant.ofEpochSecond(it))
        }
    return ArchiveThreadPresentation(
        address = thread.address,
        subject = thread.subject,
        number = "№${thread.address.thread.value}",
        created = created,
        archived = thread.archiveDate?.let { "Дата в архиве: $it" },
    )
}

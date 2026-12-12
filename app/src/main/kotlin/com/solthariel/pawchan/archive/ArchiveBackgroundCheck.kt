package com.solthariel.pawchan.archive

import android.content.Context
import com.solthariel.pawchan.data.drafts.FileWorkspaceRepository
import com.solthariel.pawchan.data.network.ArhivachApi
import com.solthariel.pawchan.data.network.ArhivachCookieJar
import com.solthariel.pawchan.domain.archive.ArchiveSynchronizer
import com.solthariel.pawchan.domain.thread.ThreadRepository
import okhttp3.OkHttpClient
import java.io.File
import java.io.IOException

internal suspend fun checkWorkspaceArchives(
    context: Context,
    live: ThreadRepository,
    client: OkHttpClient,
    everyMinutes: Int = 0,
): Boolean {
    val workspace = FileWorkspaceRepository(File(context.filesDir, "workspace"))
    val external =
        ArhivachApi(
            client
                .newBuilder()
                .cookieJar(ArhivachCookieJar())
                .followRedirects(false)
                .followSslRedirects(false)
                .build(),
        )
    return try {
        val now = System.currentTimeMillis()
        val due = copiesDue(now, ArchiveUpdatePreference.lastChecked(context), everyMinutes)
        // Не пора: копии не трогаем, проход считается успешным, ответы и избранное проверяются как обычно.
        val success =
            !ArchiveUpdatePreference.enabled(context) || !due ||
                ArchiveSynchronizer(workspace, live, external, System::currentTimeMillis).run().also { done ->
                    if (done) ArchiveUpdatePreference.markChecked(context, now)
                }
        ArchiveWorkScheduler.enqueue(context)
        success
    } catch (_: IOException) {
        false
    }
}

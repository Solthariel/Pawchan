package com.solthariel.pawchan.archive

import com.solthariel.pawchan.data.drafts.ArchiveMediaStore
import com.solthariel.pawchan.data.drafts.ArchiveZipWriter
import com.solthariel.pawchan.data.network.ArhivachApi
import com.solthariel.pawchan.data.network.ArhivachCookieJar
import com.solthariel.pawchan.domain.archive.ArchiveSynchronizer
import com.solthariel.pawchan.domain.thread.ThreadRepository
import com.solthariel.pawchan.domain.workspace.WorkspaceRepository
import com.solthariel.pawchan.infrastructure.MediaLoaders
import okhttp3.OkHttpClient
import java.io.File

internal class ArchiveServices(
    directory: File,
    private val repository: WorkspaceRepository,
    contentClient: OkHttpClient,
    threadRepository: ThreadRepository,
) {
    constructor(
        directory: File,
        repository: WorkspaceRepository,
        loaders: MediaLoaders,
    ) : this(directory, repository, loaders.contentClient, requireNotNull(loaders.threadRepository))

    val external =
        ArhivachApi(
            contentClient
                .newBuilder()
                .cookieJar(ArhivachCookieJar())
                .followRedirects(false)
                .followSslRedirects(false)
                .build(),
        )
    val synchronizer = synchronizerFor(threadRepository)
    val media =
        ArchiveMediaStore(
            File(directory, "archive-media"),
            contentClient
                .newBuilder()
                .followRedirects(false)
                .followSslRedirects(false)
                .build(),
        )
    val zip = ArchiveZipWriter(media)

    /** Синхронизатор, читающий треды из [live]: один проход проверок делит с остальными один запрос на тред. */
    fun synchronizerFor(live: ThreadRepository): ArchiveSynchronizer =
        ArchiveSynchronizer(repository, live, external, System::currentTimeMillis)
}

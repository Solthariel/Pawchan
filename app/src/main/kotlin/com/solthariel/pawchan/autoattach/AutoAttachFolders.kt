package com.solthariel.pawchan.autoattach

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** Папка внутри папки загрузок, из которой выбирают подпапки автоприкрепления. */
internal const val AUTO_FOLDER_NAME = "Автокартинки"

/** Пустой файл с таким именем Android понимает как «не показывать эту папку в галерее». */
private const val NOMEDIA_NAME = ".nomedia"
private const val MARKER_MIME = "application/octet-stream"

internal data class AutoSource(
    val file: AutoFile,
    val uri: Uri,
)

private data class Entry(
    val id: String,
    val name: String,
    val mime: String,
    val modified: Long,
) {
    val directory: Boolean get() = mime == Document.MIME_TYPE_DIR
}

/**
 * Читает только то, что лежит внутри «Автокартинок» папки загрузок: уже выданный доступ к этой папке покрывает
 * всё внутри, нового разрешения не нужно, а выйти за её пределы нельзя.
 */
internal class AutoAttachFolders(
    private val resolver: ContentResolver,
) {
    suspend fun folderNames(tree: Uri): List<String> =
        onIo(emptyList()) {
            val auto = autoFolder(tree, create = true)
            auto
                ?.let { children(tree, it) }
                .orEmpty()
                .filter { it.directory }
                .map { it.name }
                .sortedWith { a, b -> naturalCompare(a, b) }
        }

    /** Картинки прямо в выбранных паках: вложенные папки, видео и прочие файлы не берутся. */
    suspend fun sources(
        tree: Uri,
        packs: Set<String>,
    ): List<AutoSource> =
        onIo(emptyList()) {
            val auto = autoFolder(tree, create = false)
            val chosen = auto?.let { id -> children(tree, id).filter { it.directory && it.name in packs } }
            chosen.orEmpty().flatMap { packImages(tree, it) }
        }

    /** `.nomedia` в «Автокартинках» прячет паки от галереи; без него они видны в альбоме «Загрузки». */
    suspend fun hideFromGallery(
        tree: Uri,
        hide: Boolean,
    ) {
        onIo(Unit) { syncMarker(tree, hide) }
    }

    private fun syncMarker(
        tree: Uri,
        hide: Boolean,
    ) {
        val auto = autoFolder(tree, create = true)
        val marker = auto?.let { children(tree, it) }.orEmpty().firstOrNull { it.name == NOMEDIA_NAME }
        if (auto != null && hide && marker == null) createMarker(tree, auto)
        if (!hide && marker != null) DocumentsContract.deleteDocument(resolver, documentUri(tree, marker.id))
    }

    private fun packImages(
        tree: Uri,
        pack: Entry,
    ): List<AutoSource> =
        children(tree, pack.id)
            .filter { it.mime.startsWith("image/") }
            .map { AutoSource(AutoFile(it.name, it.modified, pack.name), documentUri(tree, it.id)) }

    private fun createMarker(
        tree: Uri,
        parent: String,
    ) {
        DocumentsContract.createDocument(resolver, documentUri(tree, parent), MARKER_MIME, NOMEDIA_NAME)
    }

    private fun documentUri(
        tree: Uri,
        id: String,
    ): Uri = DocumentsContract.buildDocumentUriUsingTree(tree, id)

    private fun autoFolder(
        tree: Uri,
        create: Boolean,
    ): String? {
        val root = DocumentsContract.getTreeDocumentId(tree)
        val existing = children(tree, root).firstOrNull { it.directory && it.name == AUTO_FOLDER_NAME }
        return existing?.id ?: if (create) createFolder(tree, root) else null
    }

    private fun createFolder(
        tree: Uri,
        parent: String,
    ): String? {
        val parentUri = documentUri(tree, parent)
        val created = DocumentsContract.createDocument(resolver, parentUri, Document.MIME_TYPE_DIR, AUTO_FOLDER_NAME)
        return created?.let { DocumentsContract.getDocumentId(it) }
    }

    private fun children(
        tree: Uri,
        parent: String,
    ): List<Entry> {
        val uri = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parent)
        val columns =
            arrayOf(
                Document.COLUMN_DOCUMENT_ID,
                Document.COLUMN_DISPLAY_NAME,
                Document.COLUMN_MIME_TYPE,
                Document.COLUMN_LAST_MODIFIED,
            )
        val found = mutableListOf<Entry>()
        resolver.query(uri, columns, null, null, null)?.use { cursor ->
            val id = cursor.getColumnIndexOrThrow(Document.COLUMN_DOCUMENT_ID)
            val name = cursor.getColumnIndexOrThrow(Document.COLUMN_DISPLAY_NAME)
            val mime = cursor.getColumnIndexOrThrow(Document.COLUMN_MIME_TYPE)
            val modified = cursor.getColumnIndexOrThrow(Document.COLUMN_LAST_MODIFIED)
            while (cursor.moveToNext()) {
                found +=
                    Entry(
                        id = cursor.getString(id),
                        name = cursor.getString(name).orEmpty(),
                        mime = cursor.getString(mime).orEmpty(),
                        modified = cursor.getLong(modified),
                    )
            }
        }
        return found
    }

    private suspend fun <T> onIo(
        fallback: T,
        block: () -> T,
    ): T =
        withContext(Dispatchers.IO) {
            try {
                block()
            } catch (_: SecurityException) {
                fallback
            } catch (_: IllegalArgumentException) {
                fallback
            } catch (_: UnsupportedOperationException) {
                fallback
            } catch (_: IOException) {
                fallback
            }
        }
}

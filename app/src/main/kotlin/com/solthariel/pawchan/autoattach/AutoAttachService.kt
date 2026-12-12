package com.solthariel.pawchan.autoattach

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.core.net.toUri
import com.solthariel.pawchan.PawchanApplication
import com.solthariel.pawchan.domain.model.ThreadAddress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import kotlin.random.Random

/**
 * Автоприкрепление картинок из подпапки «Автокартинок» папки загрузок. Живёт всё время работы приложения:
 * состояние в маленьком файле, папка загрузок берётся из общих настроек.
 */
internal class AutoAttachService(
    context: Context,
    private val random: (Int) -> Int = { Random.nextInt(it) },
) {
    private val store = AutoAttachStore(File(context.applicationContext.filesDir, "auto-attach.json"))
    private val folders = AutoAttachFolders(context.applicationContext.contentResolver)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val downloads = MutableStateFlow<String?>(null)
    private val packNames = MutableStateFlow<List<String>?>(null)

    private val offers = AutoAttachOffers()

    @Volatile private var lastSentAt = 0L

    val state: StateFlow<AutoAttachState> = store.state

    /** Выбранная папка загрузок: без неё автоприкреплению негде искать картинки. */
    val downloadsUri: StateFlow<String?> = downloads.asStateFlow()

    /**
     * Последний прочитанный список паков (`null`, пока не читали): окно паков и строка «Паки» в настройках
     * показывают его сразу и не прыгают при каждом входе, а [folderNames] обновляет его в фоне.
     */
    val knownPacks: StateFlow<List<String>?> = packNames.asStateFlow()

    fun useDownloads(treeUri: String?) {
        if (downloads.value != treeUri) packNames.value = null
        downloads.value = treeUri
    }

    suspend fun load(): AutoAttachState = store.ensureLoaded()

    suspend fun change(transform: (AutoAttachState) -> AutoAttachState) = store.update(transform)

    /** Паки «Автокартинок»; заодно ставит или снимает `.nomedia` по настройке. */
    suspend fun folderNames(): List<String> {
        val tree = downloads.value?.toUri()
        val names = if (tree == null) emptyList() else folders.folderNames(tree)
        packNames.value = names
        tree?.let { folders.hideFromGallery(it, store.ensureLoaded().hideFromGallery) }
        return names
    }

    suspend fun setHideFromGallery(hide: Boolean) {
        store.update { it.copy(hideFromGallery = hide) }
        downloads.value?.let { folders.hideFromGallery(it.toUri(), hide) }
    }

    /** Файл для следующего поста этого треда или `null`: не включено, папка не выбрана или она пуста. */
    suspend fun next(address: ThreadAddress): Uri? {
        val current = store.ensureLoaded()
        val packs = current.packsFor(address).takeIf { threadKey(address) in current.threads && it.isNotEmpty() }
        val folder = packs?.let { cursorKey(address, it) }
        val tree = downloads.value?.toUri()
        val sources = if (packs != null && tree != null) folders.sources(tree, packs) else emptyList()
        val cursor = folder?.let { current.cursors[it] } ?: AutoCursor()
        val pick = pickAutoFile(sources.map { it.file }, current.order, cursor, current.end, random)
        val uri = pick?.let { chosen -> sources.firstOrNull { it.file.key == chosen.file.key }?.uri }
        val key = threadKey(address)
        val offer =
            if (pick != null && folder != null && uri != null) {
                offers.offer(key, folder, pick)
            } else {
                offers.put(key, null)
                null
            }
        if (offer == null) {
            journal("nothing offered files=${sources.size} picked=${pick != null}")
            return null
        }
        val position = "order=${current.order} cursor=${cursor.lastName}"
        journal("offered file=${offer.name} $position sinceSent=${sinceSent()}ms")
        return uri
    }

    fun attached(
        address: ThreadAddress,
        names: Set<String>,
    ) {
        val dropped = offers.attached(threadKey(address), names) ?: return
        journal("offer dropped file=${dropped.name} draftFiles=${names.size}")
    }

    /** Пост ушёл: курсор очереди треда встаёт на отправленный файл, запись о треде получает свежую дату. */
    fun sent(address: ThreadAddress) {
        val started = System.nanoTime()
        lastSentAt = started
        val pending = offers.take(threadKey(address))
        if (pending == null) {
            journal("sent without offer: cursor stays")
            return
        }
        scope.launch {
            store.update { it.withSent(address, pending.pick, pending.folder, System.currentTimeMillis()) }
            journal("sent file=${pending.name} cursor saved in ${(System.nanoTime() - started) / NANOS_PER_MS}ms")
        }
    }

    private fun sinceSent(): Long = if (lastSentAt == 0L) -1L else (System.nanoTime() - lastSentAt) / NANOS_PER_MS

    /** Журнал шагов (тег `AutoAttach`, пишется и в release): имена файлов, без адресов, тредов и текста постов. */
    private fun journal(message: String) {
        Log.i(JOURNAL_TAG, message)
    }
}

private const val JOURNAL_TAG = "AutoAttach"
private const val NANOS_PER_MS = 1_000_000L

internal val LocalAutoAttach = compositionLocalOf<AutoAttachService?> { null }

/**
 * Одна служба на всё приложение (живёт в [PawchanApplication]), а не на экран: поворот и пересоздание экрана
 * не дают форме ответа держать старую службу. Адрес папки загрузок обновляется при каждой смене настроек.
 */
@Composable
internal fun rememberAutoAttach(downloadsUri: String?): AutoAttachService {
    val service = (LocalContext.current.applicationContext as PawchanApplication).autoAttach
    SideEffect { service.useDownloads(downloadsUri) }
    return service
}

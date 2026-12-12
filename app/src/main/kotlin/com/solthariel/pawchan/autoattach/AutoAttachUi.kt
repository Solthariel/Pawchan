package com.solthariel.pawchan.autoattach

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.solthariel.pawchan.composer.ComposerAutoAttach
import com.solthariel.pawchan.composer.LocalComposerAutoAttach
import com.solthariel.pawchan.core.ui.rememberCompactNotifier
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.settings.AppSettingsRepository
import com.solthariel.pawchan.settings.rememberDownloadFolderPicker
import com.solthariel.pawchan.thread.LocalThreadAutoAttach
import com.solthariel.pawchan.thread.ThreadAutoAttachAction
import kotlinx.coroutines.launch

private fun AutoAttachState.toggled(address: ThreadAddress): AutoAttachState =
    withThread(address, threadKey(address) !in threads, System.currentTimeMillis())

/** Форма ответа спрашивает файл у службы только для этого треда. */
private class ThreadComposerAutoAttach(
    private val service: AutoAttachService,
    private val address: ThreadAddress,
) : ComposerAutoAttach {
    override suspend fun next(): Uri? = service.next(address)

    override fun attached(names: Set<String>) = service.attached(address, names)
}

/** Пункты меню треда и форма ответа получают автоприкрепление этого треда; без службы всё остаётся как было. */
@Composable
internal fun ProvideThreadAutoAttach(
    address: ThreadAddress,
    settings: AppSettingsRepository?,
    content: @Composable () -> Unit,
) {
    val service = LocalAutoAttach.current
    if (service == null) content() else ProvideFromService(service, address, settings, content)
}

@Composable
private fun ProvideFromService(
    service: AutoAttachService,
    address: ThreadAddress,
    settings: AppSettingsRepository?,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val state by service.state.collectAsStateWithLifecycle()
    val downloads by service.downloadsUri.collectAsStateWithLifecycle()
    var choosing by remember(address) { mutableStateOf(false) }
    LaunchedEffect(service) { service.load() }
    val notify = rememberCompactNotifier()
    val pickDownloads =
        rememberDownloadFolderPicker({ change -> scope.launch { settings?.updateAppSettings(change) } }) { notify(it) }
    val action =
        ThreadAutoAttachAction(
            available = downloads != null,
            enabled = threadKey(address) in state.threads,
            toggle = {
                if (state.enablingWithoutPacks(address)) choosing = true
                scope.launch { service.change { it.toggled(address) } }
            },
            chooseFolder = { choosing = true },
            chooseDownloads = pickDownloads,
        )
    val composer = remember(service, address) { ThreadComposerAutoAttach(service, address) }
    CompositionLocalProvider(
        LocalThreadAutoAttach provides action,
        LocalComposerAutoAttach provides composer,
        content = content,
    )
    if (choosing) AutoAttachPacksDialog(service, address) { choosing = false }
}

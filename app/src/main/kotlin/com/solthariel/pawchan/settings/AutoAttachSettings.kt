package com.solthariel.pawchan.settings

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.solthariel.pawchan.autoattach.AUTO_FOLDER_NAME
import com.solthariel.pawchan.autoattach.AutoAttachEnd
import com.solthariel.pawchan.autoattach.AutoAttachOrder
import com.solthariel.pawchan.autoattach.AutoAttachPacksDialog
import com.solthariel.pawchan.autoattach.AutoAttachService
import com.solthariel.pawchan.autoattach.AutoAttachState
import com.solthariel.pawchan.autoattach.LocalAutoAttach
import com.solthariel.pawchan.domain.settings.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import com.solthariel.pawchan.R.string as L

/**
 * «Форма ответа и вложения → Автоприкрепление картинок»: папка загрузок, строка «Паки» (окно с тумблерами),
 * порядок, конец и галерея. Включается автоприкрепление в меню самого треда, здесь только общие правила.
 */
@Composable
internal fun autoAttachGroup(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
): SettingsGroup? {
    val service = LocalAutoAttach.current ?: return null
    val res = LocalResources.current
    val state by service.state.collectAsStateWithLifecycle()
    val downloads by service.downloadsUri.collectAsStateWithLifecycle()
    val known by service.knownPacks.collectAsStateWithLifecycle()
    // Список берётся из памяти сразу и обновляется в фоне: строка «Паки» не появляется заново при каждом входе.
    val names = known.takeIf { downloads != null }
    val scope = rememberCoroutineScope()
    LaunchedEffect(service) { service.load() }
    LaunchedEffect(service, downloads) { if (downloads != null) service.folderNames() }
    val root = SettingsItem.Custom(res.getString(L.ui_downloads_folder)) { DownloadDirectory(app, update) }
    return SettingsGroup(
        res.getString(L.ui_auto_attach_group),
        listOf(root) + packItems(res, names, service) + ruleItems(res, state, service, scope),
    )
}

/** Одна строка «Паки»: окно с тумблерами то же, что у доски в меню треда; сколько паков, столько строк в окне. */
private fun packItems(
    res: Resources,
    names: List<String>?,
    service: AutoAttachService,
): List<SettingsItem> =
    when {
        names == null -> {
            emptyList()
        }

        names.isEmpty() -> {
            listOf(SettingsItem.Action(res.getString(L.ui_auto_attach_empty, AUTO_FOLDER_NAME), null))
        }

        else -> {
            listOf(SettingsItem.Custom(res.getString(L.ui_auto_attach_packs)) { AutoAttachPacksRow(service, names) })
        }
    }

@Composable
private fun AutoAttachPacksRow(
    service: AutoAttachService,
    names: List<String>,
) {
    val res = LocalResources.current
    val state by service.state.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    SettingsRow(
        res.getString(L.ui_auto_attach_packs),
        res.getString(L.ui_auto_attach_packs_count, names.count { it in state.packs }, names.size),
        onClick = { open = true },
    )
    if (open) AutoAttachPacksDialog(service, null) { open = false }
}

private fun ruleItems(
    res: Resources,
    state: AutoAttachState,
    service: AutoAttachService,
    scope: CoroutineScope,
): List<SettingsItem> =
    listOf(
        SettingsItem.Choice(
            res.getString(L.ui_auto_attach_order),
            listOf(
                res.getString(L.ui_auto_attach_by_date),
                res.getString(L.ui_auto_attach_by_name),
                res.getString(L.ui_auto_attach_shuffle),
            ),
            state.order.ordinal,
            hint = res.getString(L.ui_auto_attach_order_hint),
        ) { index -> scope.launch { service.change { it.copy(order = AutoAttachOrder.entries[index]) } } },
        SettingsItem.Choice(
            res.getString(L.ui_auto_attach_end),
            listOf(res.getString(L.ui_auto_attach_restart), res.getString(L.ui_auto_attach_stop)),
            state.end.ordinal,
        ) { index -> scope.launch { service.change { it.copy(end = AutoAttachEnd.entries[index]) } } },
        SettingsItem.Toggle(
            res.getString(L.ui_auto_attach_hide_gallery),
            res.getString(L.ui_auto_attach_hide_gallery_hint, AUTO_FOLDER_NAME),
            state.hideFromGallery,
        ) { on -> scope.launch { service.setHideFromGallery(on) } },
    )

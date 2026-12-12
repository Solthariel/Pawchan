package com.solthariel.pawchan.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.solthariel.pawchan.core.ui.TransientNotice
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.DownloadNaming
import com.solthariel.pawchan.domain.settings.ImagePreload
import com.solthariel.pawchan.R.string as L

@Composable
internal fun downloadGroups(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
): List<SettingsGroup> {
    val res = LocalResources.current

    val value = app.behavior.client
    return listOf(
        SettingsGroup(
            res.getString(L.ui_downloading_and_preloading),
            listOf(
                SettingsItem.Choice(
                    res.getString(L.ui_preload_images),
                    listOf(
                        res.getString(L.ui_disabled),
                        res.getString(L.ui_wi_fi_only),
                        res.getString(L.ui_any_network),
                    ),
                    value.media.images.preload.ordinal,
                ) { index ->
                    update { current ->
                        current.withClient { client ->
                            val images = client.media.images.copy(preload = ImagePreload.entries[index])
                            client.copy(media = client.media.copy(images = images))
                        }
                    }
                },
                SettingsItem.Choice(
                    res.getString(L.ui_downloaded_filename),
                    listOf(res.getString(L.ui_original), res.getString(L.ui_with_board_thread_and_post)),
                    value.downloads.naming.ordinal,
                ) { index ->
                    update { current ->
                        current.withClient { client ->
                            client.copy(downloads = client.downloads.copy(naming = DownloadNaming.entries[index]))
                        }
                    }
                },
                SettingsItem.Custom(res.getString(L.ui_downloads_folder)) { DownloadDirectory(app, update) },
            ),
        ),
    )
}

/** Системный выбор папки загрузок: берёт постоянный доступ и сохраняет адрес, ошибку отдаёт наружу. */
@Composable
internal fun rememberDownloadFolderPicker(
    update: ((AppSettings) -> AppSettings) -> Unit,
    onError: (String) -> Unit,
): () -> Unit {
    val res = LocalResources.current
    val context = LocalContext.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri != null) {
                try {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                    )
                    update { current ->
                        current.withClient { it.copy(downloads = it.downloads.copy(treeUri = uri.toString())) }
                    }
                } catch (_: SecurityException) {
                    onError(res.getString(L.ui_failed_to_save_folder_access))
                }
            }
        }
    return { launcher.launch(null) }
}

@Composable
internal fun DownloadDirectory(
    app: AppSettings,
    update: ((AppSettings) -> AppSettings) -> Unit,
) {
    val res = LocalResources.current

    var error by remember { mutableStateOf<String?>(null) }
    val pick = rememberDownloadFolderPicker(update) { error = it }
    SettingsItemRow(
        SettingsItem.Action(
            if (app.behavior.client.downloads.treeUri ==
                null
            ) {
                res.getString(L.ui_choose_downloads_folder)
            } else {
                res.getString(L.ui_downloads_folder)
            },
            app.behavior.client.downloads.treeUri
                ?.let(::downloadDirectoryLabel) ?: res.getString(L.ui_not_selected),
            onClick = {
                error = null
                pick()
            },
        ),
    )
    TransientNotice(error, onDismiss = { error = null })
}

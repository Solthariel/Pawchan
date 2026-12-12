package com.solthariel.pawchan.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.solthariel.pawchan.PawchanApplication
import com.solthariel.pawchan.archive.ArchiveController
import com.solthariel.pawchan.archive.ArchiveUpdatePreference
import com.solthariel.pawchan.archive.BindArchiveNotices
import com.solthariel.pawchan.autoattach.LocalAutoAttach
import com.solthariel.pawchan.autoattach.rememberAutoAttach
import com.solthariel.pawchan.boards.ForumLayout
import com.solthariel.pawchan.boards.LocalForumLayout
import com.solthariel.pawchan.boards.LocalForumSwipe
import com.solthariel.pawchan.composer.ComposerDraftNotices
import com.solthariel.pawchan.composer.LocalComposerPreferences
import com.solthariel.pawchan.core.ui.AppNoticeHost
import com.solthariel.pawchan.core.ui.LocalAutoOpenKeyboard
import com.solthariel.pawchan.core.ui.LocalBoardAutoOpenKeyboard
import com.solthariel.pawchan.core.ui.LocalComposerAutoOpenKeyboard
import com.solthariel.pawchan.core.ui.LocalPostDisplayPreferences
import com.solthariel.pawchan.core.ui.LocalTopBarTransparency
import com.solthariel.pawchan.data.preferences.DataStoreSettingsRepository
import com.solthariel.pawchan.diagnostics.CrashReportsNotice
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.NavigationPreferences
import com.solthariel.pawchan.infrastructure.AppNetworkStack
import com.solthariel.pawchan.infrastructure.AppNetworkViewModel
import com.solthariel.pawchan.infrastructure.AppPreferencesViewModel
import com.solthariel.pawchan.infrastructure.AppStorageViewModel
import com.solthariel.pawchan.infrastructure.LocalProxyCatalog
import com.solthariel.pawchan.infrastructure.LocalProxyRuntime
import com.solthariel.pawchan.infrastructure.MediaLoaders
import com.solthariel.pawchan.infrastructure.media.MediaPresentationHost
import com.solthariel.pawchan.media.LocalMediaPreferences
import com.solthariel.pawchan.media.thumbnail.LocalThumbnailLoader
import com.solthariel.pawchan.media.video.LocalMediaVideoRuntime
import com.solthariel.pawchan.navigation.chrome.LocalBottomBarOrder
import com.solthariel.pawchan.navigation.chrome.LocalBottomBarTransparency
import com.solthariel.pawchan.settings.SettingsViewModel
import com.solthariel.pawchan.threads.LocalThreadsLayout
import com.solthariel.pawchan.ui.PawchanTheme
import com.solthariel.pawchan.watch.ThreadWatchScheduler
import com.solthariel.pawchan.workspace.BindUsageTime
import com.solthariel.pawchan.workspace.BindWorkspaceLifecycle
import com.solthariel.pawchan.workspace.LocalWorkspace
import com.solthariel.pawchan.workspace.WorkspaceBinding
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import com.solthariel.pawchan.R.string as L

@Composable
internal fun PawchanApp() {
    val res = LocalResources.current

    val context = LocalContext.current
    val preferenceOwner: AppPreferencesViewModel =
        viewModel(
            factory =
                AppPreferencesViewModel
                    .factory(context),
        )
    val settings: SettingsViewModel =
        viewModel(
            factory = SettingsViewModel.factory(preferenceOwner.settings, preferenceOwner.settings),
        )
    val loaded by settings.loaded.collectAsStateWithLifecycle()
    val proxyLoad by produceState<ProxyStartup>(ProxyStartup.Loading, preferenceOwner.settings) {
        value =
            try {
                ProxyStartup.Ready(
                    preferenceOwner.settings.proxyPreferences.preferences
                        .first(),
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                ProxyStartup.Failed
            }
    }
    when (val state = proxyLoad) {
        ProxyStartup.Loading -> {}

        ProxyStartup.Failed -> {
            Text(res.getString(L.ui_failed_to_read_proxy_settings))
        }

        is ProxyStartup.Ready -> {
            loaded?.let { initial ->
                LoadedPawchanApp(settings, preferenceOwner.settings, initial, state.preferences)
            }
        }
    }
}

private sealed interface ProxyStartup {
    data object Loading : ProxyStartup

    data object Failed : ProxyStartup

    data class Ready(
        val preferences: com.solthariel.pawchan.domain.proxy.ProxyPreferences,
    ) : ProxyStartup
}

@Composable
private fun LoadedPawchanApp(
    settings: SettingsViewModel,
    repository: DataStoreSettingsRepository,
    initial: AppSettings,
    initialProxies: com.solthariel.pawchan.domain.proxy.ProxyPreferences,
) {
    val context = LocalContext.current
    val network: AppNetworkViewModel =
        viewModel(
            factory =
                AppNetworkViewModel.factory(
                    context,
                    repository,
                    initialProxies,
                    initial.behavior.client.storage.cacheMb,
                    initial.behavior.client.mirror,
                ),
        )
    val storage: AppStorageViewModel =
        viewModel(
            factory = AppStorageViewModel.factory(context, repository),
        )
    val dependencies = rememberAppDependencies(network, storage)
    val archives = remember(storage, dependencies) { storage.archives(dependencies.mediaLoaders) }
    val loadedSettings by settings.loaded.collectAsStateWithLifecycle()
    val appSettings = loadedSettings ?: AppSettings()
    BindAppSettingsEffects(appSettings, archives, dependencies.mediaLoaders, network.stack)
    androidx.compose.runtime.SideEffect {
        storage.workspace.readingPreferences =
            appSettings.behavior.client.reading
    }
    BindWorkspaceLifecycle(storage.workspace)
    BindDeadTabSweep(storage, loadedSettings?.let { it.behavior.client.reading.resume.autoCloseTabs })
    BindUsageTime(storage.workspace)
    BindArchiveNotices(archives)

    CompositionLocalProvider(
        LocalProxyRuntime provides network.proxies,
        LocalProxyCatalog provides network.proxyCatalog,
    ) {
        com.solthariel.pawchan.infrastructure.MirrorSessionHost(network.stack) {
            AppSessionSurface(appSettings, storage, dependencies, archives, settings, network.stack.github)
        }
    }
}

/** Прозрачность панелей, порядок кнопок, клавиатура и свайп форума из настроек для всех экранов. */
@Composable
private fun ProvideNavigationChrome(
    navigation: NavigationPreferences,
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalTopBarTransparency provides navigation.topBarTransparencyPercent,
        LocalBottomBarTransparency provides navigation.bottomBarTransparencyPercent,
        LocalBottomBarOrder provides navigation.bottomBarOrder,
        LocalThreadsLayout provides navigation.layout,
        LocalAutoOpenKeyboard provides navigation.keyboard.search,
        LocalBoardAutoOpenKeyboard provides navigation.keyboard.board,
        LocalComposerAutoOpenKeyboard provides navigation.keyboard.composer,
        LocalForumSwipe provides navigation.forumSwipe,
        LocalForumLayout provides ForumLayout(navigation.layout.forums, navigation.layout.hiddenForums),
        content = content,
    )
}

@Composable
private fun AppSessionSurface(
    appSettings: AppSettings,
    storage: AppStorageViewModel,
    dependencies: AppDependencies,
    archives: ArchiveController,
    settings: SettingsViewModel,
    github: com.solthariel.pawchan.infrastructure.GithubNetwork,
) {
    val theme by settings.theme.collectAsStateWithLifecycle()
    val home by settings.homeBoard.collectAsStateWithLifecycle()
    val workspaceReady by storage.workspace.shown.collectAsStateWithLifecycle()
    val colors by settings.themeColors.collectAsStateWithLifecycle()
    val autoAttach = rememberAutoAttach(appSettings.behavior.client.downloads.treeUri)
    com.solthariel.pawchan.core.ui.ModalLayerHost {
        PawchanTheme(preference = theme, colors = colors, typography = appSettings.behavior.client.reading.typography) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
            ) {
                AppNoticeHost {
                    if (workspaceReady) {
                        home?.let { loaded ->
                            CompositionLocalProvider(
                                com.solthariel.pawchan.infrastructure.LocalGithubNetwork provides github,
                                LocalPostDisplayPreferences provides rememberPhonePostDisplay(appSettings),
                                LocalComposerPreferences provides appSettings.behavior.client.composer,
                                LocalAutoAttach provides autoAttach,
                                LocalMediaPreferences provides appSettings.behavior.client.media,
                                LocalMediaVideoRuntime provides
                                    (LocalContext.current.applicationContext as PawchanApplication)
                                        .mediaVideoRuntime,
                                com.solthariel.pawchan.media.LocalMediaViewEvents provides
                                    remember(storage.workspace) { mediaViewEvents(storage.workspace) },
                                LocalWorkspace provides
                                    WorkspaceBinding(
                                        storage.workspace,
                                        dependencies.mediaLoaders,
                                        {},
                                        storage.library,
                                        archives,
                                        storage.settings,
                                        dependencies.repositories.boards.sources,
                                    ),
                                LocalThumbnailLoader provides dependencies.mediaLoaders.thumbnailLoader,
                            ) {
                                ProvideNavigationChrome(appSettings.behavior.client.reading.navigation) {
                                    MediaPresentationHost {
                                        PawchanNavHost(dependencies, settings, loaded.board ?: defaultBoardAddress())
                                    }
                                }
                            }
                        }
                    }
                    ComposerDraftNotices(storage.drafts)
                    CrashReportsNotice()
                }
            }
        }
    }
}

/** Настройки долгоживущих сервисов: видео и обновление копий. */
@Composable
private fun BindAppSettingsEffects(
    appSettings: AppSettings,
    archives: ArchiveController,
    loaders: MediaLoaders,
    stack: AppNetworkStack,
) {
    LaunchedEffect(stack, appSettings.behavior.client.connection) {
        stack.mirror.recovery?.configure(appSettings.behavior.client.connection)
    }
    val context = LocalContext.current
    androidx.compose.runtime.SideEffect {
        stack.clearCacheOnExit = appSettings.behavior.client.media.clearCacheOnExit
        loaders.mediaDownloadQueue.preferences = appSettings.behavior.client.downloads
    }
    LaunchedEffect(
        appSettings.behavior.videoStartMuted,
    ) {
        (context.applicationContext as PawchanApplication)
            .mediaVideoRuntime
            .setStartMuted(appSettings.behavior.videoStartMuted)
    }
    LaunchedEffect(archives, appSettings.behavior.updateSavedCopies) {
        archives.updatesEnabled = appSettings.behavior.updateSavedCopies
        ArchiveUpdatePreference.set(context, appSettings.behavior.updateSavedCopies)
    }
    LaunchedEffect(appSettings.behavior.client.automation, appSettings.behavior.updateSavedCopies) {
        ThreadWatchScheduler.schedule(context, appSettings)
    }
}

private fun mediaViewEvents(workspace: com.solthariel.pawchan.workspace.WorkspaceController) =
    com.solthariel.pawchan.media.MediaViewEvents { attachment ->
        workspace.recordUsage(
            if (attachment.viewer == com.solthariel.pawchan.media.AttachmentViewer.VIDEO) {
                com.solthariel.pawchan.domain.statistics.UsageMetric.VIDEOS_OPENED
            } else {
                com.solthariel.pawchan.domain.statistics.UsageMetric.IMAGES_OPENED
            },
            identity =
                com.solthariel.pawchan.domain.statistics
                    .usageMediaIdentity(attachment.originalUrl),
        )
    }

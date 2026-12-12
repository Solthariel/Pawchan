package com.solthariel.pawchan.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.solthariel.pawchan.boards.ARCHIVE_SOURCE_ID
import com.solthariel.pawchan.boards.BoardSourcePicker
import com.solthariel.pawchan.boards.BoardSwipeDirection
import com.solthariel.pawchan.boards.BoardsAddressBindings
import com.solthariel.pawchan.boards.BoardsAddressTarget
import com.solthariel.pawchan.boards.BoardsListUi
import com.solthariel.pawchan.boards.BoardsNavigation
import com.solthariel.pawchan.boards.BoardsPresentationCache
import com.solthariel.pawchan.boards.BoardsScreen
import com.solthariel.pawchan.boards.BoardsViewModel
import com.solthariel.pawchan.boards.ForumLayout
import com.solthariel.pawchan.boards.LocalForumLayout
import com.solthariel.pawchan.boards.adjacentBoardSourceTab
import com.solthariel.pawchan.boards.forumSwipeGesture
import com.solthariel.pawchan.boards.visibleForums
import com.solthariel.pawchan.catalog.BoardsActions
import com.solthariel.pawchan.domain.boards.BoardDirectoryRepository
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.infrastructure.sites.ForumBoardSource
import com.solthariel.pawchan.infrastructure.sites.ForumWebLink
import com.solthariel.pawchan.infrastructure.sites.LocalForumMirror
import com.solthariel.pawchan.infrastructure.sites.appForumWebLinks
import com.solthariel.pawchan.infrastructure.thread.AppPostLinkResolver
import com.solthariel.pawchan.navigation.chrome.AppBottomActions
import com.solthariel.pawchan.navigation.chrome.AppBottomDestination
import com.solthariel.pawchan.navigation.chrome.AppNavigationWorkspace
import com.solthariel.pawchan.settings.ForumsDialog
import com.solthariel.pawchan.settings.withForums
import com.solthariel.pawchan.workspace.LocalWorkspace
import com.solthariel.pawchan.workspace.openThread
import kotlinx.coroutines.launch
import com.solthariel.pawchan.R.string as L

@Composable
internal fun BoardsRoute(
    dependencies: AppDependencies,
    onBoardSelected: (BoardAddress) -> Unit,
    bottomActions: AppBottomActions,
    currentBoard: () -> BoardAddress? = { null },
    owner: androidx.lifecycle.ViewModelStoreOwner,
    boardLists: MutableMap<String, BoardsListUi>,
) {
    val forumLayout = LocalForumLayout.current
    val allSources = dependencies.repositories.boards.sources
    val sources = allSources.visibleForums(forumLayout)
    var forumsOpen by rememberSaveable { mutableStateOf(false) }
    val presentationCache = remember(boardLists) { BoardsPresentationCache(boardLists) }
    val screenStates = rememberSaveableStateHolder()
    val sharedSelection = LocalSelectedForum.current
    var localSelection by rememberSaveable {
        mutableStateOf(currentBoard()?.site?.value ?: sources.firstOrNull()?.site?.value)
    }
    val selected = sharedSelection?.value ?: localSelection
    val archiveSelected = selected == ARCHIVE_SOURCE_ID
    val source = sources.firstOrNull { it.site.value == selected } ?: sources.firstOrNull()
    val site = source?.site ?: defaultBoardAddress().site
    val directory = source?.directory ?: dependencies.boardDirectoryRepository
    val model = rememberBoardsModel(directory, dependencies, site.value, owner)
    val address = rememberBoardsAddress(site, currentBoard, onBoardSelected)
    val selectSource: (String) -> Unit = { target ->
        localSelection = target
        sharedSelection?.value = target
    }
    val onForumSwipe: (BoardSwipeDirection) -> Unit = { direction ->
        selected?.let { current ->
            adjacentBoardSourceTab(current, sources, direction)?.let(selectSource)
        }
    }
    AppNavigationWorkspace(
        actions = if (archiveSelected) bottomActions.copy(onWriteClick = null) else bottomActions,
        selected = AppBottomDestination.BOARDS,
        floatingTop = true,
    ) {
        val picker = boardSourcePicker(sources, site, archiveSelected) { selectSource(it.value) }
        if (archiveSelected) {
            ArchiveDirectoryPlaceholder(picker, bottomActions.onCatalogClick, onForumSwipe)
        } else {
            key(site.value) {
                screenStates.SaveableStateProvider(site.value) {
                    val state by model.state.collectAsStateWithLifecycle()
                    BoardsScreen(
                        state = state,
                        navigation =
                            BoardsNavigation(
                                onBoardSelected,
                                bottomActions.onCatalogClick,
                                onForumSwipe,
                                onForums = { forumsOpen = true },
                            ),
                        actions = BoardsActions(model::setFavorite, model::setCategoryExpanded, model::refresh),
                        address = address,
                        presentationCache = presentationCache,
                        sourcePicker = picker,
                    )
                }
            }
        }
    }
    if (forumsOpen) ForumsDialogHost(dependencies, forumLayout) { forumsOpen = false }
}

@Composable
private fun ForumsDialogHost(
    dependencies: AppDependencies,
    layout: ForumLayout,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    ForumsDialog(
        dependencies.repositories.boards.sources,
        layout,
        onConfirm = { chosen ->
            scope.launch { dependencies.appSettings?.updateAppSettings { it.withForums(chosen) } }
        },
        onDismiss = onDismiss,
    )
}

private fun boardSourcePicker(
    sources: List<ForumBoardSource>,
    site: SiteId,
    archiveSelected: Boolean,
    onSelect: (SiteId) -> Unit,
): @Composable (Modifier) -> Unit =
    { modifier ->
        BoardSourcePicker(sources, site, modifier, archiveSelected, onSelect)
    }

@Composable
private fun ArchiveDirectoryPlaceholder(
    picker: @Composable (Modifier) -> Unit,
    onBack: () -> Unit,
    onForumSwipe: (BoardSwipeDirection) -> Unit,
) {
    val res = LocalResources.current

    com.solthariel.pawchan.core.ui.FloatingTopChrome(toolbar = {
        com.solthariel.pawchan.settings.SettingsPageToolbar(
            title = res.getString(L.ui_archiver),
            back = onBack,
            actions = {},
        )
        com.solthariel.pawchan.boards
            .BoardsSourceFilterRow(sourcePicker = picker)
    }) {
        Box(Modifier.fillMaxSize().forumSwipeGesture(onForumSwipe))
    }
}

@Composable
internal fun rememberBoardsModel(
    directory: BoardDirectoryRepository,
    dependencies: AppDependencies,
    site: String,
    owner: androidx.lifecycle.ViewModelStoreOwner,
): BoardsViewModel {
    val factory =
        remember(directory, dependencies) {
            BoardsViewModel.factory(
                directory,
                dependencies.boardPreferencesRepository,
                dependencies.postingAccessRepository,
            )
        }
    return viewModel(viewModelStoreOwner = owner, key = "boards:$site", factory = factory)
}

@Composable
private fun rememberBoardsAddress(
    site: com.solthariel.pawchan.domain.model.SiteId,
    currentBoard: () -> BoardAddress?,
    onBoardSelected: (BoardAddress) -> Unit,
): BoardsAddressBindings {
    val mirror = LocalForumMirror.current
    val workspace = LocalWorkspace.current
    val links = remember(mirror) { AppPostLinkResolver(appForumWebLinks(mirror)) }
    return BoardsAddressBindings(
        site = site,
        resolve = { input ->
            val context =
                currentBoard()?.takeIf { it.site == site }
                    ?: BoardAddress(site, defaultBoardAddress().board)
            links.addressInput(input, context)?.toBoardsTarget()
        },
        open = { target ->
            when (target) {
                is BoardsAddressTarget.Board -> onBoardSelected(target.board)
                is BoardsAddressTarget.Thread -> workspace?.openThread(target.address, target.postId)
            }
        },
    )
}

private fun ForumWebLink.toBoardsTarget(): BoardsAddressTarget? =
    when (this) {
        is ForumWebLink.Board -> {
            BoardsAddressTarget.Board(board)
        }

        is ForumWebLink.Thread -> {
            BoardsAddressTarget.Thread(thread, postId)
        }

        is ForumWebLink.Media -> {
            null
        }
    }

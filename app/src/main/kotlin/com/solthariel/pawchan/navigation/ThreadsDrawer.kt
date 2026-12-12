package com.solthariel.pawchan.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModelStoreOwner
import androidx.navigation.NavHostController
import com.solthariel.pawchan.core.ui.ModalWindow
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.navigation.chrome.AppBottomActions
import com.solthariel.pawchan.threads.LocalThreadsPanel
import com.solthariel.pawchan.threads.ThreadsPanel
import com.solthariel.pawchan.workspace.LocalWorkspace

/** Те же списки и действия, что на полном экране, но поверх текущего маршрута. */
@Composable
internal fun ThreadsDrawer(
    dependencies: AppDependencies,
    navController: NavHostController,
    bottomActions: AppBottomActions,
    owner: ViewModelStoreOwner,
    currentThread: () -> ThreadAddress?,
    onClose: () -> Unit,
) {
    val workspace = LocalWorkspace.current
    val backgroundInteraction = remember { MutableInteractionSource() }
    val panelInteraction = remember { MutableInteractionSource() }
    val openRoute: (String) -> Unit = { route ->
        onClose()
        navController.navigate(route) { launchSingleTop = true }
    }
    ModalWindow(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize().clickable(backgroundInteraction, indication = null, onClick = onClose),
            contentAlignment = Alignment.CenterStart,
        ) {
            Surface(
                modifier =
                    Modifier
                        .fillMaxWidth(PANEL_WIDTH)
                        .fillMaxHeight()
                        .testTag("threads-panel")
                        .clickable(panelInteraction, indication = null, onClick = {}),
                color = MaterialTheme.colorScheme.background,
            ) {
                CompositionLocalProvider(
                    LocalThreadsPanel provides
                        ThreadsPanel {
                            onClose()
                            navController.navigateTab(AppRoute.LIBRARY)
                        },
                    LocalWorkspace provides
                        workspace?.copy(navigate = { address ->
                            onClose()
                            // Запрошенный пост в уже открытом треде: экран встаёт на него, как при входящей ссылке.
                            val requested = workspace.controller.requestedPost?.address == address
                            navController.navigateThread(address, reopen = requested)
                        }),
                ) {
                    Box(Modifier.fillMaxSize().systemBarsPadding()) {
                        ThreadsRoute(
                            dependencies = dependencies,
                            navigation =
                                ThreadsNavigation(
                                    onHistory = { openRoute(AppRoute.HISTORY) },
                                    onCopies = { openRoute(AppRoute.COPIES) },
                                    onDownloads = { openRoute(AppRoute.DOWNLOADS) },
                                    currentThread = currentThread,
                                    onBack = onClose,
                                ),
                            bottomActions = bottomActions,
                            owner = owner,
                        )
                    }
                }
            }
        }
    }
}

private const val PANEL_WIDTH = 0.85f

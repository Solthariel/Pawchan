package com.solthariel.pawchan.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.solthariel.pawchan.core.ui.LocalBottomOverlayInset
import com.solthariel.pawchan.core.ui.LocalTopOverlayInset
import com.solthariel.pawchan.core.ui.modelLabel
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.statistics.UsageMetric
import com.solthariel.pawchan.domain.statistics.UsageStatisticsRepository
import com.solthariel.pawchan.domain.statistics.usageLabel
import com.solthariel.pawchan.domain.statistics.usageValueText
import com.solthariel.pawchan.navigation.chrome.AppBottomActions
import com.solthariel.pawchan.navigation.chrome.AppBottomDestination
import com.solthariel.pawchan.navigation.chrome.AppNavigationWorkspace
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import java.time.LocalDate
import com.solthariel.pawchan.R.string as L

@Composable
internal fun UsageStatisticsScreen(
    stats: UsageStatisticsRepository?,
    onBack: () -> Unit,
    bottomActions: AppBottomActions,
) {
    val res = LocalResources.current

    val repository =
        com.solthariel.pawchan.workspace.LocalWorkspace.current
            ?.appSettings
    val defaults = AppSettings()
    val app by (repository?.appSettings ?: flowOf(defaults)).collectAsStateWithLifecycle(defaults)
    val days by (stats?.days ?: flowOf(emptyList())).collectAsStateWithLifecycle(emptyList())
    val available by (stats?.available ?: flowOf(false)).collectAsStateWithLifecycle(stats != null)
    val pager =
        androidx.compose.foundation.pager
            .rememberPagerState(pageCount = { 3 })
    var writeFailed by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val today = LocalDate.now()
    AppNavigationWorkspace(bottomActions, AppBottomDestination.SETTINGS, floatingTop = true) {
        com.solthariel.pawchan.core.ui.FloatingTopChrome(toolbar = {
            SettingsPageToolbar(res.getString(L.ui_statistics), onBack) {
                UsageStatisticsMenu(
                    app.postCountEnabled,
                    days.takeIf { available },
                    { enabled ->
                        scope.launch {
                            val result =
                                repository?.updateAppSettings { current ->
                                    current.copy(behavior = current.behavior.copy(postCountEnabled = enabled))
                                }
                            writeFailed = result !is com.solthariel.pawchan.domain.model.DomainOutcome.Success<*>
                        }
                    },
                ) { confirm = true }
            }
            UsagePeriodOptions(pager.currentPage) { selected ->
                scope.launch { pager.animateScrollToPage(selected) }
            }
        }) {
            if (available) {
                UsageStatisticsPager(pager, days, today)
            } else {
                Text(
                    res.getString(L.ui_failed_to_read_or_save),
                    Modifier.padding(top = LocalTopOverlayInset.current).padding(20.dp),
                )
            }
        }
    }
    if (writeFailed) CacheNotice(res.getString(L.ui_failed_to_save_postcount_setting)) { writeFailed = false }
    if (confirm) {
        UsageResetDialog({ confirm = false }) {
            confirm = false
            scope.launch { stats?.reset() }
        }
    }
}

/** Та же карточка строк «название — значение», что и в «Версиях компонентов». */
@Composable
internal fun UsageStatisticsList(
    values: Map<UsageMetric, Long>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .padding(top = LocalTopOverlayInset.current + 12.dp, bottom = LocalBottomOverlayInset.current + 12.dp),
    ) {
        SettingsValueCard(
            UsageMetric.entries.map { modelLabel(it.usageLabel()) to modelLabel(usageValueText(it, values[it] ?: 0L)) },
        )
    }
}

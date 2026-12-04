package com.solthariel.pawchan.workspace

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.LifecycleStartEffect
import com.solthariel.pawchan.domain.statistics.UsageMetric
import com.solthariel.pawchan.domain.statistics.UsageTimeTracker
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** «Время в приложении»: идёт, пока приложение на экране; сохраняется раз в минуту и при уходе с экрана. */
@Composable
internal fun BindUsageTime(controller: WorkspaceController) {
    val scope = rememberCoroutineScope()
    val tracker =
        remember(controller) {
            UsageTimeTracker(
                session = System.currentTimeMillis().toString(),
                now = SystemClock::elapsedRealtime,
                day = { LocalDate.now().toEpochDay() },
            ) { seconds, identity -> controller.recordUsage(UsageMetric.TIME_IN_APP, seconds, identity) }
        }
    LifecycleStartEffect(tracker) {
        tracker.started()
        val saving =
            scope.launch {
                while (true) {
                    delay(USAGE_TIME_SAVE_MILLIS)
                    tracker.flush()
                }
            }
        onStopOrDispose {
            saving.cancel()
            tracker.stopped()
        }
    }
}

private const val USAGE_TIME_SAVE_MILLIS = 60_000L

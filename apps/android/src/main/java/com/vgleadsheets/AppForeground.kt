package com.vgleadsheets

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.vgleadsheets.offline.AppForegroundSignal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Whether the app's UI is on screen, from the Activities' own lifecycle: [isForeground] while at
 * least one Activity is started. Leaving counts only after [LEAVE_GRACE_MS], so the quick stop and
 * start of a recreated Activity (e.g. an explicit `recreate()` or a configuration change `allKnown`
 * doesn't cover) is not a trip to the background. [onFirstActivityCreated] runs once, when the
 * process first creates an Activity; a process started for background work (WorkManager, a
 * broadcast) never does.
 */
class AppForeground(private val onFirstActivityCreated: () -> Unit) :
    Application.ActivityLifecycleCallbacks,
    AppForegroundSignal {
    private val startedActivities = MutableStateFlow(0)
    private val created = AtomicBoolean(false)

    @OptIn(ExperimentalCoroutinesApi::class)
    override val isForeground: Flow<Boolean> = startedActivities
        .map { it > 0 }
        .distinctUntilChanged()
        .transformLatest { shown ->
            if (!shown) delay(LEAVE_GRACE_MS)
            emit(shown)
        }
        .distinctUntilChanged()

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
        if (created.compareAndSet(false, true)) onFirstActivityCreated()
    }

    override fun onActivityStarted(activity: Activity) = startedActivities.update { it + 1 }

    override fun onActivityStopped(activity: Activity) = startedActivities.update { (it - 1).coerceAtLeast(0) }

    override fun onActivityResumed(activity: Activity) = Unit

    override fun onActivityPaused(activity: Activity) = Unit

    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit

    override fun onActivityDestroyed(activity: Activity) = Unit

    private companion object {
        const val LEAVE_GRACE_MS = 700L
    }
}

package com.vgleadsheets.wakelocks

import android.app.Activity
import android.view.WindowManager
import com.vgleadsheets.strings.VglsStringId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.ui.StringProvider
import kotlin.time.DurationUnit
import kotlin.time.toDuration

class WakeLockManagerImpl(
    private val eventDispatcher: EventDispatcher,
    private val coroutineScope: CoroutineScope,
    private val dispatchers: SageDispatchers,
    private val stringProvider: StringProvider,
) : WakeLockManager,
    ActionSink {
    private var screenOnTimerJob: Job? = null

    /** The token of the screen holding the lock, kept for the snackbar action until it releases. */
    private var activeOwner: Any? = null
    private var timerGeneration = 0
    private var isLocked = false

    /**
     * The current foreground Activity, set by `RemasteredActivity` via `ActivityGraph.bindActivity`.
     * Was a constructor-injected `Activity` under Hilt's activity scope; now nullable + app-scoped
     * because the Metro graph is single-scope (AppScope) with no activity component.
     */
    private var boundActivity: Activity? = null

    fun bindActivity(activity: Activity?) {
        boundActivity = activity
    }

    override fun keepScreenOn(owner: Any) {
        coroutineScope.launch(dispatchers.main) {
            startTimer(owner)
        }
    }

    override fun allowScreenOff(owner: Any) {
        coroutineScope.launch(dispatchers.main) {
            release(owner)
        }
    }

    override fun sendAction(action: SageAction) {
        if (action == SageAction.KeepScreenOnSnackCtaClicked) {
            coroutineScope.launch(dispatchers.main) {
                activeOwner?.let(::startTimer)
            }
        }
    }

    /**
     * On main: [owner] becomes the screen's keeper and the timer starts again. The owner check and
     * every change happen together on main, in the order the calls arrived, so keep and release from
     * different threads cannot cross.
     */
    private fun startTimer(owner: Any) {
        activeOwner = owner
        cancelTimer()
        isLocked = true
        val generation = timerGeneration
        eventDispatcher.sendEvent(SageEvent.ScreenOnTimerStarted)
        boundActivity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // The timer counts on computation; expiry hops back to main to check the generation and change
        // the lock together.
        screenOnTimerJob = coroutineScope.launch(dispatchers.computation) {
            delay(DURATION_SCREEN_ON)
            withContext(dispatchers.main) {
                if (isLocked && generation == timerGeneration) {
                    expire()
                }
            }
        }
    }

    private fun release(owner: Any) {
        if (activeOwner !== owner) return
        activeOwner = null
        if (!isLocked) return
        isLocked = false
        cancelTimer()
        boundActivity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        eventDispatcher.sendEvent(
            SageEvent.ScreenOnTimerEnded(
                reason = "Disabled"
            )
        )
    }

    private fun expire() {
        isLocked = false
        screenOnTimerJob = null
        boundActivity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        eventDispatcher.sendEvent(
            SageEvent.ScreenOnTimerEnded(
                reason = "Expired"
            )
        )
        showScreenOffSnackbar()
    }

    private fun cancelTimer() {
        timerGeneration++
        screenOnTimerJob?.cancel()
        screenOnTimerJob = null
    }

    private fun showScreenOffSnackbar() {
        val actionDetails = SageEvent.ShowSnackbar.SnackbarActionDetails(
            actionSink = this@WakeLockManagerImpl,
            clickAction = SageAction.KeepScreenOnSnackCtaClicked,
            clickActionLabel = stringProvider.getString(VglsStringId.SNACKBAR_CTA_SCREEN_OFF)
        )

        eventDispatcher.sendEvent(
            SageEvent.ShowSnackbar(
                message = stringProvider.getString(VglsStringId.SNACKBAR_SCREEN_OFF),
                withDismissAction = false,
                actionDetails = actionDetails,
                "WakeLockManagerImpl"
            )
        )
    }

    companion object {
        val DURATION_SCREEN_ON = 10.toDuration(DurationUnit.MINUTES)
    }
}

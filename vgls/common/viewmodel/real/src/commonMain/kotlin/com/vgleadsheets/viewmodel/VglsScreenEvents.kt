package com.vgleadsheets.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.logging.Hatchet

/**
 * The app-wide event-bus bridge shared by VGLS screen ViewModels, including settings screens that
 * extend SAGE's `SageSettingsViewModel` instead of [com.vgleadsheets.viewmodel.list.VglsListViewModel].
 *
 * It forwards SAGE's one-shot `uiEvents` to [EventDispatcher], registers [sink] as an event sink
 * while the screen is resumed (emitting [SageEvent.ShowUiChrome] on each foreground entry), maps
 * `DeviceBack` to [SageEvent.NavigateBack], and detaches [sink] when the screen is cleared.
 */
class VglsScreenEvents(
    private val owner: ViewModel,
    private val dispatchers: SageDispatchers,
    private val eventDispatcher: EventDispatcher,
    private val hatchet: Hatchet,
    private val sink: EventSink,
    private val uiEvents: () -> SharedFlow<SageEvent>,
) {
    private var isForeground = false

    private val eventForwarding: Job by lazy {
        // Unconfined and UNDISPATCHED, so the collector is subscribed before the first event is emitted:
        // SAGE's buffer no longer drops events for a busy collector, but it still drops events sent
        // before anyone is collecting. Unconfined delivers on the emitting thread, which emitEvent
        // keeps on main.
        owner.viewModelScope.launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
            uiEvents().collect { event ->
                hatchet.d("Emitting event: $event")
                eventDispatcher.sendEvent(event)
            }
        }
    }

    /** Starts forwarding before the first event can be emitted. */
    fun ensureForwarding() {
        eventForwarding
    }

    /**
     * Emits [event] through the screen's SAGE events on main. [superEmit] is the ViewModel's base
     * emit; the app's dispatcher and its sinks are main-thread only, and main keeps these in order.
     */
    fun emit(superEmit: (SageEvent) -> Unit, event: SageEvent) {
        eventForwarding
        owner.viewModelScope.launch(dispatchers.main) {
            superEmit(event)
        }
    }

    /**
     * Applies the shared foreground and back rules before SAGE sees [action]. Returns true when
     * [action] was consumed as `DeviceBack`; the caller then skips its base `sendAction`.
     */
    fun handleAction(
        action: SageAction,
        ownerName: String,
        emit: (SageEvent) -> Unit,
    ): Boolean {
        eventForwarding
        if (action is SageAction.DeviceBack) {
            emit(SageEvent.NavigateBack(ownerName))
            return true
        }
        when (action) {
            is SageAction.Resume -> onResume(emit)
            is SageAction.Pause -> onPause()
            else -> Unit
        }
        return false
    }

    /** Detaches [sink] when its ViewModel is cleared. */
    fun onCleared() {
        eventDispatcher.removeEventSink(sink)
        isForeground = false
    }

    private fun onResume(emit: (SageEvent) -> Unit) {
        if (isForeground) return
        isForeground = true

        eventDispatcher.addEventSink(sink)
        emit(SageEvent.ShowUiChrome)
    }

    private fun onPause() {
        eventDispatcher.removeEventSink(sink)
        isForeground = false
    }
}

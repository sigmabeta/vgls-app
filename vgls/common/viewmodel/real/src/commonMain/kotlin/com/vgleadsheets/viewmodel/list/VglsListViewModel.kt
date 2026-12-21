package com.vgleadsheets.viewmodel.list

import androidx.lifecycle.viewModelScope
import com.vgleadsheets.viewmodel.VglsScreenEvents
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.list.ListViewModel
import net.sigmabeta.sage.logging.Hatchet

/**
 * Base for VGLS list/grid screens: SAGE's [ListViewModel] plus VGLS's own event bus.
 *
 * The scheduler and derivation dispatcher are SAGE's defaults, built from the injected [dispatchers]
 * and [delayManager]. SAGE's base keeps one-shot events in [uiEvents] and replays none. VGLS's
 * navigation, snackbars and chrome run through one app-wide [EventDispatcher], so [VglsScreenEvents]
 * forwards [uiEvents] to it, registers the screen on resume, shows the chrome and maps `DeviceBack`.
 *
 * The screen reads its title from [uiStateActual] and reports it to the app's top bar itself.
 */
abstract class VglsListViewModel<StateType : ListState> :
    ListViewModel<StateType>(),
    EventSink {
    protected abstract val hatchet: Hatchet
    protected abstract override val dispatchers: SageDispatchers
    protected abstract override val delayManager: DelayManager
    protected abstract val eventDispatcher: EventDispatcher
    protected abstract val showDebugProvider: ShowDebugProvider

    val showDebug by lazy { showDebugProvider.showDebugFlow }

    /** The typed state, for a screen that reads what it last showed. */
    protected val internalUiState: StateFlow<StateType> get() = state

    private val screenEvents by lazy {
        VglsScreenEvents(
            owner = this,
            dispatchers = dispatchers,
            eventDispatcher = eventDispatcher,
            hatchet = hatchet,
            sink = this,
            uiEvents = { uiEvents },
        )
    }

    protected open fun handleEvent(event: SageEvent) {}

    override fun sendAction(action: SageAction) {
        if (screenEvents.handleAction(action, this.javaClass.simpleName, ::emitEvent)) return
        super.sendAction(action)
    }

    override fun sendEvent(event: SageEvent) {
        viewModelScope.launch(dispatchers.main) {
            handleEvent(event)
        }
    }

    override fun emitEvent(event: SageEvent) {
        screenEvents.emit({ super.emitEvent(it) }, event)
    }

    override fun onCleared() {
        screenEvents.onCleared()
        super.onCleared()
    }

    protected fun <ListType, ReturnType> Flow<List<ListType>>.mapList(
        mapper: (ListType) -> ReturnType
    ): Flow<List<ReturnType>> = map { list -> list.map(mapper) }
}

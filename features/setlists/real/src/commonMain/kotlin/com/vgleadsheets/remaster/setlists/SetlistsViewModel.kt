package com.vgleadsheets.remaster.setlists

import androidx.lifecycle.ViewModel
import com.vgleadsheets.analytics.VglsAnalyticsScreen
import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.nav.Destination
import com.vgleadsheets.repository.SetlistRepository
import com.vgleadsheets.strings.VglsStringId
import com.vgleadsheets.viewmodel.list.VglsListViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import net.sigmabeta.sage.analytics.Analytics
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.appcomm.asLce
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.ui.StringProvider

@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
class SetlistsViewModel(
    override val stringProvider: StringProvider,
    override val analytics: Analytics,
    override val hatchet: Hatchet,
    override val dispatchers: SageDispatchers,
    override val delayManager: DelayManager,
    override val eventDispatcher: EventDispatcher,
    override val showDebugProvider: ShowDebugProvider,
    private val setlistRepository: SetlistRepository,
) : VglsListViewModel<SetlistsState>() {
    override val screenIdentifier = VglsAnalyticsScreen.LIST_SETLIST

    override fun initialState() = SetlistsState()

    init {
        sendAction(SageAction.InitNoArgs)
    }

    override fun handleAction(action: SageAction) {
        when (action) {
            is SageAction.InitNoArgs -> collectSetlists()
            is SetlistsAction.NewSetlistClicked -> onNewSetlistClicked()
            is SetlistsAction.SetlistClicked -> openSetlist(action.id)
        }
    }

    private fun collectSetlists() {
        updateSetlists(LCE.Loading(LOAD_OPERATION_SETLISTS))
        setlistRepository.getAll()
            .asLce(LOAD_OPERATION_SETLISTS)
            .onEach(::updateSetlists)
            .runInBackground()
    }

    private fun onNewSetlistClicked() {
        scheduler.coroutineScope.launch(scheduler.dispatchers.disk) {
            val id = setlistRepository.createSetlist { number ->
                stringProvider.getStringOneInt(VglsStringId.SETLIST_DEFAULT_NAME, number)
            }
            openSetlist(id)
        }
    }

    private fun openSetlist(id: Long) {
        emitEvent(
            SageEvent.NavigateTo(
                Destination.SETLIST_DETAIL.forId(id),
                Destination.SETLISTS.name
            )
        )
    }

    private fun updateSetlists(setlists: LCE<List<Setlist>>) {
        updateState {
            it.copy(setlists = setlists)
        }
    }

    companion object {
        private const val LOAD_OPERATION_SETLISTS = "setlists.all"
    }
}

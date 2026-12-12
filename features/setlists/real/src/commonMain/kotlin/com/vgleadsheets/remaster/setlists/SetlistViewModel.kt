package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.analytics.VglsAnalyticsScreen
import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.repository.SetlistRepository
import com.vgleadsheets.viewmodel.list.VglsListViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.flow.onEach
import net.sigmabeta.sage.analytics.Analytics
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.asLce
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.ui.StringProvider

@AssistedInject
class SetlistViewModel(
    @Assisted private val idArg: Long,
    override val stringProvider: StringProvider,
    override val analytics: Analytics,
    override val hatchet: Hatchet,
    override val dispatchers: SageDispatchers,
    override val delayManager: DelayManager,
    override val eventDispatcher: EventDispatcher,
    override val showDebugProvider: ShowDebugProvider,
    private val setlistRepository: SetlistRepository,
) : VglsListViewModel<SetlistState>() {
    override val screenIdentifier = VglsAnalyticsScreen.DETAIL_SETLIST

    override fun initialState() = SetlistState()

    init {
        sendAction(SageAction.InitWithId(idArg))
    }

    override fun handleAction(action: SageAction) {
        when (action) {
            is SageAction.InitWithId -> collectSetlist(action.id)
        }
    }

    private fun collectSetlist(id: Long) {
        updateSetlist(LCE.Loading(LOAD_OPERATION_SETLIST))
        setlistRepository.getSetlist(id)
            .asLce(LOAD_OPERATION_SETLIST)
            .onEach(::updateSetlist)
            .runInBackground()
    }

    private fun updateSetlist(setlist: LCE<Setlist?>) {
        updateState {
            it.copy(setlist = setlist)
        }
    }

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(@Assisted idArg: Long): SetlistViewModel
    }

    companion object {
        private const val LOAD_OPERATION_SETLIST = "setlists.detail"
    }
}

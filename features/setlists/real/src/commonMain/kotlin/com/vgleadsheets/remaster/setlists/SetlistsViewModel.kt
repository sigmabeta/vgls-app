package com.vgleadsheets.remaster.setlists

import androidx.lifecycle.viewModelScope
import com.vgleadsheets.analytics.VglsAnalytics
import com.vgleadsheets.analytics.VglsAnalyticsScreen
import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.nav.Destination
import com.vgleadsheets.offline.SetlistOfflineKeeper
import com.vgleadsheets.repository.SetlistRepository
import com.vgleadsheets.strings.VglsStringId
import com.vgleadsheets.telemetry.SetlistDetail
import com.vgleadsheets.telemetry.VglsTelemetryAction
import com.vgleadsheets.viewmodel.list.VglsListViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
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
import net.sigmabeta.sage.telemetry.Telemetry
import net.sigmabeta.sage.telemetry.TelemetryDetail
import net.sigmabeta.sage.ui.StringProvider

/**
 * The Setlists index, and the Add-to-Setlist picker: [pendingSongId] is the Song being added to a
 * Setlist, or null for the plain index.
 */
@AssistedInject
class SetlistsViewModel(
    @Assisted private val pendingSongId: Long?,
    override val stringProvider: StringProvider,
    override val analytics: VglsAnalytics,
    override val hatchet: Hatchet,
    override val dispatchers: SageDispatchers,
    override val delayManager: DelayManager,
    override val eventDispatcher: EventDispatcher,
    override val showDebugProvider: ShowDebugProvider,
    private val setlistRepository: SetlistRepository,
    private val setlistOfflineKeeper: SetlistOfflineKeeper,
    private val telemetry: Telemetry,
) : VglsListViewModel<SetlistsState>() {
    override val screenIdentifier = VglsAnalyticsScreen.LIST_SETLIST

    override fun initialState() = SetlistsState(pendingSongId = pendingSongId)

    init {
        sendAction(SageAction.InitNoArgs)
    }

    override fun handleAction(action: SageAction) {
        when (action) {
            is SageAction.InitNoArgs -> {
                collectSetlists()
                collectReadiness()
            }

            is SetlistsAction.NewSetlistClicked -> onNewSetlistClicked()

            is SetlistsAction.SetlistClicked -> onSetlistClicked(action.id)
        }
    }

    private fun collectSetlists() {
        updateSetlists(LCE.Loading(LOAD_OPERATION_SETLISTS))
        setlistRepository.getAll()
            .asLce(LOAD_OPERATION_SETLISTS)
            .onEach(::updateSetlists)
            .runInBackground()
    }

    /**
     * Follows every Setlist's readiness as it changes: its offline status and its entries, the latter
     * re-resolved when the catalog changes. A Setlist that is added or removed starts or stops its own
     * pair of flows; renaming one restarts nothing, since its row reads its name from the Setlists.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun collectReadiness() {
        setlistRepository.getAll()
            .map { setlists -> setlists.map(Setlist::id) }
            .distinctUntilChanged()
            .flatMapLatest { ids ->
                if (ids.isEmpty()) {
                    flowOf(emptyMap())
                } else {
                    combine(ids.map(::readinessOfSetlist)) { readied -> readied.toMap() }
                }
            }
            .onEach { readiness -> updateState { it.copy(readiness = readiness) } }
            .runInBackground()
    }

    private fun readinessOfSetlist(setlistId: Long): Flow<Pair<Long, SetlistReadiness>> = combine(
        setlistOfflineKeeper.status(setlistId),
        setlistRepository.getEntries(setlistId),
    ) { status, entries -> setlistId to readinessOf(status, entries) }

    private fun onNewSetlistClicked() {
        val songId = pendingSongId
        viewModelScope.launch(dispatchers.disk) {
            if (songId == null) {
                val id = setlistRepository.createSetlist(::defaultName)
                analytics.logSetlistCreate(withSong = false)
                recordCreated(withSong = false)
                openSetlist(id)
            } else {
                val setlist = setlistRepository.createSetlistWithSong(songId, ::defaultName)
                analytics.logSetlistCreate(withSong = true)
                analytics.logSetlistAddSong()
                recordCreated(withSong = true)
                telemetry.recordAction(VglsTelemetryAction.SETLIST_SONG_ADDED)
                confirmAddedTo(setlist.name)
            }
        }
    }

    private fun recordCreated(withSong: Boolean) = telemetry.recordAction(
        VglsTelemetryAction.SETLIST_CREATED,
        TelemetryDetail.of(SetlistDetail.WITH_SONG, withSong),
    )

    private fun onSetlistClicked(id: Long) {
        val songId = pendingSongId ?: return openSetlist(id)
        val name = setlistName(id) ?: return
        viewModelScope.launch(dispatchers.disk) {
            setlistRepository.addEntry(id, songId)
            analytics.logSetlistAddSong()
            telemetry.recordAction(VglsTelemetryAction.SETLIST_SONG_ADDED)
            confirmAddedTo(name)
        }
    }

    private fun setlistName(id: Long): String? {
        val setlists = internalUiState.value.setlists
        return (setlists as? LCE.Content)?.data?.firstOrNull { it.id == id }?.name
    }

    /** Confirms the append, then returns to the Screen that asked for the picker. */
    private fun confirmAddedTo(name: String) {
        emitEvent(
            SageEvent.ShowSnackbar(
                message = stringProvider.getStringOneArg(VglsStringId.SETLIST_ADDED, name),
                withDismissAction = false,
                actionDetails = null,
                source = Destination.SETLISTS.name,
            )
        )
        emitEvent(SageEvent.NavigateBack(javaClass.simpleName))
    }

    private fun openSetlist(id: Long) {
        emitEvent(
            SageEvent.NavigateTo(
                Destination.SETLIST_DETAIL.forId(id),
                Destination.SETLISTS.name
            )
        )
    }

    private fun defaultName(number: Int) =
        stringProvider.getStringOneInt(VglsStringId.SETLIST_DEFAULT_NAME, number)

    private fun updateSetlists(setlists: LCE<List<Setlist>>) {
        updateState {
            it.copy(setlists = setlists)
        }
    }

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(@Assisted pendingSongId: Long?): SetlistsViewModel
    }

    companion object {
        private const val LOAD_OPERATION_SETLISTS = "setlists.all"
    }
}

package com.vgleadsheets.remaster.setlists

import androidx.lifecycle.viewModelScope
import com.vgleadsheets.analytics.VglsAnalytics
import com.vgleadsheets.analytics.VglsAnalyticsScreen
import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.nav.Destination
import com.vgleadsheets.offline.SetlistOfflineKeeper
import com.vgleadsheets.repository.SetlistRepository
import com.vgleadsheets.telemetry.VglsTelemetryAction
import com.vgleadsheets.viewmodel.list.VglsListViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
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
import net.sigmabeta.sage.ui.StringProvider

@AssistedInject
class SetlistViewModel(
    @Assisted private val idArg: Long,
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
) : VglsListViewModel<SetlistState>() {
    override val screenIdentifier = VglsAnalyticsScreen.DETAIL_SETLIST

    /** The reader is opening: a second tap before it covers this Screen is not another reading. */
    private var isReadRecorded = false

    /** No offline action can really happen twice in a row, so a repeat is a second tap on the same button. */
    private var lastOfflineAction: SetlistOfflineAction? = null

    override fun initialState() = SetlistState()

    init {
        sendAction(SageAction.InitWithId(idArg))
    }

    override fun handleAction(action: SageAction) {
        when (action) {
            is SageAction.InitWithId -> start(idArg)
            is SageAction.Resume -> isReadRecorded = false
            is SetlistAction.EntryClicked -> openEntry(action.entryId)
            is SetlistOfflineAction -> onOfflineAction(action)
            else -> handleEditAction(action)
        }
    }

    /**
     * Edit mode lives in its own state and reducer (`SetlistEditReducer.kt`); this is only the hook
     * that re-emits the state and persists what the reducer asked for.
     */
    private fun handleEditAction(action: SageAction) {
        val current = internalUiState.value
        val entryIds = (current.entries as? LCE.Content)?.data?.map { it.id }.orEmpty()
        val outcome = reduceSetlistEdit(action, current.edit, entryIds)
        updateState { it.copy(edit = outcome.edit) }
        outcome.command?.let(::persist)
    }

    private fun persist(command: SetlistEditCommand) {
        viewModelScope.launch(dispatchers.disk) {
            when (command) {
                is SetlistEditCommand.Rename -> setlistRepository.rename(idArg, command.name)

                is SetlistEditCommand.Reorder -> {
                    setlistRepository.reorderEntries(idArg, command.entryIdsInOrder)
                    analytics.logSetlistReorder()
                    telemetry.recordAction(VglsTelemetryAction.SETLIST_REORDERED)
                }

                is SetlistEditCommand.RemoveEntry -> {
                    setlistRepository.removeEntry(idArg, command.entryId)
                    analytics.logSetlistRemoveEntry()
                    telemetry.recordAction(VglsTelemetryAction.SETLIST_ENTRY_REMOVED)
                }

                SetlistEditCommand.Delete -> {
                    setlistRepository.delete(idArg)
                    emitEvent(SageEvent.NavigateBack(javaClass.simpleName))
                }
            }
        }
    }

    private fun start(id: Long) {
        collectSetlist(id)
        collectEntries(id)
        collectOffline(id)
    }

    private fun collectOffline(id: Long) {
        setlistOfflineKeeper.status(id)
            .onEach { status -> updateState { it.copy(offline = status) } }
            .runInBackground()
    }

    private fun onOfflineAction(action: SetlistOfflineAction) {
        val isRepeat = action == lastOfflineAction
        lastOfflineAction = action
        viewModelScope.launch(dispatchers.disk) {
            when (action) {
                SetlistOfflineAction.DownloadClicked -> {
                    setlistOfflineKeeper.keep(idArg)
                    analytics.logSetlistDownload()
                }

                SetlistOfflineAction.CancelClicked -> {
                    setlistOfflineKeeper.cancel(idArg)
                    analytics.logSetlistDownloadCancel()
                }

                SetlistOfflineAction.ResumeClicked -> {
                    setlistOfflineKeeper.resume(idArg)
                    analytics.logSetlistDownloadResume()
                }

                SetlistOfflineAction.StopKeepingClicked -> {
                    setlistOfflineKeeper.stopKeeping(idArg)
                    analytics.logSetlistStopKeeping()
                }
            }
            if (!isRepeat) telemetry.recordAction(action.telemetryAction)
        }
    }

    private val SetlistOfflineAction.telemetryAction: VglsTelemetryAction
        get() = when (this) {
            SetlistOfflineAction.DownloadClicked -> VglsTelemetryAction.SETLIST_DOWNLOAD_STARTED
            SetlistOfflineAction.CancelClicked -> VglsTelemetryAction.SETLIST_DOWNLOAD_CANCELLED
            SetlistOfflineAction.ResumeClicked -> VglsTelemetryAction.SETLIST_DOWNLOAD_RESUMED
            SetlistOfflineAction.StopKeepingClicked -> VglsTelemetryAction.SETLIST_DOWNLOAD_STOPPED
        }

    private fun collectSetlist(id: Long) {
        updateSetlist(LCE.Loading(LOAD_OPERATION_SETLIST))
        setlistRepository.getSetlist(id)
            .asLce(LOAD_OPERATION_SETLIST)
            .onEach(::updateSetlist)
            .runInBackground()
    }

    private fun collectEntries(id: Long) {
        updateEntries(LCE.Loading(LOAD_OPERATION_ENTRIES))
        setlistRepository.getEntries(id)
            .asLce(LOAD_OPERATION_ENTRIES)
            .onEach(::updateEntries)
            .runInBackground()
    }

    /** Opens the reader on the entry, on its Page 1, reading on through this Setlist. */
    private fun openEntry(entryId: Long) {
        analytics.logSetlistRead()
        if (!isReadRecorded) telemetry.recordAction(VglsTelemetryAction.SETLIST_READ)
        isReadRecorded = true
        emitEvent(
            SageEvent.NavigateTo(
                Destination.SETLIST_READER.forTwoArgs(idArg, entryId),
                Destination.SETLIST_DETAIL.name,
            )
        )
    }

    private fun updateSetlist(setlist: LCE<Setlist?>) {
        updateState {
            it.copy(setlist = setlist)
        }
    }

    private fun updateEntries(entries: LCE<List<SetlistEntry>>) {
        updateState {
            it.copy(entries = entries)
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
        private const val LOAD_OPERATION_ENTRIES = "setlists.detail.entries"
    }
}

package com.vgleadsheets.ui.viewer
import com.vgleadsheets.analytics.VglsAnalyticsScreen

import androidx.lifecycle.viewModelScope
import com.vgleadsheets.appcomm.VglsAction
import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.repository.SetlistRepository
import com.vgleadsheets.repository.SongRepository
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.settings.display.SheetScrollManager
import com.vgleadsheets.urlinfo.UrlInfoProvider
import com.vgleadsheets.viewmodel.VglsViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import net.sigmabeta.sage.analytics.Analytics
import net.sigmabeta.sage.analytics.AnalyticsScreen
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.appcomm.asLce
import net.sigmabeta.sage.appcomm.rethrowIfCancelled
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.ui.pagestrip.TurnDirection
import com.vgleadsheets.wakelocks.WakeLockManager

@AssistedInject
class ViewerViewModel(
    private val stringProvider: StringProvider,
    private val songRepository: SongRepository,
    private val setlistRepository: SetlistRepository,
    private val songHistoryRepository: SongHistoryRepository,
    private val urlInfoProvider: UrlInfoProvider,
    private val generalSettingsManager: GeneralSettingsManager,
    private val sheetScrollManager: SheetScrollManager,
    private val wakeLockManager: WakeLockManager,
    override val hatchet: Hatchet,
    override val analytics: Analytics,
    override val dispatchers: SageDispatchers,
    override val delayManager: DelayManager,
    override val eventDispatcher: EventDispatcher,
    override val showDebugProvider: ShowDebugProvider,
    @Assisted val args: ViewerArgs,
) : VglsViewModel<ViewerState>(),
    ActionSink,
    EventSink {

    private var chromeVisibilityTimer: Job? = null
    private var buttonVisibilityTimer: Job? = null
    private var historyTimer: Job? = null

    /** Between Resume and Pause: the title and the play history are only sent then. */
    private var isResumed = false

    /** In a Setlist, where the reader is; read and written on the main thread. */
    private var cursor: SetlistCursor? = null

    /** The way the reader last moved through the Setlist; a Skip carries on that way. */
    private var travelDirection = TurnDirection.FORWARD

    /** The work that follows the Sheet shown in a Setlist, cancelled when another entry opens. */
    private var entryJobs: List<Job> = emptyList()

    override val screenIdentifier = VglsAnalyticsScreen.SHEET_VIEWER

    init {
        viewModelScope.launch(dispatchers.main) {
            sendInitAction()
        }
    }

    override fun initialState() = ViewerState()

    override fun sendInitAction() {
        val initAction = when (args) {
            is ViewerArgs.Sheet -> SageAction.InitWithPageNumber(
                args.songId,
                args.page
            )

            is ViewerArgs.InSetlist -> SageAction.InitWithString("${args.setlistId}/${args.entryId}")
        }

        this.sendAction(initAction)
    }

    override fun handleAction(action: SageAction) {
        hatchet.d("${this.javaClass.simpleName} - Handling action: $action")
        when (action) {
            is SageAction.Resume -> resume()
            is SageAction.Pause -> pause()
            is SageAction.AppBack -> onBackPressed()
            is SageAction.DeviceBack -> onBackPressed()
            is SageAction.InitWithPageNumber -> startLoading(action.id, action.pageNumber)
            is SageAction.InitWithString -> (args as? ViewerArgs.InSetlist)?.let(::startReading)
            is VglsAction.PageClicked -> maybeShowUi()
            is VglsAction.PageZoomedIn -> enableZoom()
            is VglsAction.PageZoomedOutMax -> disableZoom()
            is Action.ScreenClicked -> maybeShowUi()
            is Action.PrevButtonClicked, Action.NextButtonClicked -> onButtonClicked()
            is Action.LeftArrowPressed, Action.RightArrowPressed -> onButtonClicked()
            is Action.FocusedPageChanged -> updateState { it.copy(focusedPage = action.page) }
            is Action.TurnPastSheet -> turnPastSheet(action.direction, action.fromEntryId)
            is Action.SkipEntry -> skipEntry(action.entryId)
        }
    }

    override fun handleEvent(event: SageEvent) {
        hatchet.d("${this.javaClass.simpleName} - Handling event: $event")
        when (event) {
            is SageEvent.SystemBarsBecameHidden -> startHideButtonsTimer()

            is SageEvent.SystemBarsBecameShown -> {
                startHideChromeTimer()
                showButtons()
            }
        }
    }

    override fun onCleared() {
        stopHistoryTimer()
    }

    private fun startLoading(id: Long, pageNumber: Long) {
        hatchet.v("Loading song with id $id starting from pagenumber $pageNumber")
        updateState { it.copy(focusedPage = pageNumber.toInt()) }
        fetchSong(id)
        fetchUrlInfo()
        checkAltSelectionStatus(id)
        checkScreenOnSetting()
        checkScrollFreelySetting()
        startScreenOnManagement()
    }

    private fun resume() {
        isResumed = true
        eventDispatcher.addEventSink(this)
        updateTitle()
        startTimers()
    }

    private fun pause() {
        isResumed = false
        stopTimers()
        eventDispatcher.removeEventSink(this)
    }

    private fun onBackPressed() {
        stopTimers()
    }

    private fun updateTitle() {
        val state = internalUiState.value
        val titleModel = state.title(stringProvider)

        if (titleModel.title != null) {
            emitEvent(
                SageEvent.UpdateTitle(
                    title = titleModel.title,
                    subtitle = titleModel.subtitle,
                    shouldShowBack = titleModel.shouldShowBack,
                    source = "Viewer",
                )
            )
        }
    }

    private fun fetchSong(id: Long): Job {
        val operationName = OPERATION_FETCH_SONG
        return songRepository
            .getSong(id)
            .onEach { song ->
                updateState {
                    if (isForAnotherEntry(id)) return@updateState it
                    it.copy(
                        song = LCE.Content(song),
                        isSongHistoryEntryRecorded = false,
                    )
                }
            }
            .catch { error ->
                rethrowIfCancelled(error)
                updateState {
                    if (isForAnotherEntry(id)) return@updateState it
                    it.copy(
                        song = LCE.Error(operationName, error)
                    )
                }
            }
            .flowOn(scheduler.dispatchers.disk)
            .launchIn(viewModelScope)
    }

    private fun fetchUrlInfo() {
        urlInfoProvider
            .urlInfoFlow
            .onEach { urlInfo ->
                updateState {
                    it.copy(partApiId = urlInfo.partId)
                }
            }
            .runInBackground(shouldDelay = false)
    }

    private fun checkAltSelectionStatus(id: Long): Job {
        updateIsAltSelected(LCE.Loading(LOAD_OPERATION_IS_ALT_SELECTED))
        return songRepository
            .isAlternateSelected(id)
            .asLce(LOAD_OPERATION_IS_ALT_SELECTED)
            .onEach { isAltSelected ->
                updateState {
                    if (isForAnotherEntry(id)) it else it.copy(isAltSelected = isAltSelected)
                }
            }
            .runInBackground()
    }

    /**
     * Reads the Setlist from the tapped entry: follows the Setlist's entries, opens the tapped one on
     * its Page 1, and keeps the title on whichever entry is shown.
     */
    private fun startReading(args: ViewerArgs.InSetlist) {
        hatchet.v("Reading Setlist ${args.setlistId} from entry ${args.entryId}")
        fetchUrlInfo()
        checkScreenOnSetting()
        checkScrollFreelySetting()
        startScreenOnManagement()
        followTitle()

        setlistRepository
            .getEntries(args.setlistId)
            .flowOn(scheduler.dispatchers.disk)
            .onEach { entries -> onEntries(entries, args.entryId) }
            .catch { error ->
                rethrowIfCancelled(error)
                updateState { it.copy(song = LCE.Error(OPERATION_FETCH_SETLIST, error)) }
            }
            .launchIn(viewModelScope)
    }

    private fun onEntries(entries: List<SetlistEntry>, tappedEntryId: Long) {
        val previous = cursor
        val updated = SetlistCursor.over(
            entries,
            previous?.entryId ?: tappedEntryId,
            previous?.skipped.orEmpty(),
        )
        cursor = updated
        if (previous != null) {
            updateState { it.copy(setlist = updated) }
            // A tapped entry the reader found Unknown opens as soon as its Song is back in the catalog.
            val resolved = updated.current
            if (previous.current == null && resolved != null && internalUiState.value.song is LCE.Error) {
                openEntry(resolved, FIRST_PAGE)
            }
            return
        }

        val tapped = updated.current
        if (tapped == null) {
            updateState {
                it.copy(
                    setlist = updated,
                    song = LCE.Error(OPERATION_FETCH_SONG, NoSuchElementException("No readable entry $tappedEntryId")),
                )
            }
            return
        }
        openEntry(tapped, FIRST_PAGE)
    }

    private fun turnPastSheet(direction: TurnDirection, fromEntryId: Long?) {
        val from = cursor?.takeIf { it.entryId == fromEntryId } ?: return
        val entry = from.neighbour(direction) ?: return
        travelDirection = direction
        onButtonClicked()
        openEntry(entry, if (direction == TurnDirection.FORWARD) FIRST_PAGE else LAST_PAGE)
    }

    /**
     * Leaves the failed entry [entryId] out of the rest of this reading pass and moves on: to the next
     * entry the reader can open in the direction it was travelling, or the previous one when there is
     * no next. With nothing left, it stays put with no neighbour to Turn to.
     */
    private fun skipEntry(entryId: Long) {
        val shown = cursor?.takeIf { it.entryId == entryId }?.current ?: return
        val skipped = checkNotNull(cursor).skip(shown)
        cursor = skipped
        val direction = if (skipped.neighbour(travelDirection) != null) travelDirection else travelDirection.opposite()
        val next = skipped.neighbour(direction)
        if (next == null) {
            updateState { it.copy(setlist = skipped) }
            return
        }
        openEntry(next, if (direction == TurnDirection.FORWARD) FIRST_PAGE else LAST_PAGE)
    }

    /**
     * Shows [entry]'s Sheet on the 0-based [page], resolved by the same rules as a Sheet opened on its own.
     * [LAST_PAGE] stands for the Sheet's last Page, which the screen records once it knows the count.
     */
    private fun openEntry(entry: SetlistEntry, page: Int) {
        val moved = checkNotNull(cursor).moveTo(entry)
        cursor = moved
        entryJobs.forEach { it.cancel() }
        updateState {
            it.copy(
                setlist = moved,
                song = LCE.Loading(OPERATION_FETCH_SONG),
                isAltSelected = LCE.Loading(LOAD_OPERATION_IS_ALT_SELECTED),
                focusedPage = page,
                isSongHistoryEntryRecorded = false,
            )
        }
        entryJobs = listOf(fetchSong(entry.songId), checkAltSelectionStatus(entry.songId))
        // After the state above, so the history timer waits for this entry's Song.
        viewModelScope.launch(scheduler.dispatchers.main) {
            if (isResumed) startRecordSongHistoryEntryTimerMaybe()
        }
    }

    /** True when a load for the Song [songId] arrives after the reader has moved to another entry. */
    private fun isForAnotherEntry(songId: Long): Boolean {
        val shown = cursor?.current ?: return false
        return shown.songId != songId
    }

    /** In a Setlist, sends the title again whenever another Song is shown. */
    private fun followTitle() {
        internalUiState
            .map { (it.song as? LCE.Content)?.data?.id }
            .distinctUntilChanged()
            .onEach { if (isResumed) updateTitle() }
            .launchIn(viewModelScope)
    }

    private fun checkScreenOnSetting() {
        generalSettingsManager
            .getKeepScreenOn()
            .onEach { keepScreenOn -> updateKeepScreencOn(keepScreenOn) }
            .flowOn(scheduler.dispatchers.disk)
            .launchIn(viewModelScope)
    }

    private fun checkScrollFreelySetting() {
        sheetScrollManager
            .scrollFreelyInPortraitFlow()
            .onEach { scrollFreelyInPortrait ->
                updateState { it.copy(scrollFreelyInPortrait = scrollFreelyInPortrait) }
            }
            .flowOn(scheduler.dispatchers.disk)
            .launchIn(viewModelScope)
    }

    private fun startScreenOnManagement() {
        internalUiState
            .mapNotNull { it.keepScreenOn }
            .distinctUntilChanged()
            .onEach { updateWakeLockManager(it) }
            .flowOn(scheduler.dispatchers.computation)
            .launchIn(viewModelScope)
    }

    private fun updateWakeLockManager(keepScreenOn: Boolean?) {
        keepScreenOn ?: return

        if (keepScreenOn) {
            wakeLockManager.keepScreenOn()
        } else {
            wakeLockManager.allowScreenOff()
        }
    }

    private fun updateIsAltSelected(isAltSelected: LCE<Boolean>) {
        updateState {
            it.copy(isAltSelected = isAltSelected)
        }
    }

    private fun updateKeepScreencOn(keepScreenOn: Boolean) {
        updateState {
            it.copy(keepScreenOn = keepScreenOn)
        }
    }

    private fun maybeShowUi() {
        maybeRestartScreenOnTimer()
        emitEvent(SageEvent.ShowUiChrome)
    }

    private fun onButtonClicked() {
        maybeRestartScreenOnTimer()
        showButtons()
        startHideButtonsTimer()
    }

    private fun showButtons() {
        updateState {
            it.copy(buttonsVisible = true)
        }
    }

    private fun startTimers() {
        startHideChromeTimer()
        startRecordSongHistoryEntryTimerMaybe()
    }

    private fun maybeRestartScreenOnTimer() {
        if (internalUiState.value.keepScreenOn == true) {
            wakeLockManager.keepScreenOn()
        }
    }

    private fun startHideChromeTimer() {
        chromeVisibilityTimer?.cancel()
        chromeVisibilityTimer = viewModelScope.launch(scheduler.dispatchers.computation) {
            hatchet.v("Starting timer: Hiding UI chrome in $DURATION_CHROME_VISIBILITY ms.")
            delay(DURATION_CHROME_VISIBILITY)

            if (!coroutineContext.isActive) {
                hatchet.w("Timer cancelled: Hide chrome")
                return@launch
            }

            emitEvent(SageEvent.HideUiChrome)
            chromeVisibilityTimer = null
        }
    }

    private fun startHideButtonsTimer() {
        buttonVisibilityTimer?.cancel()
        buttonVisibilityTimer = viewModelScope.launch(scheduler.dispatchers.computation) {
            hatchet.v("Starting timer: Hiding buttons in $DURATION_BUTTON_VISIBILITY ms.")
            delay(DURATION_BUTTON_VISIBILITY)

            if (!coroutineContext.isActive) {
                hatchet.w("Timer cancelled: Hide buttons")
                return@launch
            }

            updateState {
                it.copy(buttonsVisible = false)
            }
            buttonVisibilityTimer = null
        }
    }

    private fun startRecordSongHistoryEntryTimerMaybe() {
        historyTimer?.cancel()
        historyTimer = internalUiState
            .filter { it.song is LCE.Content && !it.isSongHistoryEntryRecorded }
            .take(1)
            .onEach { state ->
                if (state.song is LCE.Content) {
                    hatchet.v("Starting timer: Recording song history entry in $DURATION_HISTORY_RECORD ms..")
                    delay(DURATION_HISTORY_RECORD)

                    if (historyTimer?.isActive == false) {
                        hatchet.w("Timer cancelled: Record song history entry")
                        return@onEach
                    }

                    hatchet.d("Recording song history entry for ${state.song.data.name}.")

                    songHistoryRepository.recordSongPlay(state.song.data, System.currentTimeMillis())
                    updateState {
                        it.copy(isSongHistoryEntryRecorded = true)
                    }
                    historyTimer = null
                }
            }
            .flowOn(dispatchers.disk)
            .launchIn(viewModelScope)
    }

    private fun stopTimers() {
        stopHideChromeTimer()
        stopHideButtonsTimer()
        stopHistoryTimer()
        wakeLockManager.allowScreenOff()
    }

    private fun stopHideChromeTimer() {
        if (chromeVisibilityTimer != null) {
            hatchet.i("Stopping timer: Hide Chrome.")
            chromeVisibilityTimer?.cancel()
            chromeVisibilityTimer = null
        }
    }

    private fun stopHideButtonsTimer() {
        if (buttonVisibilityTimer != null) {
            hatchet.i("Stopping timer: Hide Buttons.")
            buttonVisibilityTimer?.cancel()
            buttonVisibilityTimer = null
        }
    }

    private fun stopHistoryTimer() {
        if (historyTimer != null) {
            hatchet.i("Stopping timer: Song History Entry.")
            historyTimer?.cancel()
            historyTimer = null
        }
    }

    private fun enableZoom() {
        updateState { it.copy(isZoomedIn = true) }
        maybeRestartScreenOnTimer()
    }

    private fun disableZoom() {
        updateState { it.copy(isZoomedIn = false) }

        maybeRestartScreenOnTimer()
        showButtons()
        startHideButtonsTimer()
    }

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(
            @Assisted args: ViewerArgs,
        ): ViewerViewModel
    }

    companion object {
        private const val DURATION_BUTTON_VISIBILITY = 1_000L
        private const val DURATION_CHROME_VISIBILITY = 1_500L
        private const val DURATION_HISTORY_RECORD = 10_000L

        internal const val LOAD_OPERATION_IS_ALT_SELECTED = "songs.detail.alternate"
        private const val OPERATION_FETCH_SONG = "fetchSong"
        private const val OPERATION_FETCH_SETLIST = "fetchSetlist"
        private const val FIRST_PAGE = 0

        /** Past any Sheet's end: the screen opens the Sheet on its last Page and records that Page. */
        private const val LAST_PAGE = Int.MAX_VALUE
    }
}

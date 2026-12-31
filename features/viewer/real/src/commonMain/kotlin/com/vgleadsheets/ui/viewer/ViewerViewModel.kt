package com.vgleadsheets.ui.viewer

import androidx.lifecycle.viewModelScope
import com.vgleadsheets.appcomm.VglsAction
import com.vgleadsheets.downloader.SheetRetention
import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.nav.Destination
import com.vgleadsheets.nav.VglsRoute
import com.vgleadsheets.nav.VglsRouteCodec
import com.vgleadsheets.repository.SetlistRepository
import com.vgleadsheets.repository.SongRepository
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.settings.display.SheetScrollManager
import com.vgleadsheets.telemetry.VglsTelemetryAction
import com.vgleadsheets.timers.TimerScale
import com.vgleadsheets.urlinfo.UrlInfoProvider
import com.vgleadsheets.viewmodel.VglsViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.collections.immutable.toImmutableMap
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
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
import net.sigmabeta.sage.telemetry.Telemetry
import net.sigmabeta.sage.wakelocks.WakeLockManager

@AssistedInject
class ViewerViewModel(
    private val songRepository: SongRepository,
    private val setlistRepository: SetlistRepository,
    private val sheetRetention: SheetRetention,
    private val songHistoryRepository: SongHistoryRepository,
    private val urlInfoProvider: UrlInfoProvider,
    private val generalSettingsManager: GeneralSettingsManager,
    private val sheetScrollManager: SheetScrollManager,
    private val wakeLockManager: WakeLockManager,
    private val timerScale: TimerScale,
    override val hatchet: Hatchet,
    override val dispatchers: SageDispatchers,
    override val delayManager: DelayManager,
    override val eventDispatcher: EventDispatcher,
    override val showDebugProvider: ShowDebugProvider,
    private val telemetry: Telemetry,
    @Assisted val args: ViewerArgs,
) : VglsViewModel<ViewerState>(),
    ActionSink,
    EventSink {

    private var chromeVisibilityTimer: Job? = null
    private var buttonVisibilityTimer: Job? = null
    private var historyTimer: Job? = null

    /** Between Resume and Pause: the play history is only recorded then. */
    private var isResumed = false

    /** Whether the viewer's route is the one the shell shows; cleared as soon as it closes. */
    private var isTop = false

    /** Identifies this viewer as the screen-on lock's owner without retaining the ViewModel. */
    private val wakeLockOwner = Any()

    /** In a Setlist, where the reader is; read and written on the main thread. */
    private var cursor: SetlistCursor? = null

    /**
     * In a Setlist, the Songs of the entries the reader can open, whose alternate settings it follows;
     * null until the entries have loaded.
     */
    private val readableSongIds = MutableStateFlow<Set<Long>?>(null)

    /**
     * In a Setlist, the entries whose Song's update landed while their Sheet may have been on screen:
     * each is swapped in once it is off screen. Read and written on the main thread.
     */
    private var pendingUpdates: Set<Long> = emptySet()

    /** How many Pages the strip's viewport holds side by side, as the screen last said. */
    private var pagesInView = 1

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
            is SageAction.InitWithPageNumber -> startLoading(action.id, action.pageNumber)
            is SageAction.InitWithString -> (args as? ViewerArgs.InSetlist)?.let(::startReading)
            is VglsAction.PageClicked -> maybeShowUi()
            is VglsAction.PageZoomedIn -> enableZoom()
            is VglsAction.PageZoomedOutMax -> disableZoom()
            is Action.ScreenClicked -> maybeShowUi()
            is Action.PrevButtonClicked, Action.NextButtonClicked -> onButtonClicked()
            is Action.LeftArrowPressed, Action.RightArrowPressed -> onButtonClicked()
            is Action.FocusedPageChanged -> updateState { it.copy(focusedPage = action.page) }
            is Action.EntryFocused -> onEntryFocused(action.entryId, action.page)
            is Action.SkipEntry -> skipEntry(action.entryId)
            is Action.PagesInView -> onPagesInView(action.count)
        }
    }

    override fun handleEvent(event: SageEvent) {
        hatchet.d("${this.javaClass.simpleName} - Handling event: $event")
        when (event) {
            is SageEvent.NavigateSuccessTo -> onRouteShown(event.destination)

            is SageEvent.SystemBarsBecameHidden -> if (isShown) startHideButtonsTimer()

            is SageEvent.SystemBarsBecameShown -> if (isShown) {
                startHideChromeTimer()
                showButtons()
            }
        }
    }

    override fun onCleared() {
        isResumed = false
        isTop = false
        stopTimers()
        super.onCleared()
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
        isTop = true
        eventDispatcher.addEventSink(this)
        startTimers()
        updateWakeLockManager(internalUiState.value.keepScreenOn)
    }

    private fun pause() {
        isResumed = false
        stopTimers()
        eventDispatcher.removeEventSink(this)
    }

    /**
     * The shell now shows [route]: the viewer stays current only while that is its own route, so
     * every way of closing it (Back, Escape, a tab, a link) stops its timers and bars it from hiding
     * the chrome of the screen now on top.
     */
    private fun onRouteShown(route: String) {
        val top = isOwnRoute(route)
        if (top == isTop) return
        isTop = top
        if (top) {
            if (isResumed) {
                startTimers()
                updateWakeLockManager(internalUiState.value.keepScreenOn)
            }
        } else {
            stopTimers()
        }
    }

    private fun isOwnRoute(route: String): Boolean {
        val decoded = VglsRouteCodec.decode(route) as? VglsRoute.WithTwoArgs ?: return false
        return when (val opened = args) {
            is ViewerArgs.Sheet ->
                decoded.destination == Destination.SONG_VIEWER &&
                    decoded.firstArg == opened.songId &&
                    decoded.secondArg == opened.page

            is ViewerArgs.InSetlist ->
                decoded.destination == Destination.SETLIST_READER &&
                    decoded.firstArg == opened.setlistId &&
                    decoded.secondArg == opened.entryId
        }
    }

    /** Whether the viewer is the resumed screen on top; only then may it send UI events. */
    private val isShown: Boolean
        get() = isResumed && isTop

    private fun fetchSong(id: Long) {
        val operationName = OPERATION_FETCH_SONG
        songRepository
            .getSong(id)
            .onEach { song ->
                updateState {
                    it.copy(
                        song = LCE.Content(song),
                        isSongHistoryEntryRecorded = false,
                    )
                }
            }
            .catch { error ->
                rethrowIfCancelled(error)
                updateState {
                    it.copy(
                        song = LCE.Error(operationName, error)
                    )
                }
            }
            .flowOn(dispatchers.disk)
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

    private fun checkAltSelectionStatus(id: Long) {
        updateIsAltSelected(LCE.Loading(LOAD_OPERATION_IS_ALT_SELECTED))
        songRepository
            .isAlternateSelected(id)
            .asLce(LOAD_OPERATION_IS_ALT_SELECTED)
            .onEach { isAltSelected -> updateState { it.copy(isAltSelected = isAltSelected) } }
            .runInBackground()
    }

    /**
     * Reads the Setlist from the tapped entry: follows the Setlist's entries and the alternate setting
     * of every Song the reader can open, opens on the tapped entry's Page 1, and keeps the title on
     * whichever entry the strip focuses.
     */
    private fun startReading(args: ViewerArgs.InSetlist) {
        hatchet.v("Reading Setlist ${args.setlistId} from entry ${args.entryId}")
        fetchUrlInfo()
        checkScreenOnSetting()
        checkScrollFreelySetting()
        startScreenOnManagement()
        followAlternates()
        followUpdates()

        setlistRepository
            .getEntries(args.setlistId)
            .flowOn(dispatchers.disk)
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
        readableSongIds.value = updated.readable.mapTo(mutableSetOf()) { it.songId }
        pendingUpdates = pendingUpdates.intersect(updated.readable.mapTo(mutableSetOf()) { it.id })

        val shown = updated.current
        when {
            // The tapped entry can't be read; it opens if its Song comes back to the catalog.
            shown == null && previous == null -> updateState {
                it.copy(
                    setlist = updated,
                    song = LCE.Error(OPERATION_FETCH_SONG, NoSuchElementException("No readable entry $tappedEntryId")),
                )
            }

            // The shown entry left the readable list: the strip focuses another, and says which.
            shown == null -> updateState { it.copy(setlist = updated) }

            else -> showEntry(updated, shown, isNewEntry = previous?.current?.id != shown.id)
        }
    }

    /**
     * The strip focused the 0-based [page] of the Setlist entry [entryId]: the reader follows it there,
     * and when that is another entry, so do the title and the play history.
     */
    private fun onEntryFocused(entryId: Long, page: Int) {
        val from = cursor ?: return
        if (entryId != from.entryId) {
            val entry = from.readable.firstOrNull { it.id == entryId } ?: return
            val moved = from.moveTo(entry)
            cursor = moved
            showEntry(moved, entry, isNewEntry = true)
        }
        updateState { it.copy(focusedPage = page) }
        swapInOffScreenUpdates()
    }

    /**
     * In a Setlist, follows the kept Songs' updates as they land: each of the Song's entries gets its
     * update once its Sheet is off screen, so the Pages never change under the musician.
     */
    private fun followUpdates() {
        sheetRetention.updatesLanded
            .onEach { songId ->
                val readable = cursor?.readable ?: return@onEach
                pendingUpdates = pendingUpdates + readable.filter { it.songId == songId }.map { it.id }
                swapInOffScreenUpdates()
            }
            .catch { error ->
                rethrowIfCancelled(error)
                hatchet.e("Couldn't follow the kept Sheets' updates: ${error.message}")
            }
            .launchIn(viewModelScope)
    }

    /**
     * Swaps the updates waiting in [pendingUpdates] into the entries whose Sheet is off screen
     * ([entriesMaybeOnScreen]): each such entry's Sheet gets a new config, so the strip opens it
     * again (keeping its key, so the focus stays where it is).
     */
    private fun swapInOffScreenUpdates() {
        val setlist = cursor
        if (setlist == null || pendingUpdates.isEmpty()) return
        val state = internalUiState.value
        val readable = setlist.readable
        val pages = state.setlistSheets()?.associate { it.entryId to it.sheet.pageCount }.orEmpty()
        val onScreen = entriesMaybeOnScreen(
            pageCounts = readable.map { pages[it.id] ?: 1 },
            focusedEntry = readable.indexOfFirst { it.id == setlist.entryId },
            focusedPage = state.focusedPage,
            pagesInView = pagesInView,
        ).mapTo(mutableSetOf()) { readable[it].id }
        val swapped = pendingUpdates - onScreen
        if (swapped.isNotEmpty()) {
            pendingUpdates = pendingUpdates - swapped
            updateState {
                val counts = swapped.associateWith { entryId -> (it.updatesSwappedIn[entryId] ?: 0) + 1 }
                it.copy(updatesSwappedIn = (it.updatesSwappedIn + counts).toImmutableMap())
            }
        }
    }

    /** The strip's viewport now holds [count] Pages side by side: an update may be off screen now. */
    private fun onPagesInView(count: Int) {
        pagesInView = count
        swapInOffScreenUpdates()
    }

    /** Whether the Song [songId]'s alternate is selected, as it changes; false if it can't be read. */
    private fun alternateOf(songId: Long) = songRepository
        .isAlternateSelected(songId)
        .map { songId to it }
        .catch { error ->
            rethrowIfCancelled(error)
            hatchet.e("Couldn't read Song $songId's alternate setting: ${error.message}")
            emit(songId to false)
        }

    /**
     * Leaves the failed entry [entryId] out of the rest of this reading pass. The strip drops its Sheet
     * and focuses the next entry it can open, or the previous one when there is no next; with nothing
     * left, the reader shows that the Setlist has ended.
     */
    private fun skipEntry(entryId: Long) {
        val from = cursor ?: return
        val entry = from.readable.firstOrNull { it.id == entryId } ?: return
        val skipped = from.skip(entry)
        cursor = skipped
        readableSongIds.value = skipped.readable.mapTo(mutableSetOf()) { it.songId }
        pendingUpdates = pendingUpdates - entryId
        telemetry.recordAction(VglsTelemetryAction.SETLIST_SHEET_SKIPPED)
        updateState { it.copy(setlist = skipped) }
    }

    /**
     * Shows [entry] of [setlist]: its Song, for the title and the lyrics warning, and its alternate
     * setting. A [isNewEntry] starts its own play history timer.
     */
    private fun showEntry(setlist: SetlistCursor, entry: SetlistEntry, isNewEntry: Boolean) {
        val song = entry.song ?: return
        updateState {
            it.copy(
                setlist = setlist,
                song = LCE.Content(song),
                isAltSelected = it.alternates?.get(song.id)?.let { alt -> LCE.Content(alt) }
                    ?: LCE.Loading(LOAD_OPERATION_IS_ALT_SELECTED),
                isSongHistoryEntryRecorded = it.isSongHistoryEntryRecorded && !isNewEntry,
            )
        }
        // After the state above, so the history timer waits for this entry's Song.
        if (isNewEntry && isResumed) startRecordSongHistoryEntryTimerMaybe()
    }

    /**
     * In a Setlist, follows the alternate setting of every Song the reader can open, in one flow over
     * the readable Songs, so each entry's Sheet in the strip shows the alternate its Song uses.
     * [ViewerState.alternates] stays null until the settings of the first readable Songs have all
     * loaded, so the strip never opens a Sheet before its alternate is known. A Song whose setting
     * can't be read shows its regular Sheet, without stopping the others.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun followAlternates() {
        readableSongIds
            .filterNotNull()
            .flatMapLatest { ids ->
                if (ids.isEmpty()) {
                    flowOf(emptyMap())
                } else {
                    combine(ids.map(::alternateOf)) { it.toMap() }
                }
            }
            .distinctUntilChanged()
            .onEach { alternates ->
                updateState { state ->
                    val shownSongId = (state.song as? LCE.Content)?.data?.id
                    val shownAlternate = shownSongId?.let { alternates[it] }
                    state.copy(
                        alternates = alternates.toImmutableMap(),
                        isAltSelected = shownAlternate?.let { LCE.Content(it) } ?: state.isAltSelected,
                    )
                }
            }
            .catch { error ->
                rethrowIfCancelled(error)
                hatchet.e("Couldn't follow the Setlist's alternate settings: ${error.message}")
            }
            .flowOn(dispatchers.disk)
            .launchIn(viewModelScope)
    }

    private fun checkScreenOnSetting() {
        generalSettingsManager
            .getKeepScreenOn()
            .onEach { keepScreenOn -> updateKeepScreencOn(keepScreenOn) }
            .flowOn(dispatchers.disk)
            .launchIn(viewModelScope)
    }

    private fun checkScrollFreelySetting() {
        sheetScrollManager
            .scrollFreelyInPortraitFlow()
            .onEach { scrollFreelyInPortrait ->
                updateState { it.copy(scrollFreelyInPortrait = scrollFreelyInPortrait) }
            }
            .flowOn(dispatchers.disk)
            .launchIn(viewModelScope)
    }

    private fun startScreenOnManagement() {
        internalUiState
            .mapNotNull { it.keepScreenOn }
            .distinctUntilChanged()
            .onEach { updateWakeLockManager(it) }
            .flowOn(dispatchers.computation)
            .launchIn(viewModelScope)
    }

    private fun updateWakeLockManager(keepScreenOn: Boolean?) {
        if (!isShown) return

        when (keepScreenOn) {
            true -> wakeLockManager.keepScreenOn(wakeLockOwner)
            false -> wakeLockManager.allowScreenOff(wakeLockOwner)
            null -> Unit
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
        if (isShown && internalUiState.value.keepScreenOn == true) {
            wakeLockManager.keepScreenOn(wakeLockOwner)
        }
    }

    private fun startHideChromeTimer() {
        chromeVisibilityTimer?.cancel()
        val delayMs = timerScale.scale(DURATION_CHROME_VISIBILITY)
        chromeVisibilityTimer = viewModelScope.launch(dispatchers.computation) {
            hatchet.v("Starting timer: Hiding UI chrome in $delayMs ms.")
            delay(delayMs)

            if (!coroutineContext.isActive) {
                hatchet.w("Timer cancelled: Hide chrome")
                return@launch
            }

            emitEventWhenShown(SageEvent.HideUiChrome)
            chromeVisibilityTimer = null
        }
    }

    private fun startHideButtonsTimer() {
        buttonVisibilityTimer?.cancel()
        val delayMs = timerScale.scale(DURATION_BUTTON_VISIBILITY)
        buttonVisibilityTimer = viewModelScope.launch(dispatchers.computation) {
            hatchet.v("Starting timer: Hiding buttons in $delayMs ms.")
            delay(delayMs)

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
                    val delayMs = timerScale.scale(DURATION_HISTORY_RECORD)
                    hatchet.v("Starting timer: Recording song history entry in $delayMs ms..")
                    delay(delayMs)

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

    /** Emits [event] on main only if the viewer is still the resumed screen on top. */
    private fun emitEventWhenShown(event: SageEvent) {
        viewModelScope.launch(dispatchers.main) {
            if (!isShown) return@launch
            emitEvent(event)
        }
    }

    private fun stopTimers() {
        stopHideChromeTimer()
        stopHideButtonsTimer()
        stopHistoryTimer()
        wakeLockManager.allowScreenOff(wakeLockOwner)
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
    }
}

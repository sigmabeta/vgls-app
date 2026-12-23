package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.analytics.RecordingVglsAnalytics
import com.vgleadsheets.analytics.RecordingVglsAnalytics.CustomEvent
import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.model.setlist.SetlistEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.FakeTelemetry
import net.sigmabeta.sage.testing.RecordingHatchet
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class SetlistViewModelAnalyticsTest {
    private val dispatcher = StandardTestDispatcher()
    private val analytics = RecordingVglsAnalytics()
    private val telemetry = FakeTelemetry()
    private val eventDispatcher = RecordingEventDispatcher()
    private val keeper = FakeSetlistOfflineKeeper()
    private val repository = FakeSetlistRepository(
        initialSetlists = listOf(Setlist(SETLIST_ID, "Show", 0L, 0L)),
        initialEntries = mapOf(
            SETLIST_ID to listOf(
                SetlistEntry(FIRST_ENTRY_ID, FIRST_SONG_ID, position = 0, song = testSong(FIRST_SONG_ID)),
                SetlistEntry(SECOND_ENTRY_ID, SECOND_SONG_ID, position = 1, song = testSong(SECOND_SONG_ID)),
            )
        ),
    )

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(): SetlistViewModel {
        val dispatchers: SageDispatchers = testDispatchers(dispatcher)
        return SetlistViewModel(
            idArg = SETLIST_ID,
            stringProvider = FakeStringProvider.prefixed(),
            analytics = analytics,
            hatchet = RecordingHatchet(),
            dispatchers = dispatchers,
            delayManager = neverDelay(),
            eventDispatcher = eventDispatcher,
            showDebugProvider = showDebugProvider(dispatchers),
            setlistRepository = repository,
            setlistOfflineKeeper = keeper,
            telemetry = telemetry,
        )
    }

    @Test
    fun `tapping an entry logs setlist_read`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.sendAction(SetlistAction.EntryClicked(FIRST_ENTRY_ID))
        advanceUntilIdle()

        assertEquals(listOf<CustomEvent>(CustomEvent.SetlistRead), analytics.customEvents.toList())
        assertEquals(listOf("setlist_read"), telemetry.actions())
    }

    @Test
    fun `reordering entries logs setlist_reorder`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.sendAction(SetlistAction.EditClicked)
        advanceUntilIdle()
        viewModel.sendAction(
            SageAction.Reorder(
                fromIndex = SETLIST_EDIT_HEADER_ROWS + 1,
                toIndex = SETLIST_EDIT_HEADER_ROWS,
            )
        )
        advanceUntilIdle()

        assertEquals(
            listOf(SETLIST_ID to listOf(SECOND_ENTRY_ID, FIRST_ENTRY_ID)),
            repository.reordered,
        )
        assertEquals(listOf<CustomEvent>(CustomEvent.SetlistReorder), analytics.customEvents.toList())
        assertEquals(listOf("setlist_reordered"), telemetry.actions())
    }

    @Test
    fun `removing an entry logs setlist_remove_entry`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.sendAction(SetlistAction.EditClicked)
        advanceUntilIdle()
        viewModel.sendAction(SetlistAction.EntryRemoved(SECOND_ENTRY_ID))
        advanceUntilIdle()

        assertEquals(listOf(SETLIST_ID to SECOND_ENTRY_ID), repository.removed)
        assertEquals(listOf<CustomEvent>(CustomEvent.SetlistRemoveEntry), analytics.customEvents.toList())
        assertEquals(listOf("setlist_entry_removed"), telemetry.actions())
    }

    @Test
    fun `downloading the Setlist logs setlist_download`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.sendAction(SetlistOfflineAction.DownloadClicked)
        advanceUntilIdle()

        assertEquals(listOf("keep:$SETLIST_ID"), keeper.calls)
        assertEquals(listOf<CustomEvent>(CustomEvent.SetlistDownload), analytics.customEvents.toList())
        assertEquals(listOf("setlist_download_started"), telemetry.actions())
    }

    @Test
    fun `cancelling the download logs setlist_download_cancel`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.sendAction(SetlistOfflineAction.CancelClicked)
        advanceUntilIdle()

        assertEquals(listOf("cancel:$SETLIST_ID"), keeper.calls)
        assertEquals(listOf<CustomEvent>(CustomEvent.SetlistDownloadCancel), analytics.customEvents.toList())
        assertEquals(listOf("setlist_download_cancelled"), telemetry.actions())
    }

    @Test
    fun `resuming the download logs setlist_download_resume`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.sendAction(SetlistOfflineAction.ResumeClicked)
        advanceUntilIdle()

        assertEquals(listOf("resume:$SETLIST_ID"), keeper.calls)
        assertEquals(listOf<CustomEvent>(CustomEvent.SetlistDownloadResume), analytics.customEvents.toList())
        assertEquals(listOf("setlist_download_resumed"), telemetry.actions())
    }

    @Test
    fun `stopping keeping the Setlist offline logs setlist_stop_keeping`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.sendAction(SetlistOfflineAction.StopKeepingClicked)
        advanceUntilIdle()

        assertEquals(listOf("stopKeeping:$SETLIST_ID"), keeper.calls)
        assertEquals(listOf<CustomEvent>(CustomEvent.SetlistStopKeeping), analytics.customEvents.toList())
        assertEquals(listOf("setlist_download_stopped"), telemetry.actions())
    }

    @Test
    fun `a second tap on the same button is not another action in Telemetry`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        listOf(
            SetlistOfflineAction.DownloadClicked,
            SetlistOfflineAction.DownloadClicked,
            SetlistOfflineAction.StopKeepingClicked,
            SetlistOfflineAction.DownloadClicked,
            SetlistAction.EntryClicked(FIRST_ENTRY_ID),
            SetlistAction.EntryClicked(FIRST_ENTRY_ID),
            // Back from the reader.
            SageAction.Resume,
            SetlistAction.EntryClicked(FIRST_ENTRY_ID),
        ).forEach {
            viewModel.sendAction(it)
            advanceUntilIdle()
        }

        assertEquals(
            listOf(
                "setlist_download_started",
                "setlist_download_stopped",
                "setlist_download_started",
                "setlist_read",
                "setlist_read",
            ),
            telemetry.actions(),
        )
    }

    private companion object {
        const val SETLIST_ID = 1L
        const val FIRST_ENTRY_ID = 10L
        const val SECOND_ENTRY_ID = 11L
        const val FIRST_SONG_ID = 100L
        const val SECOND_SONG_ID = 101L
    }
}

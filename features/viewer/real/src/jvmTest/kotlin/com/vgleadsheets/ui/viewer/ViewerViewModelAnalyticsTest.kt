package com.vgleadsheets.ui.viewer

import com.vgleadsheets.analytics.RecordingVglsAnalytics
import com.vgleadsheets.analytics.RecordingVglsAnalytics.CustomEvent
import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.telemetry.VglsTelemetryAction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.testing.FakeTelemetry
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ViewerViewModelAnalyticsTest {
    private val dispatcher = StandardTestDispatcher()
    private val analytics = RecordingVglsAnalytics()
    private val telemetry = FakeTelemetry()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(entries: List<SetlistEntry>) = viewerViewModel(
        dispatcher = dispatcher,
        args = ViewerArgs.InSetlist(SETLIST_ID, FIRST_ENTRY_ID),
        analytics = analytics,
        telemetry = telemetry,
        setlistEntries = entries,
    )

    @Test
    fun `skipping a failed Sheet in the Setlist reader logs setlist_skip`() = runTest(dispatcher) {
        val viewModel = viewModel(entries())
        runCurrent()

        viewModel.sendAction(Action.SkipEntry(FIRST_ENTRY_ID))
        runCurrent()

        assertEquals(listOf<CustomEvent>(CustomEvent.SetlistSkip), analytics.customEvents.toList())
        assertEquals(
            listOf<FakeTelemetry.Call>(FakeTelemetry.Call.Action(VglsTelemetryAction.SETLIST_SHEET_SKIPPED, detail = null)),
            telemetry.calls.toList(),
        )
        assertEquals(setOf(FIRST_ENTRY_ID), viewModel.uiState.value.setlist?.skipped)
    }

    @Test
    fun `skipping an entry that is not readable logs no Setlist event`() = runTest(dispatcher) {
        val viewModel = viewModel(entries())
        runCurrent()

        viewModel.sendAction(Action.SkipEntry(UNKNOWN_ENTRY_ID))
        runCurrent()

        assertTrue(analytics.customEvents.isEmpty())
        assertTrue(telemetry.calls.isEmpty())
    }

    private fun entries() = listOf(
        SetlistEntry(FIRST_ENTRY_ID, FIRST_SONG_ID, position = 0, song = testSong(FIRST_SONG_ID)),
        SetlistEntry(SECOND_ENTRY_ID, SECOND_SONG_ID, position = 1, song = testSong(SECOND_SONG_ID)),
    )

    private companion object {
        const val SETLIST_ID = 1L
        const val FIRST_ENTRY_ID = 10L
        const val SECOND_ENTRY_ID = 11L
        const val UNKNOWN_ENTRY_ID = 99L
        const val FIRST_SONG_ID = 100L
        const val SECOND_SONG_ID = 101L
    }
}

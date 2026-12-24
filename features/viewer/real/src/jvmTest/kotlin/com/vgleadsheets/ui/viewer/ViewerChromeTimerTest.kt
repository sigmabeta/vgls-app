package com.vgleadsheets.ui.viewer

import com.vgleadsheets.timers.TimerScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** The viewer's real-time chrome timer runs through the app's [TimerScale]. */
@OptIn(ExperimentalCoroutinesApi::class)
class ViewerChromeTimerTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the chrome hides after the scaled delay`() = runTest(dispatcher) {
        val sent = mutableListOf<SageEvent>()
        val viewer = viewer(TimerScale.of(0.04), sent)

        viewer.sendAction(SageAction.Resume)
        runCurrent()
        // 1.5 s scaled by 0.04 is 60 ms.
        advanceTimeBy(59)
        runCurrent()
        assertTrue(SageEvent.HideUiChrome !in sent, "the chrome hid before the scaled 60 ms: $sent")

        advanceTimeBy(2)
        runCurrent()
        assertTrue(SageEvent.HideUiChrome in sent, "the chrome never hid after the scaled 60 ms: $sent")
    }

    @Test
    fun `production identity hides the chrome after the full delay`() = runTest(dispatcher) {
        val sent = mutableListOf<SageEvent>()
        val viewer = viewer(TimerScale.Identity, sent)

        viewer.sendAction(SageAction.Resume)
        runCurrent()
        advanceTimeBy(1_499)
        runCurrent()
        assertTrue(SageEvent.HideUiChrome !in sent, "the chrome hid before 1.5 s: $sent")

        advanceTimeBy(2)
        runCurrent()
        assertTrue(SageEvent.HideUiChrome in sent, "the chrome never hid after 1.5 s: $sent")
    }

    @Test
    fun `the chrome never hides once the viewer has closed`() = runTest(dispatcher) {
        val sent = mutableListOf<SageEvent>()
        val viewer = viewer(TimerScale.Identity, sent)

        viewer.sendAction(SageAction.Resume)
        runCurrent()
        advanceTimeBy(1_400)
        runCurrent()

        // Back leaves the viewer for the list underneath, which shows the chrome.
        viewer.sendEvent(SageEvent.NavigateSuccessTo("home"))
        runCurrent()
        viewer.sendEvent(SageEvent.SystemBarsBecameShown)
        runCurrent()
        advanceTimeBy(1_500)
        runCurrent()

        assertTrue(SageEvent.HideUiChrome !in sent, "the closed viewer hid the bars: $sent")
    }

    @Test
    fun `the setlist reader's chrome never hides once it has closed`() = runTest(dispatcher) {
        val sent = mutableListOf<SageEvent>()
        val viewer = setlistViewer(TimerScale.Identity, sent)

        viewer.sendAction(SageAction.Resume)
        runCurrent()
        advanceTimeBy(1_400)
        runCurrent()

        viewer.sendEvent(SageEvent.NavigateSuccessTo("setlists/1"))
        runCurrent()
        viewer.sendEvent(SageEvent.SystemBarsBecameShown)
        runCurrent()
        advanceTimeBy(1_500)
        runCurrent()

        assertTrue(SageEvent.HideUiChrome !in sent, "the closed reader hid the bars: $sent")
    }

    @Test
    fun `the chrome still hides while the viewer stays on top`() = runTest(dispatcher) {
        val sent = mutableListOf<SageEvent>()
        val viewer = viewer(TimerScale.Identity, sent)

        viewer.sendAction(SageAction.Resume)
        runCurrent()
        viewer.sendEvent(SageEvent.NavigateSuccessTo("songs/viewer/1/0"))
        runCurrent()
        advanceTimeBy(1_501)
        runCurrent()

        assertTrue(SageEvent.HideUiChrome in sent, "the viewer's own route stopped its timer: $sent")
    }

    @Test
    fun `the setlist reader's chrome still hides while it stays on top`() = runTest(dispatcher) {
        val sent = mutableListOf<SageEvent>()
        val viewer = setlistViewer(TimerScale.Identity, sent)

        viewer.sendAction(SageAction.Resume)
        runCurrent()
        viewer.sendEvent(SageEvent.NavigateSuccessTo("songs/viewer/setlist/1/10"))
        runCurrent()
        advanceTimeBy(1_501)
        runCurrent()

        assertTrue(SageEvent.HideUiChrome in sent, "the reader's own route stopped its timer: $sent")
    }

    @Test
    fun `the chrome hides again when the viewer comes back to the front`() = runTest(dispatcher) {
        val sent = mutableListOf<SageEvent>()
        val viewer = viewer(TimerScale.Identity, sent)

        viewer.sendAction(SageAction.Resume)
        runCurrent()
        advanceTimeBy(1_400)
        runCurrent()
        viewer.sendAction(SageAction.Pause)
        runCurrent()
        viewer.sendAction(SageAction.Resume)
        runCurrent()

        advanceTimeBy(1_499)
        runCurrent()
        assertTrue(SageEvent.HideUiChrome !in sent, "the chrome hid before 1.5 s: $sent")
        advanceTimeBy(2)
        runCurrent()
        assertTrue(SageEvent.HideUiChrome in sent, "the chrome never hid after returning: $sent")
    }

    private fun TestScope.viewer(timerScale: TimerScale, sent: MutableList<SageEvent>) = viewerViewModel(
        dispatcher = dispatcher,
        args = ViewerArgs.Sheet(songId = 1L, page = 0L),
        timerScale = timerScale,
        songs = listOf(testSong(1L, name = "Some Song", pageCount = 1)),
        events = sent,
    )

    private fun TestScope.setlistViewer(timerScale: TimerScale, sent: MutableList<SageEvent>) = viewerViewModel(
        dispatcher = dispatcher,
        args = ViewerArgs.InSetlist(setlistId = 1L, entryId = 10L),
        timerScale = timerScale,
        songs = listOf(testSong(100L, name = "Some Song", pageCount = 1)),
        events = sent,
    )
}

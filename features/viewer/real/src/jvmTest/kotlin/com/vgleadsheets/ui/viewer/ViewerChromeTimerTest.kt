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

    private fun TestScope.viewer(timerScale: TimerScale, sent: MutableList<SageEvent>) = viewerViewModel(
        dispatcher = dispatcher,
        args = ViewerArgs.Sheet(songId = 1L, page = 0L),
        timerScale = timerScale,
        songs = listOf(testSong(1L, name = "Some Song", pageCount = 1)),
        events = sent,
    )
}

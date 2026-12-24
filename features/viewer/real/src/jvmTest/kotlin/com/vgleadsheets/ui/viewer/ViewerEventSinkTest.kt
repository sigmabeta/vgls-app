package com.vgleadsheets.ui.viewer

import androidx.lifecycle.ViewModelStore
import com.vgleadsheets.timers.TimerScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** The viewer leaves the app's event bus when its view model is cleared. */
@OptIn(ExperimentalCoroutinesApi::class)
class ViewerEventSinkTest {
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
    fun `a cleared viewer is removed from the event bus`() = runTest(dispatcher) {
        val sent = mutableListOf<SageEvent>()
        val sinks = mutableListOf<EventSink>()
        val viewer = viewer(TimerScale.Identity, sent, sinks)

        viewer.sendAction(SageAction.Resume)
        runCurrent()
        assertTrue(viewer in sinks, "the resumed viewer is not listening: $sinks")

        val store = ViewModelStore()
        store.put("viewer", viewer)
        store.clear()
        runCurrent()

        assertTrue(viewer !in sinks, "the cleared viewer still listens: $sinks")
    }

    private fun TestScope.viewer(
        timerScale: TimerScale,
        sent: MutableList<SageEvent>,
        sinks: MutableList<EventSink>,
    ) = viewerViewModel(
        dispatcher = dispatcher,
        args = ViewerArgs.Sheet(songId = 1L, page = 0L),
        timerScale = timerScale,
        songs = listOf(testSong(1L, name = "Some Song", pageCount = 1)),
        events = sent,
        sinks = sinks,
    )
}

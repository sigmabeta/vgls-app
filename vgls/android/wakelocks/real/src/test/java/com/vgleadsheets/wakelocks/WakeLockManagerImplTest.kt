package com.vgleadsheets.wakelocks

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.testing.FakeStringProvider
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class)
class WakeLockManagerImplTest {
    private val background = StandardTestDispatcher()
    private val main = FlaggingDispatcher(background)
    private val sink = MainRecordingEventDispatcher(main)
    private val ownerA = Any()
    private val ownerB = Any()

    private fun TestScope.manager() = WakeLockManagerImpl(
        eventDispatcher = sink,
        coroutineScope = backgroundScope,
        dispatchers = SageDispatchers(background, background, background, main),
        stringProvider = FakeStringProvider.ids(),
    )

    @Test
    fun `the timer's events reach the sink on main, ten minutes apart`() = runTest(background) {
        val manager = manager()

        launch(background) { manager.keepScreenOn(ownerA) }
        runCurrent()
        assertEquals(listOf<SageEvent>(SageEvent.ScreenOnTimerStarted), sink.sent)

        advanceTimeBy(WakeLockManagerImpl.DURATION_SCREEN_ON - 1.milliseconds)
        runCurrent()
        assertEquals(listOf<SageEvent>(SageEvent.ScreenOnTimerStarted), sink.sent)

        advanceTimeBy(2.milliseconds)
        runCurrent()
        assertEquals(3, sink.sent.size, "sent: ${sink.sent}")
        assertEquals(SageEvent.ScreenOnTimerEnded(reason = "Expired"), sink.sent[1])
        assertIs<SageEvent.ShowSnackbar>(sink.sent[2])
        assertEquals(listOf(true, true, true), sink.onMain)
    }

    @Test
    fun `A releasing after B kept neither ends nor cancels B's timer`() = runTest(background) {
        val manager = manager()

        launch(background) { manager.keepScreenOn(ownerA) }
        runCurrent()
        launch(background) { manager.keepScreenOn(ownerB) }
        runCurrent()
        launch(background) { manager.allowScreenOff(ownerA) }
        runCurrent()

        assertEquals(
            listOf<SageEvent>(SageEvent.ScreenOnTimerStarted, SageEvent.ScreenOnTimerStarted),
            sink.sent,
            "A's release ended B's lock: ${sink.sent}",
        )
        assertEquals(listOf(true, true), sink.onMain)

        advanceTimeBy(WakeLockManagerImpl.DURATION_SCREEN_ON + 1.milliseconds)
        runCurrent()
        assertEquals(4, sink.sent.size, "B's timer was cancelled: ${sink.sent}")
        assertEquals(SageEvent.ScreenOnTimerEnded(reason = "Expired"), sink.sent[2])
        assertIs<SageEvent.ShowSnackbar>(sink.sent[3])
    }

    @Test
    fun `releasing the current owner turns the screen off from a background thread, once`() = runTest(background) {
        val manager = manager()

        launch(background) { manager.keepScreenOn(ownerA) }
        runCurrent()
        launch(background) { manager.keepScreenOn(ownerB) }
        runCurrent()
        launch(background) { manager.allowScreenOff(ownerB) }
        runCurrent()

        assertEquals(
            listOf<SageEvent>(
                SageEvent.ScreenOnTimerStarted,
                SageEvent.ScreenOnTimerStarted,
                SageEvent.ScreenOnTimerEnded(reason = "Disabled"),
            ),
            sink.sent,
        )
        assertEquals(listOf(true, true, true), sink.onMain)

        launch(background) { manager.allowScreenOff(ownerB) }
        runCurrent()
        assertEquals(3, sink.sent.size, "a second release sent another end: ${sink.sent}")

        // B's release dropped B as owner, so A's late release does nothing either.
        launch(background) { manager.allowScreenOff(ownerA) }
        runCurrent()
        assertEquals(3, sink.sent.size, "a stale owner released the lock: ${sink.sent}")
    }

    @Test
    fun `the snackbar action restarts the expired timer for the owner still shown`() = runTest(background) {
        val manager = manager()

        launch(background) { manager.keepScreenOn(ownerA) }
        runCurrent()
        advanceTimeBy(WakeLockManagerImpl.DURATION_SCREEN_ON + 1.milliseconds)
        runCurrent()
        assertEquals(3, sink.sent.size, "sent: ${sink.sent}")

        launch(background) { manager.sendAction(SageAction.KeepScreenOnSnackCtaClicked) }
        runCurrent()
        assertEquals(4, sink.sent.size, "the snackbar action did not restart: ${sink.sent}")
        assertEquals(SageEvent.ScreenOnTimerStarted, sink.sent[3])

        advanceTimeBy(WakeLockManagerImpl.DURATION_SCREEN_ON + 1.milliseconds)
        runCurrent()
        assertEquals(SageEvent.ScreenOnTimerEnded(reason = "Expired"), sink.sent[4])

        // Releasing after the timer expired drops the owner without reporting another end.
        launch(background) { manager.allowScreenOff(ownerA) }
        runCurrent()
        assertEquals(6, sink.sent.size, "release after expiry sent another event: ${sink.sent}")

        // With the owner dropped, the snackbar action no longer restarts the timer.
        launch(background) { manager.sendAction(SageAction.KeepScreenOnSnackCtaClicked) }
        runCurrent()
        assertEquals(6, sink.sent.size, "the snackbar action restarted after release: ${sink.sent}")
        assertEquals(List(sink.sent.size) { true }, sink.onMain)
    }
}

/** Runs each block on [delegate] and tells whether a block of its own is running right now. */
private class FlaggingDispatcher(private val delegate: CoroutineDispatcher) : CoroutineDispatcher() {
    var running = false
        private set

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        delegate.dispatch(context) {
            running = true
            try {
                block.run()
            } finally {
                running = false
            }
        }
    }
}

/** Records each event sent and whether it arrived on [main]. */
private class MainRecordingEventDispatcher(private val main: FlaggingDispatcher) : EventDispatcher {
    val sent = mutableListOf<SageEvent>()
    val onMain = mutableListOf<Boolean>()

    override val sendEvent: (SageEvent) -> Unit = {
        sent += it
        onMain += main.running
    }

    override fun addEventSink(sink: EventSink) = Unit

    override fun removeEventSink(sink: EventSink) = Unit
}

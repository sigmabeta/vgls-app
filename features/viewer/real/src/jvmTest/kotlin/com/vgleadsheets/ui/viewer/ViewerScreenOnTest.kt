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
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.storage.common.Storage
import net.sigmabeta.sage.testing.FakeStorage
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** The viewer asks for the shared screen-on lock with its own owner token, and only while shown. */
@OptIn(ExperimentalCoroutinesApi::class)
class ViewerScreenOnTest {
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
    fun `closing viewer A after viewer B opened leaves B holding the screen on`() = runTest(dispatcher) {
        val wakeLock = RecordingWakeLockManager()
        val a = viewer(songId = 1L, wakeLock = wakeLock)
        val b = viewer(songId = 2L, wakeLock = wakeLock)

        a.sendAction(SageAction.Resume)
        runCurrent()
        b.sendAction(SageAction.Resume)
        runCurrent()
        val ownerB = wakeLock.currentOwner
        assertSame(wakeLock.keepOwners.last(), ownerB)

        a.sendEvent(SageEvent.NavigateSuccessTo("home"))
        runCurrent()
        a.sendAction(SageAction.Pause)
        runCurrent()
        val store = ViewModelStore()
        store.put("viewer-a", a)
        store.clear()
        runCurrent()

        assertSame(ownerB, wakeLock.currentOwner, "A switched off B's screen-on lock")

        b.sendAction(SageAction.Pause)
        runCurrent()
        assertNull(wakeLock.currentOwner, "B's release did not switch the lock off")
    }

    @Test
    fun `the screen-on lock is taken when the setting loads before Resume`() = runTest(dispatcher) {
        val storage = DelayedKeepScreenOnStorage().apply { load(true) }
        val wakeLock = RecordingWakeLockManager()
        val viewer = viewer(songId = 1L, wakeLock = wakeLock, storage = storage)

        runCurrent()
        assertEquals(true, viewer.uiState.value.keepScreenOn)
        assertFalse(wakeLock.isOn, "a viewer that is not resumed took the lock")

        viewer.sendAction(SageAction.Resume)
        runCurrent()
        assertTrue(wakeLock.isOn, "the lock was not taken when Resume followed the setting")
        assertEquals(1, wakeLock.keeps)
    }

    @Test
    fun `the screen-on lock is taken when the setting loads after Resume`() = runTest(dispatcher) {
        val storage = DelayedKeepScreenOnStorage()
        val wakeLock = RecordingWakeLockManager()
        val viewer = viewer(songId = 1L, wakeLock = wakeLock, storage = storage)

        viewer.sendAction(SageAction.Resume)
        runCurrent()
        assertNull(viewer.uiState.value.keepScreenOn)
        assertFalse(wakeLock.isOn)

        storage.load(true)
        runCurrent()
        assertTrue(wakeLock.isOn, "the lock was not taken when the setting arrived after Resume")
        assertEquals(1, wakeLock.keeps)
    }

    @Test
    fun `taps while the viewer is closing do not take the screen-on lock`() = runTest(dispatcher) {
        val storage = DelayedKeepScreenOnStorage().apply { load(true) }
        val wakeLock = RecordingWakeLockManager()
        val viewer = viewer(songId = 1L, wakeLock = wakeLock, storage = storage)
        viewer.sendAction(SageAction.Resume)
        runCurrent()
        assertTrue(wakeLock.isOn)
        val keepsBefore = wakeLock.keeps

        viewer.sendEvent(SageEvent.NavigateSuccessTo("home"))
        runCurrent()
        assertNull(wakeLock.currentOwner)
        viewer.sendAction(Action.ScreenClicked)
        viewer.sendAction(Action.PrevButtonClicked)
        runCurrent()

        assertEquals(keepsBefore, wakeLock.keeps, "a closing viewer took the lock on a tap")
        assertNull(wakeLock.currentOwner)
    }

    private fun TestScope.viewer(
        songId: Long,
        wakeLock: RecordingWakeLockManager,
        storage: Storage = FakeStorage(),
    ) = viewerViewModel(
        dispatcher = dispatcher,
        args = ViewerArgs.Sheet(songId = songId, page = 0L),
        timerScale = TimerScale.Identity,
        songs = listOf(testSong(songId, name = "Song $songId", pageCount = 1)),
        wakeLockManager = wakeLock,
        storage = storage,
    )
}

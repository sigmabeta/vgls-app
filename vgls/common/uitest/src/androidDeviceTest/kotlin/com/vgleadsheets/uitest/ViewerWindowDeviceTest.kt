@file:OptIn(ExperimentalTestApi::class)

package com.vgleadsheets.uitest

import android.app.Activity
import android.view.WindowManager
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.vgleadsheets.model.Song
import com.vgleadsheets.uitest.harness.DeviceWakeLock
import kotlin.test.Test

/**
 * What the viewer and the Setlist reader do to the Activity's own window, which only a device has:
 * the system bars hide with the app bars, come back on a tap and on leaving, and the screen is kept on
 * while a Sheet is open.
 */
class ViewerWindowDeviceTest {
    @Test
    fun theSystemBarsHideInTheViewerAndReturn() = runLaunchedViewerTest(page = 0) { song ->
        assertSystemBarsHideAndReturn(song)
    }

    @Test
    fun theSystemBarsHideInTheSetlistReaderAndReturn() = runVglsUiTest {
        assertSystemBarsHideAndReturn(readASetlist())
    }

    @Test
    fun theScreenIsKeptOnWhileTheViewerIsOpen() = runVglsUiTest {
        bindActivity()
        openViewer(songWith { it.pageCount > 0 }, page = 0)
        assertScreenIsKeptOnUntilBack()
    }

    @Test
    fun theScreenIsKeptOnWhileTheSetlistReaderIsOpen() = runVglsUiTest {
        bindActivity()
        readASetlist()
        assertScreenIsKeptOnUntilBack()
    }

    private fun VglsUiTest.readASetlist(): Song {
        val (first, second) = distinctSongs(2)
        openSetlistOf(first, second)
        readEntry(first)
        return first
    }

    private fun VglsUiTest.assertSystemBarsHideAndReturn(song: Song) {
        await("the system bars hide with the app bars") { !statusBarIsVisible() }

        // Held, so the bars' own timer can't hide them again before they have been seen.
        holdTheAppBars()
        ui.onNode(hasContentDescription(pageDescription(song, page = 0))).performTouchInput { click() }
        await("a tap brings the system bars back") { statusBarIsVisible() }
        ui.runOnUiThread { graph.chromeHold.release() }
        await("the system bars hide again") { !statusBarIsVisible() }

        goBack()
        await("leaving brings the system bars back") { statusBarIsVisible() }
    }

    private fun VglsUiTest.assertScreenIsKeptOnUntilBack() {
        await("the screen is kept on while a Sheet is open") { screenIsKeptOn() }
        goBack()
        await("the screen may sleep after leaving") { !screenIsKeptOn() }
    }

    private fun VglsUiTest.bindActivity() = ui.runOnUiThread {
        (graph as DeviceWakeLock).screenOnSwitch.bindActivity(resumedActivity())
    }

    /** Waits until [condition], read on the main thread, holds; the system changes a window in its own time. */
    private fun VglsUiTest.await(what: String, condition: () -> Boolean) {
        try {
            ui.waitUntil(timeoutMillis = WINDOW_TIMEOUT_MS) { ui.runOnUiThread(condition) }
        } catch (timeout: ComposeTimeoutException) {
            throw AssertionError("Timed out waiting until $what", timeout)
        }
    }

    private fun resumedActivity(): Activity =
        ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).single()

    private fun statusBarIsVisible(): Boolean = ViewCompat.getRootWindowInsets(resumedActivity().window.decorView)
        ?.isVisible(WindowInsetsCompat.Type.statusBars()) == true

    private fun screenIsKeptOn(): Boolean =
        resumedActivity().window.attributes.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0

    private companion object {
        const val WINDOW_TIMEOUT_MS = 10_000L
    }
}

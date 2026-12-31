@file:OptIn(ExperimentalTestApi::class)

package com.vgleadsheets.uitest

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import com.vgleadsheets.nav.SystemUiVisibility
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import net.sigmabeta.sage.appcomm.SageEvent

/** A tap on the page of a Sheet that can't be opened brings the app bars back, as a tap on a Sheet does. */
class ViewerErrorTapTest {
    @Test
    fun aTapOnAFailedSheetShowsTheAppBarsOnce() = runLaunchedViewerTest(
        page = 0,
        // Once for the link and once for the tap, which also retries.
        setUp = { sheetDecoderSource.failNextOpens(count = 2) },
        awaitSheet = false,
    ) {
        assertATapOnTheErrorShowsTheAppBarsOnce()
    }

    @Test
    fun aTapOnASetlistsFailedSheetShowsTheAppBarsOnce() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        failNextSheetOpensOf(middle)
        readEntry(first)
        repeat(2) { pressViewerKey(ViewerKey.RIGHT) }

        assertATapOnTheErrorShowsTheAppBarsOnce()
    }

    private fun VglsUiTest.assertATapOnTheErrorShowsTheAppBarsOnce() {
        waitForContent(SHEET_NOT_LOADED)
        awaitChromeHidden()
        val shows = AtomicInteger()
        graph.eventDispatcher.addEventSink { if (it is SageEvent.ShowUiChrome) shows.incrementAndGet() }

        // Held, so the bars' own timer can't hide them again before they have been read.
        holdTheAppBars()
        ui.onNodeWithText(SHEET_NOT_LOADED).performTouchInput { click() }
        ui.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            navViewModel?.uiState?.value?.visibility == SystemUiVisibility.VISIBLE
        }

        // Longer than the wait for a double tap, after which a tap left to the strip would count too.
        ui.mainClock.advanceTimeBy(DOUBLE_TAP_WAIT_MS)
        ui.waitForIdle()
        assertEquals(1, shows.get(), "times the tap asked for the app bars")
    }

    private companion object {
        const val SHEET_NOT_LOADED = "Could not load this sheet. Click here to try again."
        const val DOUBLE_TAP_WAIT_MS = 1_000L
        const val LOAD_TIMEOUT_MS = 10_000L
    }
}

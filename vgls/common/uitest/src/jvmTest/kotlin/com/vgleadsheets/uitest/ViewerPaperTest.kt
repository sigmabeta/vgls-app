@file:OptIn(ExperimentalTestApi::class)

package com.vgleadsheets.uitest

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import com.vgleadsheets.model.Song
import net.sigmabeta.sage.ui.paper.PagePaper
import net.sigmabeta.sage.ui.paper.paperColor
import kotlin.math.abs
import kotlin.test.Test
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * A Sheet is drawn on the paper chosen in the settings, and changes with it while it is open. The
 * test's Pages are one flat light grey, which counts as a scan's paper, so a Page shows the chosen
 * paper alone. Black is also what is behind a Page, and shows while the strip draws it again, so a
 * colour must hold for a while to count, and each spec ends on a paper that isn't black.
 */
class ViewerPaperTest {
    @Test
    fun aSheetIsDrawnOnTheChosenPaper() = runLaunchedViewerTest(page = 0) { song ->
        assertPaperFollowsTheSetting(song)
    }

    @Test
    fun aSetlistsSheetsAreDrawnOnTheChosenPaper() = runVglsUiTest {
        val (first, second) = distinctSongs(2)
        openSetlistOf(first, second)
        readEntry(first)

        assertPaperFollowsTheSetting(first)
    }

    private fun VglsUiTest.assertPaperFollowsTheSetting(song: Song) {
        listOf(PagePaper.LIGHT, PagePaper.DARK, PagePaper.GENTLE).forEach { paper ->
            graph.sheetColorManager.setSheetColorMode(paper)
            awaitPageColour(song, paper)
        }
    }

    /** Waits until the middle of [song]'s first Page, clear of the Turn buttons, stays [paper]'s colour. */
    private fun VglsUiTest.awaitPageColour(song: Song, paper: PagePaper) {
        var seen: Color? = null
        var since: TimeMark? = null
        try {
            ui.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
                val page = ui.onNode(hasContentDescription(pageDescription(song, page = 0))).captureToImage()
                val colour = page.toPixelMap()[page.width / 2, page.height / 2]
                seen = colour
                since = if (colour.isNear(paper.paperColor)) since ?: TimeSource.Monotonic.markNow() else null
                since?.let { it.elapsedNow() >= HOLD } == true
            }
        } catch (timeout: ComposeTimeoutException) {
            throw AssertionError("The Page should be on $paper paper (${paper.paperColor}), was $seen", timeout)
        }
    }

    private fun Color.isNear(other: Color) =
        maxOf(abs(red - other.red), abs(green - other.green), abs(blue - other.blue)) < TOLERANCE

    private companion object {
        const val LOAD_TIMEOUT_MS = 10_000L

        /** Longer than the strip takes to draw a Page again. */
        val HOLD = 1.seconds

        /** A rounding step or two of a channel, out of 1. */
        const val TOLERANCE = 0.02f
    }
}

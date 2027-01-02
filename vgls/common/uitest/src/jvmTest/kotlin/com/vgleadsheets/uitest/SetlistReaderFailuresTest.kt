package com.vgleadsheets.uitest

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import kotlin.test.Test
import kotlin.test.assertEquals
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.components.ImageNameCaptionListModel

/**
 * A Setlist entry whose Sheet can't be opened: Retry opens it, also as the app bars hide; a tap
 * aimed at Skip as the bars hide never retries it; Skip leaves the entry out for the rest of the
 * pass; and unknown entries are skipped or open once their Song returns.
 */
class SetlistReaderFailuresTest {
    /**
     * Waits until the only node showing [text] is shown and records where its middle is, then starts
     * hiding the app bars held by [holdTheAppBars] and, as soon as they have slid far enough for the
     * node to have left that place, taps there, as a reader would who aimed at the button a moment
     * too late.
     */
    @OptIn(ExperimentalTestApi::class)
    private fun VglsUiTest.tapWhereWasOnceTheHidingAppBarsMoveIt(text: String) {
        waitForContent(text)
        fun bounds() = scene.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
        val was = bounds().center
        scene.mainClock.autoAdvance = false
        try {
            scene.runOnUiThread {
                graph.chromeHold.release()
                graph.eventDispatcher.sendEvent(SageEvent.HideUiChrome)
            }
            val giveUpAt = scene.mainClock.currentTime + HIDE_LIMIT_MS
            while (bounds().contains(was)) {
                check(scene.mainClock.currentTime < giveUpAt) { "$text never left $was as the app bars hid" }
                scene.mainClock.advanceTimeByFrame()
            }
            val root = scene.onRoot().fetchSemanticsNode().boundsInRoot
            scene.onRoot().performTouchInput { click(was - root.topLeft) }
        } finally {
            scene.mainClock.autoAdvance = true
        }
        scene.waitForIdle()
    }

    @Test
    fun retryingAFailedSheetOpensItOnceTheFetchSucceeds() = runVglsUiTest {
        val (first, middle, _) = threeSongs()
        openSetlistOf(first, middle)

        failNextSheetOpens()
        clickItem<ImageNameCaptionListModel>(first.name)
        assertExistsWhenShown(SHEET_NOT_LOADED)
        assertPageInStrip(middle, page = 0)
        val middleOpens = sheetOpensOf(middle).size

        // Wait for the app bars to hide and the viewer to stop resizing before tapping Retry, so the
        // click is aimed at Retry where it settles. A press held across the hide still reaches the
        // button it started on; a tap at the old position could land on the retry background instead.
        awaitViewerSettled()
        clickWhenShown(RETRY)

        awaitViewer(first, page = 0)
        assertViewerFocusedPage(0)
        // The same strip: the next Sheet is still open in it (off screen to the right), never opened again.
        assertPageInStrip(middle, page = 0)
        assertEquals(middleOpens, sheetOpensOf(middle).size, "opens of the next Sheet")
    }

    @Test
    fun retryingAsTheAppBarsHideStillOpensTheSheetOnItsPage1() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        holdTheAppBars()
        failNextSheetOpensOf(middle)
        clickItem<ImageNameCaptionListModel>(middle.name)
        assertExistsWhenShown(SHEET_NOT_LOADED)

        // Retry tapped a few frames after the bars start to hide, while they are still sliding away.
        clickWhileTheAppBarsHide(RETRY, frames = FRAMES_INTO_THE_HIDE)

        awaitViewer(middle, page = 0)
        assertViewerFocusedPage(0)
        // Exactly where opening the entry places its Page 1, between the Sheets either side of it.
        assertPageCentred(middle, page = 0)
    }

    @Test
    fun aTapAimedAtSkipAsTheAppBarsHideNeverRetries() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        holdTheAppBars()
        failNextSheetOpensOf(middle)
        clickItem<ImageNameCaptionListModel>(middle.name)
        assertExistsWhenShown(SHEET_NOT_LOADED)
        assertExistsWhenShown(SKIP)
        val opens = sheetOpensOf(middle).size

        // Tapped where Skip was, once the hiding bars have moved Skip away: the tap lands on the error
        // page behind it. It must not retry the Sheet.
        tapWhereWasOnceTheHidingAppBarsMoveIt(SKIP)
        assertEquals(opens, sheetOpensOf(middle).size, "a tap aimed at Skip retried the failed Sheet")
        assertExistsWhenShown(SHEET_NOT_LOADED)

        clickWhenShown(SKIP)
        awaitViewer(last, page = 0)
    }

    @Test
    fun skippingAFailedEntryMovesOnAndLeavesItOutOfTheRestOfThePass() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        // The reader opens the next entry's Sheet ahead of reaching it, so it fails from the start.
        failNextSheetOpensOf(middle)
        readEntry(first)
        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(first, page = 1)

        pressViewerKey(ViewerKey.RIGHT)
        assertExistsWhenShown(SHEET_NOT_LOADED)

        clickWhenShown(SKIP)
        awaitViewer(last, page = 0)

        // Back across the boundary omits the entry skipped for this pass.
        pressViewerKey(ViewerKey.LEFT)
        awaitViewer(first, page = 1)

        // Leaving the reader forgets the skip: a fresh pass opens the entry again.
        pressViewerKey(ViewerKey.ESCAPE)
        readEntry(middle)
    }

    @Test
    fun aTappedEntryThatWasUnknownOpensOnceItsSongReturns() = runVglsUiTest {
        val (first, second, _) = threeSongs()
        val (setlistId, entries) = saveSetlistWithEntries(first, second)
        val tapped = entries.single { it.songId == second.id }
        forgetSong(second)

        navigateToSetlistReader(setlistId, tapped.id)
        assertExistsWhenShown(SONG_NOT_FOUND)

        rememberSong(second)

        awaitViewer(second, page = 0)
    }

    @Test
    fun turnsSkipAnUnknownEntryInBothDirections() = runVglsUiTest {
        val (first, unknown, last) = threeSongs()
        openSetlistOf(first, unknown, last)
        forgetSong(unknown)

        readEntry(first)
        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(first, page = 1)
        pressViewerKey(ViewerKey.RIGHT)
        awaitViewer(last, page = 0)

        pressViewerKey(ViewerKey.LEFT)
        awaitViewer(first, page = 1)
    }

    @Test
    fun theSetlistsEndsLandOnTheFirstAndLastKnownEntries() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        forgetSong(first)
        forgetSong(last)

        readEntry(middle)
        assertViewerButtonEnabled(ViewerButton.PREVIOUS, enabled = false)
        pressViewerKey(ViewerKey.LEFT)
        assertPageFullyVisible(middle, page = 0)
        assertViewerFocusedPage(0)

        repeat(2) { pressViewerKey(ViewerKey.RIGHT) }
        assertPageFullyVisible(middle, page = 2)
        assertViewerButtonEnabled(ViewerButton.NEXT, enabled = false)
        pressViewerKey(ViewerKey.RIGHT)
        assertViewerFocusedPage(2)
    }

    private companion object {
        const val SHEET_NOT_LOADED = "Could not load this sheet. Click here to try again."
        const val SONG_NOT_FOUND = "Could not find this song. Try again later."
        const val RETRY = "Retry"
        const val SKIP = "Skip"

        /** How many frames into the app bars' hide animation a tap lands: well before it ends. */
        const val FRAMES_INTO_THE_HIDE = 5

        /** On the test's clock, far longer than the app bars take to hide. */
        const val HIDE_LIMIT_MS = 2_000L
    }
}

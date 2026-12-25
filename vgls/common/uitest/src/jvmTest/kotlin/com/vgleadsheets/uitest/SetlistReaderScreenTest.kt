package com.vgleadsheets.uitest

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.vgleadsheets.model.Part
import com.vgleadsheets.model.Song
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.components.ImageNameCaptionListModel
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The reader opened from a Setlist entry: it opens the entry's Sheet on Page 1, and the same Turn
 * controls that move through a Sheet carry on into the next or previous entry's Sheet, stopping at the
 * Setlist's ends. The desktop window shows one Page at a time, so a Sheet of n Pages Turns n - 1 times
 * before its boundary.
 */
class SetlistReaderScreenTest {
    /** Three uniquely named Songs: the first and last with two Pages, the middle one with three. */
    private fun VglsUiTest.threeSongs(): Triple<Song, Song, Song> {
        val (first, middle, last) = distinctSongs(3)
        return Triple(withPages(first, count = 2), withPages(middle, count = 3), withPages(last, count = 2))
    }

    private fun VglsUiTest.openSetlistOf(vararg songs: Song) {
        val (setlistId, _) = saveSetlistWithEntries(*songs)
        openSetlist(setlistId)
        waitForContent(songs.first().name)
    }

    /**
     * Waits until the only node showing [text] is shown and records where it is, then starts hiding
     * the app bars held by [holdTheAppBars] and, [frames] frames into their animation, taps that
     * place as a reader would tap the button just as the bars go and it moves away.
     */
    @OptIn(ExperimentalTestApi::class)
    private fun VglsUiTest.tapWhereWasWhileTheAppBarsHide(text: String, frames: Int) {
        waitForContent(text)
        val was = scene.onNodeWithText(text).fetchSemanticsNode().boundsInRoot
        scene.mainClock.autoAdvance = false
        try {
            scene.runOnUiThread {
                graph.chromeHold.release()
                graph.eventDispatcher.sendEvent(SageEvent.HideUiChrome)
            }
            repeat(frames) { scene.mainClock.advanceTimeByFrame() }
            val root = scene.onRoot().fetchSemanticsNode().boundsInRoot
            scene.onRoot().performTouchInput {
                click(Offset(was.center.x - root.left, was.center.y - root.top))
            }
        } finally {
            scene.mainClock.autoAdvance = true
        }
        scene.waitForIdle()
    }

    @Test
    fun tappingAnEntryOpensItsSheetOnPage1() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)

        readEntry(middle)

        assertPageFullyVisible(middle, page = 0)
        assertViewerFocusedPage(0)
        assertPageCentred(middle, page = 0)
    }

    @Test
    fun theNextButtonAtTheEndOfASheetOpensTheNextEntryOnPage1() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readEntry(first)

        clickViewerButton(ViewerButton.NEXT)
        assertPageFullyVisible(first, page = 1)
        clickViewerButton(ViewerButton.NEXT)

        awaitViewer(middle, page = 0)
        assertViewerFocusedPage(0)
    }

    @Test
    fun theForwardKeysAtTheEndOfASheetOpenTheNextEntryOnPage1() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readEntry(first)

        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(first, page = 1)
        pressViewerKey(ViewerKey.RIGHT)
        awaitViewer(middle, page = 0)

        pressViewerKey(ViewerKey.PAGE_DOWN)
        pressViewerKey(ViewerKey.PAGE_DOWN)
        assertPageFullyVisible(middle, page = 2)
        pressViewerKey(ViewerKey.PAGE_DOWN)
        awaitViewer(last, page = 0)
    }

    @Test
    fun twoForwardKeysAtOnceAtTheEndOfASheetTurnTwiceAsWithinASheet() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readEntry(first)
        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(first, page = 1)

        // Both presses reach the strip before the first Turn has landed: the second counts from
        // where the first lands, across the boundary as inside a Sheet.
        pressViewerKey(ViewerKey.RIGHT, times = 2)

        assertPageFullyVisible(middle, page = 1)
        assertViewerFocusedPage(1)
        assertViewerButtonEnabled(ViewerButton.PREVIOUS, enabled = true)
    }

    @Test
    fun thePreviousButtonAtTheStartOfASheetOpensThePreviousEntryOnItsLastPage() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readEntry(last)

        clickViewerButton(ViewerButton.PREVIOUS)

        awaitViewer(middle, page = 2)
        assertViewerFocusedPage(2)
    }

    @Test
    fun theBackwardKeysAtTheStartOfASheetOpenThePreviousEntryOnItsLastPage() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readEntry(middle)

        pressViewerKey(ViewerKey.LEFT)
        awaitViewer(first, page = 1)

        pressViewerKey(ViewerKey.PAGE_UP)
        assertPageFullyVisible(first, page = 0)
        assertViewerFocusedPage(0)
    }

    @Test
    fun theReaderStopsAtTheStartOfTheSetlist() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readEntry(first)

        assertViewerButtonEnabled(ViewerButton.PREVIOUS, enabled = false)
        pressViewerKey(ViewerKey.LEFT)
        pressViewerKey(ViewerKey.PAGE_UP)

        assertPageFullyVisible(first, page = 0)
        assertViewerFocusedPage(0)
        assertViewerButtonEnabled(ViewerButton.NEXT, enabled = true)
    }

    @Test
    fun theReaderStopsAtTheEndOfTheSetlist() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readEntry(last)
        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(last, page = 1)

        assertViewerButtonEnabled(ViewerButton.NEXT, enabled = false)
        pressViewerKey(ViewerKey.RIGHT)
        pressViewerKey(ViewerKey.PAGE_DOWN)

        assertPageFullyVisible(last, page = 1)
        assertViewerFocusedPage(1)
        assertViewerButtonEnabled(ViewerButton.PREVIOUS, enabled = true)
    }

    @Test
    fun aKeyWhileZoomedAtASheetsEndOnlyResetsTheZoom() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readEntry(first)
        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(first, page = 1)

        zoomViewerIn()
        assertViewerButtonsShown(shown = false)
        pressViewerKey(ViewerKey.RIGHT)

        assertViewerButtonsShown(shown = true)
        assertPageFullyVisible(first, page = 1)
        assertViewerFocusedPage(1)

        // Unzoomed again, the same key carries on into the next entry.
        pressViewerKey(ViewerKey.RIGHT)
        awaitViewer(middle, page = 0)
    }

    @Test
    fun backReturnsToTheSetlistAndATapStartsAgainOnPage1() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readEntry(first)
        pressViewerKey(ViewerKey.RIGHT)
        pressViewerKey(ViewerKey.RIGHT)
        awaitViewer(middle, page = 0)
        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(middle, page = 1)

        pressViewerKey(ViewerKey.ESCAPE)

        assertImageNameCaptionItemDisplayed(first.name, first.gameName)
        assertImageNameCaptionItemDisplayed(last.name, last.gameName)
        // The same entry as before, by the same route: a fresh reader, not the one just left.
        readEntry(first)
        assertPageNotFullyVisible(middle, page = 1)
        assertViewerFocusedPage(0)
        assertViewerButtonEnabled(ViewerButton.PREVIOUS, enabled = false)
    }

    @Test
    fun aRepeatedSongKeepsEachOfItsPlacesInTheSetlist() = runVglsUiTest {
        val (repeated, middle, _) = threeSongs()
        openSetlistOf(repeated, middle, repeated)
        readEntry(middle)

        // Back into the first occurrence: there is still a Setlist after it.
        pressViewerKey(ViewerKey.LEFT)
        awaitViewer(repeated, page = 1)
        assertViewerButtonEnabled(ViewerButton.NEXT, enabled = true)

        // Forward through the middle entry into the second occurrence, the Setlist's last entry.
        pressViewerKey(ViewerKey.RIGHT)
        awaitViewer(middle, page = 0)
        pressViewerKey(ViewerKey.RIGHT)
        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(middle, page = 2)
        pressViewerKey(ViewerKey.RIGHT)
        awaitViewer(repeated, page = 0)
        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(repeated, page = 1)
        assertViewerButtonEnabled(ViewerButton.NEXT, enabled = false)
    }

    @Test
    fun eachEntryOpensInItsSongsAlternateOnLaunchAndAfterACrossing() = runVglsUiTest {
        val (first, second, _) = distinctSongs(3)
        val alternate = withPageCounts(first, pageCount = 2, altPageCount = 3)
        val alsoAlternate = withPageCounts(second, pageCount = 2, altPageCount = 4)
        selectAlternate(alternate)
        selectAlternate(alsoAlternate)
        openSetlistOf(alternate, alsoAlternate)

        readEntry(alternate)
        pressViewerKey(ViewerKey.RIGHT)
        pressViewerKey(ViewerKey.RIGHT)
        // Page 3 exists only in the alternate.
        assertPageFullyVisible(alternate, page = 2)

        pressViewerKey(ViewerKey.RIGHT)
        awaitViewer(alsoAlternate, page = 0)
        repeat(3) { pressViewerKey(ViewerKey.RIGHT) }
        assertPageFullyVisible(alsoAlternate, page = 3)
        assertViewerButtonEnabled(ViewerButton.NEXT, enabled = false)

        // Back across the boundary, onto the alternate's last Page.
        repeat(3) { pressViewerKey(ViewerKey.LEFT) }
        pressViewerKey(ViewerKey.LEFT)
        awaitViewer(alternate, page = 2)
        assertViewerFocusedPage(2)
    }

    @Test
    fun eachEntryOpensInTheSelectedPartOnLaunchAndAfterACrossing() = runVglsUiTest {
        val (first, second, _) = distinctSongs(3)
        val withLyrics = withPageCounts(first, pageCount = 2, lyricPageCount = 3)
        val noLyrics = withPageCounts(second, pageCount = 2, lyricPageCount = 0)
        selectPart(Part.VOCAL)
        openSetlistOf(withLyrics, noLyrics)

        readEntry(withLyrics)
        pressViewerKey(ViewerKey.RIGHT)
        pressViewerKey(ViewerKey.RIGHT)
        // Three lyric Pages, where Part C has two.
        assertPageFullyVisible(withLyrics, page = 2)

        pressViewerKey(ViewerKey.RIGHT)
        awaitViewer(noLyrics, page = 0)
        // No lyric Pages: Part C instead, with the banner that says so.
        assertExistsWhenShown(NO_LYRICS)
        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(noLyrics, page = 1)
        assertViewerButtonEnabled(ViewerButton.NEXT, enabled = false)
    }

    @Test
    fun theTitleFollowsTheEntryAcrossASheetBoundary() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readEntry(first)
        assertTapShowsTitle(first.name, "from ${first.gameName}")

        pressViewerKey(ViewerKey.RIGHT)
        pressViewerKey(ViewerKey.RIGHT)
        awaitViewer(middle, page = 0)
        assertTapShowsTitle(middle.name, "from ${middle.gameName}")
    }

    @Test
    fun theEntryAndFocusedPageSurviveTurningBetweenPortraitAndLandscape() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readEntry(first)
        pressViewerKey(ViewerKey.RIGHT)
        pressViewerKey(ViewerKey.RIGHT)
        awaitViewer(middle, page = 0)
        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(middle, page = 1)

        setWindowSize(width = PORTRAIT_WIDTH, height = PORTRAIT_HEIGHT)
        assertPageFullyVisible(middle, page = 1)
        assertViewerFocusedPage(1)

        setWindowSize(width = LANDSCAPE_WIDTH, height = LANDSCAPE_HEIGHT)
        assertPageFullyVisible(middle, page = 1)
        assertViewerFocusedPage(1)

        setWindowSize(width = PORTRAIT_WIDTH, height = PORTRAIT_HEIGHT)
        assertPageFullyVisible(middle, page = 1)
        assertPageNotFullyVisible(middle, page = 0)
        assertViewerFocusedPage(1)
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

        // Retry tapped a few frames after the bars start to hide, while the viewer still grows.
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

        // Tapped where Skip was a few frames into the hide: the page has moved Skip away, so the tap
        // lands on the error page behind it. It must not retry the Sheet.
        tapWhereWasWhileTheAppBarsHide(SKIP, frames = FRAMES_INTO_THE_HIDE)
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
        const val NO_LYRICS = "No lyrics available for this sheet."
        const val SHEET_NOT_LOADED = "Could not load this sheet. Click here to try again."
        const val SONG_NOT_FOUND = "Could not find this song. Try again later."
        const val RETRY = "Retry"
        const val SKIP = "Skip"

        /** How many frames into the app bars' hide animation a tap lands: well before it ends. */
        const val FRAMES_INTO_THE_HIDE = 5

        val PORTRAIT_WIDTH = 480.dp
        val PORTRAIT_HEIGHT = 700.dp
        val LANDSCAPE_WIDTH = 1000.dp
        val LANDSCAPE_HEIGHT = 560.dp
    }
}

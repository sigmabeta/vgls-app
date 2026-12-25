package com.vgleadsheets.uitest

import androidx.compose.ui.unit.dp
import com.vgleadsheets.model.Song
import net.sigmabeta.sage.components.ImageNameCaptionListModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The reader shows a Setlist as one strip of Sheets. In portrait, an unzoomed swipe past a Sheet's
 * edge carries on into the neighbouring entry's Sheet in the same gesture, and a zoomed pan stays
 * inside the Sheet. In landscape, the Sheets sit side by side with a small gap, and scrolling and
 * zoomed panning cross from one to the next. A Sheet that can't be opened shows Retry and Skip in its
 * place in the strip; R and S, and the strip's accessibility actions, reach them without taking the
 * keys from the strip.
 */
class SetlistStripScreenTest {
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

    /** Reads [song]'s entry, then turns the window to portrait and waits for the Sheet again. */
    private fun VglsUiTest.readInPortrait(song: Song) {
        readEntry(song)
        setWindowSize(width = PORTRAIT_WIDTH, height = PORTRAIT_HEIGHT)
        awaitViewer(song, page = 0)
    }

    /** Reads [song]'s entry, then turns the window to landscape and waits for the Sheet again. */
    private fun VglsUiTest.readInLandscape(song: Song) {
        readEntry(song)
        setWindowSize(width = LANDSCAPE_WIDTH, height = LANDSCAPE_HEIGHT)
        awaitViewer(song, page = 0)
    }

    /**
     * Reads [song]'s entry, then turns the window to a taller landscape that still shows the
     * neighbour's edge while Turning a Page at a time, and waits for the Sheet again.
     */
    private fun VglsUiTest.readInLandscapeByPage(song: Song) {
        readEntry(song)
        setWindowSize(width = LANDSCAPE_BY_PAGE_WIDTH, height = LANDSCAPE_BY_PAGE_HEIGHT)
        awaitViewer(song, page = 0)
    }

    @Test
    fun aPortraitSwipePastASheetsLastPageCarriesOnIntoTheNextEntrysPage1() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readInPortrait(first)
        swipeViewer(SwipeDirection.FORWARD)
        assertPageFullyVisible(first, page = 1)

        swipeViewer(SwipeDirection.FORWARD)

        assertPageFullyVisible(middle, page = 0)
        assertPageNotFullyVisible(first, page = 1)
        assertViewerFocusedPage(0)
        assertTapShowsTitle(middle.name, "from ${middle.gameName}")
    }

    @Test
    fun aPortraitSwipeBackPastASheetsFirstPageCarriesOnIntoThePreviousEntrysLastPage() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readInPortrait(middle)

        swipeViewer(SwipeDirection.BACKWARD)

        assertPageFullyVisible(first, page = 1)
        assertPageNotFullyVisible(middle, page = 0)
        assertViewerFocusedPage(1)
    }

    @Test
    fun aZoomedPortraitPanStopsAtTheSheetsEdge() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readInPortrait(first)
        swipeViewer(SwipeDirection.FORWARD)
        assertPageFullyVisible(first, page = 1)

        zoomViewerIn()
        assertViewerButtonsShown(shown = false)
        repeat(PANS_ACROSS_A_ZOOMED_SHEET) { swipeViewer(SwipeDirection.FORWARD) }

        assertPageNotOnScreen(middle, page = 0)
        assertViewerFocusedPage(1)
        assertViewerButtonsShown(shown = false)
    }

    @Test
    fun aPortraitSwipeStopsAtTheSetlistsEnds() = runVglsUiTest {
        val (first, last, _) = distinctSongs(3)
        val single = withPages(first, count = 1)
        val double = withPages(last, count = 2)
        openSetlistOf(single, double)
        readInPortrait(single)

        swipeViewer(SwipeDirection.BACKWARD)
        assertPageFullyVisible(single, page = 0)
        assertViewerFocusedPage(0)

        swipeViewer(SwipeDirection.FORWARD)
        assertPageFullyVisible(double, page = 0)
        swipeViewer(SwipeDirection.FORWARD)
        assertPageFullyVisible(double, page = 1)
        swipeViewer(SwipeDirection.FORWARD)

        assertPageFullyVisible(double, page = 1)
        assertViewerFocusedPage(1)
        assertViewerButtonEnabled(ViewerButton.NEXT, enabled = false)
    }

    @Test
    fun aPortraitSwipeCrossesIntoTheNextOccurrenceOfARepeatedSong() = runVglsUiTest {
        val (song, _, _) = distinctSongs(3)
        val repeated = withPages(song, count = 2)
        val (setlistId, entries) = saveSetlistWithEntries(repeated, repeated)
        navigateToSetlistReader(setlistId, entries.first().id)
        awaitViewer(repeated, page = 0)
        setWindowSize(width = PORTRAIT_WIDTH, height = PORTRAIT_HEIGHT)
        awaitViewer(repeated, page = 0)
        swipeViewer(SwipeDirection.FORWARD)
        assertViewerFocusedPage(1)

        swipeViewer(SwipeDirection.FORWARD)

        // The second occurrence's Page 1, with its own Page 2 still to come and then the Setlist's end.
        assertViewerFocusedPage(0)
        assertViewerButtonEnabled(ViewerButton.NEXT, enabled = true)
        swipeViewer(SwipeDirection.FORWARD)
        assertViewerFocusedPage(1)
        assertViewerButtonEnabled(ViewerButton.NEXT, enabled = false)
    }

    @Test
    fun aPortraitSwipeCrossesOverAnUnknownEntry() = runVglsUiTest {
        val (first, unknown, last) = threeSongs()
        openSetlistOf(first, unknown, last)
        forgetSong(unknown)
        readInPortrait(first)
        swipeViewer(SwipeDirection.FORWARD)
        assertPageFullyVisible(first, page = 1)

        swipeViewer(SwipeDirection.FORWARD)
        assertPageFullyVisible(last, page = 0)

        swipeViewer(SwipeDirection.BACKWARD)
        assertPageFullyVisible(first, page = 1)
    }

    @Test
    fun anEntrysAlternateSheetIsNeverOpenedAsItsRegularSheet() = runVglsUiTest {
        val (one, two, _) = distinctSongs(3)
        val first = withPages(one, count = 2)
        val alternate = withPageCounts(two, pageCount = 2, altPageCount = 3)
        selectAlternate(alternate)
        openSetlistOf(first, alternate)

        // The strip opens the next entry's Sheet while the first is read.
        readEntry(first)
        repeat(2) { pressViewerKey(ViewerKey.RIGHT) }
        awaitViewer(alternate, page = 0)

        val opens = sheetOpensOf(alternate)
        assertTrue(opens.isNotEmpty() && opens.all { it }, "opens of the Sheet as the alternate: $opens")
        assertReaderNeverResolvedRegularSheetOf(alternate)
    }

    @Test
    fun landscapeShowsTheNextSheetBesideTheFirstWithAGapBetweenThem() = runVglsUiTest {
        val (one, two, three) = distinctSongs(3)
        val first = withPages(one, count = 1)
        val second = withPages(two, count = 1)
        val third = withPages(three, count = 1)
        openSetlistOf(first, second, third)

        readInLandscape(first)

        assertPageFullyVisible(second, page = 0)
        val gap = spaceBetweenPages(first, 0, second, 0)
        assertTrue(gap > 4.dp && gap < 40.dp, "the gap between Sheets is $gap")
    }

    @Test
    fun landscapeScrollingAndTurningCrossIntoTheNextSheet() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readInLandscape(first)

        swipeViewer(SwipeDirection.FORWARD, durationMillis = SLOW_SWIPE_MS)
        assertPageOnScreen(middle, page = 0)

        // A Turn from wherever the scroll left the strip carries on through the middle Sheet.
        repeat(3) { pressViewerKey(ViewerKey.RIGHT) }
        assertPageOnScreen(last, page = 0)
    }

    @Test
    fun landscapeZoomedScrollingCrossesIntoTheNextSheetAndStaysZoomed() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readInLandscape(first)

        zoomViewerIn()
        assertViewerButtonsShown(shown = false)

        swipeViewerUntilOnScreen(middle, page = 0)

        assertViewerButtonsShown(shown = false)
    }

    @Test
    fun theEntryAndFocusedPageReachedBySwipingSurviveTurningToLandscapeAndBack() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        readInPortrait(first)
        repeat(3) { swipeViewer(SwipeDirection.FORWARD) }
        assertPageFullyVisible(middle, page = 1)

        setWindowSize(width = LANDSCAPE_WIDTH, height = LANDSCAPE_HEIGHT)
        assertPageFullyVisible(middle, page = 1)
        assertViewerFocusedPage(1)

        setWindowSize(width = PORTRAIT_WIDTH, height = PORTRAIT_HEIGHT)
        assertPageFullyVisible(middle, page = 1)
        assertPageNotFullyVisible(middle, page = 0)
        assertViewerFocusedPage(1)
        assertTapShowsTitle(middle.name, "from ${middle.gameName}")
    }

    @Test
    fun scrollingThroughALongSetlistKeepsOnlyAFewSheetsOpen() = runVglsUiTest {
        val songs = distinctSongs(3).map { withPages(it, count = 1) }
        val running = List(LONG_SETLIST) { songs[it % songs.size] }
        val (setlistId, entries) = saveSetlistWithEntries(*running.toTypedArray())
        navigateToSetlistReader(setlistId, entries.first().id)
        awaitViewer(songs.first(), page = 0)
        setWindowSize(width = LANDSCAPE_WIDTH, height = LANDSCAPE_HEIGHT)
        awaitViewer(songs.first(), page = 0)
        resetOpenSheetCount()

        // To the end and no further: swipes past it move nothing, and the spec has a minute to run in.
        swipeViewerToTheEnd(maxSwipes = LONG_SETLIST, durationMillis = SLOW_SWIPE_MS)

        assertViewerButtonEnabled(ViewerButton.NEXT, enabled = false)
        assertTrue(mostSheetsOpenAtOnce <= MOST_OPEN_SHEETS, "$mostSheetsOpenAtOnce Sheets were open at once")
    }

    @Test
    fun aSheetThatCantBeOpenedShowsRetryAndSkipInItsPlaceInTheStrip() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        failNextSheetOpensOf(middle)
        readInLandscapeByPage(first)

        repeat(2) { pressViewerKey(ViewerKey.RIGHT) }

        assertExistsWhenShown(SHEET_NOT_LOADED)
        assertExistsWhenShown(RETRY)
        assertExistsWhenShown(SKIP)
        // Still the strip: the previous entry's last Page sits beside the failed Sheet.
        assertPageOnScreen(first, page = 1)
    }

    @Test
    fun aSheetStillOpeningKeepsItsPlaceInTheStripUntilItOpens() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        val release = holdNextSheetOpenOf(middle)
        readInLandscapeByPage(first)

        repeat(2) { pressViewerKey(ViewerKey.RIGHT) }
        awaitSheetOpenStarted(middle)

        // Its place is kept, blank, beside the previous entry's last Page.
        assertPageNotInStrip(middle, page = 0)
        assertPageOnScreen(first, page = 1)

        release()

        awaitViewer(middle, page = 0)
        assertViewerFocusedPage(0)
        assertPageOnScreen(first, page = 1)
    }

    @Test
    fun retryOpensTheSheetInItsPlace() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        failNextSheetOpensOf(middle)
        readInLandscapeByPage(first)
        repeat(2) { pressViewerKey(ViewerKey.RIGHT) }
        assertExistsWhenShown(RETRY)
        val firstOpens = sheetOpensOf(first).size

        clickWhenShown(RETRY)

        awaitViewer(middle, page = 0)
        assertViewerFocusedPage(0)
        // The same strip: the previous Sheet is still beside it, never opened again.
        assertPageOnScreen(first, page = 1)
        assertEquals(firstOpens, sheetOpensOf(first).size, "opens of the previous Sheet")
    }

    @Test
    fun skipLeavesTheSheetOutAndLandsOnTheNextEntry() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        failNextSheetOpensOf(middle)
        readEntry(first)
        repeat(2) { pressViewerKey(ViewerKey.RIGHT) }

        clickWhenShown(SKIP)

        assertPageFullyVisible(last, page = 0)
        assertViewerFocusedPage(0)
        pressViewerKey(ViewerKey.LEFT)
        assertPageFullyVisible(first, page = 1)
        assertTapShowsTitle(first.name, "from ${first.gameName}")
    }

    @Test
    fun theRetryKeyOpensAFailedSheetAndTheTurnKeysStillTurn() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        failNextSheetOpensOf(middle)
        readEntry(first)
        // On a Sheet that opened, the shortcuts do nothing.
        pressViewerKey(ViewerKey.SKIP)
        pressViewerKey(ViewerKey.RETRY)
        assertViewerFocusedPage(0)
        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(first, page = 1)
        pressViewerKey(ViewerKey.RIGHT)
        assertExistsWhenShown(RETRY)

        pressViewerKey(ViewerKey.RETRY)

        awaitViewer(middle, page = 0)
        // The strip kept the keys: they Turn on through the Sheet and back over the boundary.
        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(middle, page = 1)
        assertViewerFocusedPage(1)
        repeat(2) { pressViewerKey(ViewerKey.LEFT) }
        assertPageFullyVisible(first, page = 1)
    }

    @Test
    fun theSkipKeyLeavesAFailedSheetOutAndTheTurnKeysStillTurn() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        failNextSheetOpensOf(middle)
        readEntry(first)
        repeat(2) { pressViewerKey(ViewerKey.RIGHT) }
        assertExistsWhenShown(SKIP)

        pressViewerKey(ViewerKey.SKIP)

        assertPageFullyVisible(last, page = 0)
        assertViewerFocusedPage(0)
        pressViewerKey(ViewerKey.PAGE_DOWN)
        assertPageFullyVisible(last, page = 1)
        repeat(2) { pressViewerKey(ViewerKey.PAGE_UP) }
        assertPageFullyVisible(first, page = 1)
    }

    @Test
    fun theStripOffersRetryAndSkipToScreenReadersOnlyOnAFailedSheet() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        failNextSheetOpensOf(middle)
        readEntry(first)
        assertStripAccessibilityActions()

        repeat(2) { pressViewerKey(ViewerKey.RIGHT) }
        assertExistsWhenShown(RETRY)
        assertStripAccessibilityActions(RETRY, SKIP)

        performStripAccessibilityAction(RETRY)

        awaitViewer(middle, page = 0)
        assertStripAccessibilityActions()
        pressViewerKey(ViewerKey.RIGHT)
        assertViewerFocusedPage(1)
    }

    @Test
    fun aScreenReadersSkipLeavesTheFailedSheetOut() = runVglsUiTest {
        val (first, middle, last) = threeSongs()
        openSetlistOf(first, middle, last)
        failNextSheetOpensOf(middle)
        readEntry(first)
        repeat(2) { pressViewerKey(ViewerKey.RIGHT) }
        assertStripAccessibilityActions(RETRY, SKIP)

        performStripAccessibilityAction(SKIP)

        assertPageFullyVisible(last, page = 0)
        assertViewerFocusedPage(0)
        assertStripAccessibilityActions()
        pressViewerKey(ViewerKey.LEFT)
        assertPageFullyVisible(first, page = 1)
    }

    @Test
    fun skippingTheOnlyReadableEntryEndsTheSetlist() = runVglsUiTest {
        val (only, unknown, _) = threeSongs()
        openSetlistOf(only, unknown)
        forgetSong(unknown)
        failNextSheetOpensOf(only)
        clickItem<ImageNameCaptionListModel>(only.name)

        clickWhenShown(SKIP)

        assertExistsWhenShown(SETLIST_ENDED)
    }

    private companion object {
        const val SHEET_NOT_LOADED = "Could not load this sheet. Click here to try again."
        const val SETLIST_ENDED = "Nothing left to read in this Setlist."
        const val RETRY = "Retry"
        const val SKIP = "Skip"

        /** Enough swipes to pan across a whole zoomed Sheet and well past it. */
        const val PANS_ACROSS_A_ZOOMED_SHEET = 8

        /** A slow swipe, so landscape's free scrolling barely flings. */
        const val SLOW_SWIPE_MS = 1_000L

        /** About the length of a long gig's Setlist. */
        const val LONG_SETLIST = 40

        /**
         * The most Sheets the reader may hold open at once: the focused one and its neighbours, the
         * ones on screen, and the two that left last.
         */
        const val MOST_OPEN_SHEETS = 8

        val PORTRAIT_WIDTH = 480.dp
        val PORTRAIT_HEIGHT = 700.dp
        val LANDSCAPE_WIDTH = 1000.dp
        val LANDSCAPE_HEIGHT = 560.dp
        val LANDSCAPE_BY_PAGE_WIDTH = 1000.dp
        val LANDSCAPE_BY_PAGE_HEIGHT = 700.dp
    }
}

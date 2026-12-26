package com.vgleadsheets.uitest

import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The reader's strip as the musician turns through it: in portrait, an unzoomed swipe past a Sheet's
 * edge carries on into the neighbouring entry's Sheet, a zoomed pan stays inside the Sheet, and the
 * Setlist's ends stop it; a repeated Song's next occurrence and an unknown entry are crossed too. In
 * landscape, scrolling and Turning cross into the next Sheet, and an entry's alternate Sheet is never
 * opened as its regular one.
 */
class SetlistStripTurningTest {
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

    private companion object {
        /** Enough swipes to pan across a whole zoomed Sheet and well past it. */
        const val PANS_ACROSS_A_ZOOMED_SHEET = 8
    }
}

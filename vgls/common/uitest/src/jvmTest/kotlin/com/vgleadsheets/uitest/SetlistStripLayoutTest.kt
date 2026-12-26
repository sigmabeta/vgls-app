package com.vgleadsheets.uitest

import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * The reader's strip layout: in landscape, Sheets sit side by side with a small gap between them,
 * zoomed scrolling crosses into the next Sheet, the entry and focused Page reached by swiping survive
 * turning between portrait and landscape, and a long Setlist keeps only a few Sheets open.
 */
class SetlistStripLayoutTest {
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

    private companion object {
        /** About the length of a long gig's Setlist. */
        const val LONG_SETLIST = 40

        /**
         * The most Sheets the reader may hold open at once: the focused one and its neighbours, the
         * ones on screen, and the two that left last.
         */
        const val MOST_OPEN_SHEETS = 8
    }
}

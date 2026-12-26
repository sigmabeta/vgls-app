package com.vgleadsheets.uitest

import kotlin.test.Test

/**
 * The reader's Turn controls across Setlist entries: the next and previous buttons and forward and
 * backward keys cross a Sheet's boundary into the neighbouring entry, the Setlist's ends stop them,
 * and a key while zoomed resets the zoom instead. The desktop window shows one Page at a time, so a
 * Sheet of n Pages Turns n - 1 times before its boundary.
 */
class SetlistReaderTurningTest {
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
}

package com.vgleadsheets.uitest

import kotlin.test.Test
import kotlin.test.assertEquals
import net.sigmabeta.sage.components.ImageNameCaptionListModel

/**
 * A Sheet that can't be opened shows Retry and Skip in its place in the strip; R and S and the
 * strip's accessibility actions reach them without taking the keys from the strip. A Sheet still
 * opening keeps its place until it opens.
 */
class SetlistStripFailuresTest {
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
        awaitChromeHidden()

        clickWhenShown(SKIP)

        assertExistsWhenShown(SETLIST_ENDED)
    }

    private companion object {
        const val SHEET_NOT_LOADED = "Could not load this sheet. Click here to try again."
        const val SETLIST_ENDED = "Nothing left to read in this Setlist."
        const val RETRY = "Retry"
        const val SKIP = "Skip"
    }
}

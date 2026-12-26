package com.vgleadsheets.uitest

import com.vgleadsheets.model.Part
import kotlin.test.Test

/**
 * The Setlist reader's entries: a repeated Song keeps each of its places, the title follows the
 * entry across a Sheet boundary, Back returns to the Setlist, and alternate or selected-part Sheets
 * and the focused Page survive turning between portrait and landscape.
 */
class SetlistReaderEntriesTest {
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

    private companion object {
        const val NO_LYRICS = "No lyrics available for this sheet."
    }
}

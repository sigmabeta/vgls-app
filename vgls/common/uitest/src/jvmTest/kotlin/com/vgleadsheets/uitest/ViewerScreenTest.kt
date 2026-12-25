package com.vgleadsheets.uitest

import com.vgleadsheets.model.Part
import com.vgleadsheets.model.Song
import kotlin.test.Test

/**
 * The viewer shows a Sheet in the page strip, over a flat-colour page image source with the song's
 * page count. The desktop window is wider than one Page but narrower than two, so one Page is fully
 * visible at a time, and a two-Page song (the most the fake catalogue has) can Turn once each way.
 */
class ViewerScreenTest {
    private fun VglsUiTest.twoPageSong(): Song = songWith { it.pageCount(Part.C.apiId, false) == 2 }

    @Test
    fun opensOnTheRequestedPage() = runLaunchedViewerTest(page = 1) { song ->
        assertPageFullyVisible(song, page = 1)
        assertPageNotFullyVisible(song, page = 0)
    }

    @Test
    fun aLinkPastTheLastPageOpensAndRecordsTheLastPage() = runLaunchedViewerTest(
        page = 5,
        landsOn = 1,
    ) { song ->
        assertPageFullyVisible(song, page = 1)
        assertViewerFocusedPage(1)
    }

    @Test
    fun arrowKeysTurnThePage() = runLaunchedViewerTest(page = 0) { song ->
        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(song, page = 1)

        pressViewerKey(ViewerKey.LEFT)
        assertPageFullyVisible(song, page = 0)
    }

    @Test
    fun theButtonsTurnThePage() = runLaunchedViewerTest(page = 0) { song ->
        clickViewerButton(ViewerButton.NEXT)
        assertPageFullyVisible(song, page = 1)

        clickViewerButton(ViewerButton.PREVIOUS)
        assertPageFullyVisible(song, page = 0)
    }

    @Test
    fun twoQuickTapsOnAButtonTurnTwiceAndDoNotZoom() = runVglsUiTest {
        val song = withPages(twoPageSong(), count = 4)
        openViewer(song, page = 0)

        doubleClickViewerButton(ViewerButton.NEXT)

        assertPageFullyVisible(song, page = 2)
        assertViewerFocusedPage(2)
        assertViewerButtonsShown(shown = true)
    }

    @Test
    fun theButtonsAreDisabledAtTheEnds() = runLaunchedViewerTest(page = 0) { song ->
        assertViewerButtonEnabled(ViewerButton.PREVIOUS, enabled = false)
        assertViewerButtonEnabled(ViewerButton.NEXT, enabled = true)

        pressViewerKey(ViewerKey.RIGHT)
        assertPageFullyVisible(song, page = 1)
        assertViewerButtonEnabled(ViewerButton.PREVIOUS, enabled = true)
        assertViewerButtonEnabled(ViewerButton.NEXT, enabled = false)
    }

    @Test
    fun draggingAcrossAButtonScrollsTheStrip() = runLaunchedViewerTest(page = 1) {
        dragAcrossViewerButton(ViewerButton.PREVIOUS)

        assertViewerFocusedPage(0)
    }

    @Test
    fun aKeyWhileZoomedOnlyResetsTheZoom() = runLaunchedViewerTest(page = 0) { song ->
        zoomViewerIn()
        assertViewerButtonsShown(shown = false)

        pressViewerKey(ViewerKey.RIGHT)

        assertViewerButtonsShown(shown = true)
        assertViewerFocusedPage(0)
        assertPageFullyVisible(song, page = 0)
    }

    @Test
    fun aSheetWithNoLyricsShowsTheBanner() = runLaunchedViewerTest(
        page = 0,
        awaitSheet = false,
    ) { seed ->
        val song = withoutLyrics(seed)
        selectPart(Part.VOCAL)

        awaitViewer(song, page = 0)
        assertExistsWhenShown(NO_LYRICS)
    }

    @Test
    fun theFocusedPageIsRecordedInTheViewerState() = runLaunchedViewerTest(page = 1) { song ->
        assertViewerFocusedPage(1)

        clickViewerButton(ViewerButton.PREVIOUS)

        assertPageFullyVisible(song, page = 0)
        assertViewerFocusedPage(0)
    }

    @Test
    fun aSheetThatFailsToOpenCanBeTappedToTryAgain() = runLaunchedViewerTest(
        page = 0,
        setUp = { sheetDecoderSource.failNextOpens(count = 1) },
        awaitSheet = false,
    ) { song ->
        assertExistsWhenShown(SHEET_NOT_LOADED)
        clickWhenShown(SHEET_NOT_LOADED)

        assertPageFullyVisible(song, page = 0)
    }

    @Test
    fun aSheetWhoseDocumentHasNoPagesShowsTheOpenErrorWithRetry() = runLaunchedViewerTest(
        page = 0,
        setUp = { seed ->
            sheetDecoderSource.readFromStore()
            sheetServer.pages[seed.filename] = 0
        },
        awaitSheet = false,
    ) {
        assertExistsWhenShown(SHEET_NOT_LOADED)
        assertExistsWhenShown(RETRY)
    }

    private companion object {
        const val RETRY = "Retry"
        const val SHEET_NOT_LOADED = "Could not load this sheet. Click here to try again."
        const val NO_LYRICS = "No lyrics available for this sheet."
    }
}

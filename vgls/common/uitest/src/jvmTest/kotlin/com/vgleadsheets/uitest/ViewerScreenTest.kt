package com.vgleadsheets.uitest

import com.vgleadsheets.model.Part
import com.vgleadsheets.model.Song
import com.vgleadsheets.uitest.harness.createTestAppGraph
import kotlin.test.Test

/**
 * The viewer shows a Sheet in the page strip, over a flat-colour page image source with the song's
 * page count. The desktop window is wider than one Page but narrower than two, so one Page is fully
 * visible at a time, and a two-Page song (the most the fake catalogue has) can Turn once each way.
 */
class ViewerScreenTest {
    private fun VglsUiTest.twoPageSong(): Song = songWith { it.pageCount(Part.C.apiId, false) == 2 }

    /** Waits for the viewer a launch link opened, and returns its Song. */
    private fun VglsUiTest.awaitLaunchedViewer(
        songId: Long,
        page: Int,
        landsOn: Int = page,
    ): Song {
        awaitRoute("songs/viewer/$songId/$page")
        val song = songWith { it.id == songId }
        awaitViewer(song, landsOn)
        return song
    }

    @Test
    fun opensOnTheRequestedPage() {
        val graph = createTestAppGraph()
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://songs/viewer/${seed.id}/1") {
            val song = awaitLaunchedViewer(seed.id, page = 1)

            assertPageFullyVisible(song, page = 1)
            assertPageNotFullyVisible(song, page = 0)
        }
    }

    @Test
    fun aLinkPastTheLastPageOpensAndRecordsTheLastPage() {
        val graph = createTestAppGraph()
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://songs/viewer/${seed.id}/5") {
            val song = awaitLaunchedViewer(seed.id, page = 5, landsOn = 1)

            assertPageFullyVisible(song, page = 1)
            assertViewerFocusedPage(1)
        }
    }

    @Test
    fun arrowKeysTurnThePage() {
        val graph = createTestAppGraph()
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://songs/viewer/${seed.id}/0") {
            val song = awaitLaunchedViewer(seed.id, page = 0)

            pressViewerKey(ViewerKey.RIGHT)
            assertPageFullyVisible(song, page = 1)

            pressViewerKey(ViewerKey.LEFT)
            assertPageFullyVisible(song, page = 0)
        }
    }

    @Test
    fun theButtonsTurnThePage() {
        val graph = createTestAppGraph()
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://songs/viewer/${seed.id}/0") {
            val song = awaitLaunchedViewer(seed.id, page = 0)

            clickViewerButton(ViewerButton.NEXT)
            assertPageFullyVisible(song, page = 1)

            clickViewerButton(ViewerButton.PREVIOUS)
            assertPageFullyVisible(song, page = 0)
        }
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
    fun theButtonsAreDisabledAtTheEnds() {
        val graph = createTestAppGraph()
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://songs/viewer/${seed.id}/0") {
            val song = awaitLaunchedViewer(seed.id, page = 0)

            assertViewerButtonEnabled(ViewerButton.PREVIOUS, enabled = false)
            assertViewerButtonEnabled(ViewerButton.NEXT, enabled = true)

            pressViewerKey(ViewerKey.RIGHT)
            assertPageFullyVisible(song, page = 1)
            assertViewerButtonEnabled(ViewerButton.PREVIOUS, enabled = true)
            assertViewerButtonEnabled(ViewerButton.NEXT, enabled = false)
        }
    }

    @Test
    fun draggingAcrossAButtonScrollsTheStrip() {
        val graph = createTestAppGraph()
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://songs/viewer/${seed.id}/1") {
            awaitLaunchedViewer(seed.id, page = 1)

            dragAcrossViewerButton(ViewerButton.PREVIOUS)

            assertViewerFocusedPage(0)
        }
    }

    @Test
    fun aKeyWhileZoomedOnlyResetsTheZoom() {
        val graph = createTestAppGraph()
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://songs/viewer/${seed.id}/0") {
            val song = awaitLaunchedViewer(seed.id, page = 0)

            zoomViewerIn()
            assertViewerButtonsShown(shown = false)

            pressViewerKey(ViewerKey.RIGHT)

            assertViewerButtonsShown(shown = true)
            assertViewerFocusedPage(0)
            assertPageFullyVisible(song, page = 0)
        }
    }

    @Test
    fun aSheetWithNoLyricsShowsTheBanner() {
        val graph = createTestAppGraph()
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://songs/viewer/${seed.id}/0") {
            awaitRoute("songs/viewer/${seed.id}/0")
            val song = withoutLyrics(songWith { it.id == seed.id })
            selectPart(Part.VOCAL)

            awaitViewer(song, page = 0)
            assertExistsWhenShown(NO_LYRICS)
        }
    }

    @Test
    fun theFocusedPageIsRecordedInTheViewerState() {
        val graph = createTestAppGraph()
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://songs/viewer/${seed.id}/1") {
            val song = awaitLaunchedViewer(seed.id, page = 1)
            assertViewerFocusedPage(1)

            clickViewerButton(ViewerButton.PREVIOUS)

            assertPageFullyVisible(song, page = 0)
            assertViewerFocusedPage(0)
        }
    }

    @Test
    fun aSheetThatFailsToOpenCanBeTappedToTryAgain() {
        val graph = createTestAppGraph()
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(
            graph = graph,
            setUp = { sheetDecoderSource.failNextOpens(count = 1) },
            launchLink = "vgleadsheets://songs/viewer/${seed.id}/0",
        ) {
            awaitRoute("songs/viewer/${seed.id}/0")
            val song = songWith { it.id == seed.id }

            assertExistsWhenShown(SHEET_NOT_LOADED)
            clickWhenShown(SHEET_NOT_LOADED)

            assertPageFullyVisible(song, page = 0)
        }
    }

    @Test
    fun aSheetWhoseDocumentHasNoPagesShowsTheOpenErrorWithRetry() {
        val graph = createTestAppGraph()
        val seed = graph.fakeSongs().first { it.pageCount == 2 }
        runVglsUiTest(
            graph = graph,
            setUp = {
                sheetDecoderSource.readFromStore()
                sheetServer.pages[seed.filename] = 0
            },
            launchLink = "vgleadsheets://songs/viewer/${seed.id}/0",
        ) {
            awaitRoute("songs/viewer/${seed.id}/0")

            assertExistsWhenShown(SHEET_NOT_LOADED)
            assertExistsWhenShown(RETRY)
        }
    }

    private companion object {
        const val RETRY = "Retry"
        const val SHEET_NOT_LOADED = "Could not load this sheet. Click here to try again."
        const val NO_LYRICS = "No lyrics available for this sheet."
    }
}

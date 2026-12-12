package com.vgleadsheets.uitest

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.dp
import com.vgleadsheets.model.Song
import com.vgleadsheets.uitest.SetlistDownloadText.DOWNLOAD
import com.vgleadsheets.uitest.SetlistDownloadText.READY
import kotlin.test.Test

/**
 * The reader reads a kept Song's older copy while its update downloads (ADR 0004). When the update
 * lands, the Setlist reader swaps it in only while that Sheet is off screen, so the Pages never
 * change under the musician: in portrait, once the reader is at least two entries away from it.
 */
class SetlistSheetUpdateScreenTest {
    @Test
    fun anUpdateLandingOnTheFocusedSheetShowsOnlyOnceTheReaderHasBeenTwoEntriesAway() = runVglsUiTest {
        val (updated, next, afterNext, _) = keptSetlistWithAnUpdateOn(index = 0)
        readEntry(updated)
        setWindowSize(width = PORTRAIT_WIDTH, height = PORTRAIT_HEIGHT)
        awaitViewer(updated, page = 0)
        assertPageInStrip(updated, page = KEPT_PAGES - 1)

        landUpdateOf(updated)
        assertPageInStrip(updated, page = KEPT_PAGES - 1)

        turnForwardOnto(next, turns = KEPT_PAGES)
        assertPageInStrip(updated, page = KEPT_PAGES - 1)

        turnForwardOnto(afterNext, turns = 1)

        pressViewerKey(ViewerKey.LEFT)
        awaitViewer(next, page = 0)
        pressViewerKey(ViewerKey.LEFT)
        awaitViewer(updated, page = UPDATED_PAGES - 1)
        assertPageNotInStrip(updated, page = KEPT_PAGES - 1)
    }

    @Test
    fun anUpdateLandingOnASheetOffScreenShowsWhenItComesIntoView() = runVglsUiTest {
        val (first, second, updated, _) = keptSetlistWithAnUpdateOn(index = 2)
        readEntry(updated)
        setWindowSize(width = PORTRAIT_WIDTH, height = PORTRAIT_HEIGHT)
        awaitViewer(updated, page = 0)
        assertPageInStrip(updated, page = KEPT_PAGES - 1)
        pressViewerKey(ViewerKey.LEFT)
        awaitViewer(second, page = 0)
        pressViewerKey(ViewerKey.LEFT)
        awaitViewer(first, page = 0)

        landUpdateOf(updated)

        turnForwardOnto(second, turns = 1)
        turnForwardOnto(updated, turns = 1)
        assertPageNotInStrip(updated, page = KEPT_PAGES - 1)
    }

    /**
     * Four one-Page Songs in a Setlist kept offline, the one at [index] kept with [KEPT_PAGES] Pages;
     * then a catalog refresh outdates that Song, whose update (of [UPDATED_PAGES]) is held on the
     * server. Leaves the Setlist screen open, and returns the Songs in running order.
     */
    private fun VglsUiTest.keptSetlistWithAnUpdateOn(index: Int): List<Song> {
        graph.sheetDecoderSource.readFromStore()
        val songs = distinctSongs(SONGS)
        check(songs.distinctBy { it.filename }.size == SONGS) { "Two of the Songs share a file." }
        val updated = songs[index]
        graph.sheetServer.pages[updated.filename] = KEPT_PAGES
        openSetlist(seedSetlist(*songs.toTypedArray()))
        clickCta(DOWNLOAD)
        assertExistsWhenShown(READY)

        driftFromCatalog(updated)
        holdDownloads()
        graph.sheetServer.pages[updated.filename] = UPDATED_PAGES
        refreshCatalog()
        return songs
    }

    /** Lets the held update through and waits until every Sheet of [song] is its update. */
    @OptIn(ExperimentalTestApi::class)
    private fun VglsUiTest.landUpdateOf(song: Song) {
        releaseAllDownloads()
        awaitSheetsCurrent(song)
        ui.waitForIdle()
    }

    /** Turns forward [turns] times, one at a time, and waits for [song]'s Page 1. */
    private fun VglsUiTest.turnForwardOnto(song: Song, turns: Int) {
        repeat(turns) { pressViewerKey(ViewerKey.RIGHT) }
        awaitViewer(song, page = 0)
    }

    private companion object {
        const val SONGS = 4
        const val KEPT_PAGES = 3
        const val UPDATED_PAGES = 1

        val PORTRAIT_WIDTH = 480.dp
        val PORTRAIT_HEIGHT = 700.dp
    }
}

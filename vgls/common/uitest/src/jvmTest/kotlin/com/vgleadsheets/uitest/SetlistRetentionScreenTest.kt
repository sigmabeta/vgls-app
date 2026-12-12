package com.vgleadsheets.uitest

import com.vgleadsheets.uitest.SetlistDownloadText.DOWNLOAD
import com.vgleadsheets.uitest.SetlistDownloadText.DOWNLOADED
import kotlin.test.Test

/**
 * A Setlist kept offline keeps its last readable Sheets through a catalog refresh whose updates fail
 * to download (ADR 0004): read offline, each still opens, with the Pages of the copy it opened.
 */
class SetlistRetentionScreenTest {
    @Test
    fun aKeptSetlistStaysReadableOfflineWithItsOwnPagesAfterARefreshWhoseUpdateFails() = runVglsUiTest {
        graph.sheetDecoderSource.readFromStore()
        val (first, second) = distinctSongs(2).map { withPages(it, count = 2) }
        // The copy kept of the first Song has a Page more than the catalog (at most two) will say.
        val keptPages = 3
        graph.sheetServer.pages[first.filename] = keptPages
        graph.sheetServer.pages[second.filename] = second.pageCount
        val setlist = seedSetlist(first, second)
        openSetlist(setlist)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(DOWNLOADED)

        driftFromCatalog(first)
        failDownloads(true)
        refreshCatalog()
        setOnline(false)

        readEntry(second)
        clickViewerButton(ViewerButton.PREVIOUS)

        awaitViewer(first, page = keptPages - 1)
        assertViewerFocusedPage(keptPages - 1)
    }
}

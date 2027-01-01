package com.vgleadsheets.uitest

import com.vgleadsheets.downloader.offlineSheetFiles
import com.vgleadsheets.uitest.SetlistDownloadText.BLOCKED
import com.vgleadsheets.uitest.SetlistDownloadText.CANCEL
import com.vgleadsheets.uitest.SetlistDownloadText.DOWNLOAD
import com.vgleadsheets.uitest.SetlistDownloadText.DOWNLOADED
import com.vgleadsheets.uitest.SetlistDownloadText.DOWNLOADING
import com.vgleadsheets.uitest.SetlistDownloadText.NOTHING
import com.vgleadsheets.uitest.SetlistDownloadText.PAUSED
import com.vgleadsheets.uitest.SetlistDownloadText.READY
import com.vgleadsheets.uitest.SetlistDownloadText.RESUME
import com.vgleadsheets.uitest.SetlistDownloadText.STOP
import com.vgleadsheets.uitest.SetlistDownloadText.UPDATE_PENDING
import com.vgleadsheets.uitest.SetlistDownloadText.WAITING
import com.vgleadsheets.uitest.SetlistDownloadText.progress
import com.vgleadsheets.uitest.SetlistDownloadText.unknownEntry
import com.vgleadsheets.uitest.SetlistDownloadText.unknownSkipped
import kotlin.test.Test

/**
 * Download Setlist, on the Setlist screen: it downloads every part of every Song into the shared
 * store and keeps that set complete while the app is open (through edits and catalog refreshes),
 * waiting for a connection when there is none; Cancel pauses it until Resume, and Stop keeping
 * offline or deleting the Setlist releases it without deleting files.
 */
class SetlistDownloadScreenTest {
    @Test
    fun downloadingASetlistShowsProgressAndFinishes() = runVglsUiTest {
        val (song) = songsWithSevenSheets(1)
        val setlist = seedSetlist(song)
        holdDownloads()
        openSetlist(setlist)

        clickCta(DOWNLOAD)

        assertExistsWhenShown(DOWNLOADING)
        assertExistsWhenShown(DOWNLOADED)
        assertExistsWhenShown(progress(0, SHEETS_PER_SONG))
        releaseDownloads(1)
        assertExistsWhenShown(progress(1, SHEETS_PER_SONG))
        releaseAllDownloads()
        assertExistsWhenShown(READY)
        assertCtaDisplayed(STOP)
        assertSheetsServed(SHEETS_PER_SONG)
    }

    @Test
    fun aDownloadAskedForOfflineWaitsForAConnectionThenRunsByItself() = runVglsUiTest {
        val (song) = songsWithSevenSheets(1)
        val setlist = seedSetlist(song)
        setOnline(false)
        openSetlist(setlist)
        val passes = upkeepPasses()

        clickCta(DOWNLOAD)

        assertExistsWhenShown(WAITING)
        assertCtaDisplayed(CANCEL)
        awaitUpkeepSettled(after = passes, allowed = false, wanted = SHEETS_PER_SONG)
        assertSheetsServedNow(0)

        setOnline(true)

        assertExistsWhenShown(READY)
        assertSheetsServed(SHEETS_PER_SONG)
    }

    @Test
    fun cancelKeepsWhatDownloadedAndStaysPausedThroughAReconnect() = runVglsUiTest {
        val (song) = songsWithSevenSheets(1)
        val setlist = seedSetlist(song)
        holdDownloads()
        openSetlist(setlist)
        clickCta(DOWNLOAD)
        releaseDownloads(2)
        assertExistsWhenShown(DOWNLOADING)
        assertExistsWhenShown(progress(2, SHEETS_PER_SONG))
        awaitHeldDownload()

        clickCta(CANCEL)

        assertExistsWhenShown(PAUSED)
        assertExistsWhenShown(progress(2, SHEETS_PER_SONG))
        assertCtaDisplayed(RESUME)
        releaseAllDownloads()
        val offline = upkeepPasses()
        setOnline(false)
        awaitUpkeepSettled(after = offline, allowed = false, wanted = 0)
        val online = upkeepPasses()
        setOnline(true)
        awaitUpkeepSettled(after = online, allowed = true, wanted = 0)
        assertSheetsServedNow(2)
        assertSheetsRequested(3)
        assertExistsWhenShown(PAUSED)
        assertExistsWhenShown(progress(2, SHEETS_PER_SONG))
    }

    @Test
    fun resumeFinishesAPausedDownload() = runVglsUiTest {
        val (song) = songsWithSevenSheets(1)
        val setlist = seedSetlist(song)
        holdDownloads()
        openSetlist(setlist)
        clickCta(DOWNLOAD)
        releaseDownloads(1)
        awaitHeldDownload()
        clickCta(CANCEL)
        assertExistsWhenShown(PAUSED)
        assertExistsWhenShown(progress(1, SHEETS_PER_SONG))
        releaseAllDownloads()

        clickCta(RESUME)

        assertExistsWhenShown(READY)
        assertSheetsServed(SHEETS_PER_SONG)
    }

    @Test
    fun aSongAddedToAKeptSetlistDownloadsOnlyItsOwnSheets() = runVglsUiTest {
        val (first, second) = songsWithSevenSheets(2)
        val setlist = seedSetlist(first)
        openSetlist(setlist)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(READY)
        assertSheetsServed(SHEETS_PER_SONG)

        appendToSetlist(setlist, second)

        assertSheetsServed(2 * SHEETS_PER_SONG)
        assertExistsWhenShown(READY)
    }

    @Test
    fun aReorderOrARepeatDuringADownloadRestartsNothing() = runVglsUiTest {
        val (first, second) = songsWithSevenSheets(2)
        val setlist = seedSetlist(first, second)
        holdDownloads()
        openSetlist(setlist)
        clickCta(DOWNLOAD)
        awaitHeldDownload()

        reverseSetlist(setlist)
        assertDisplayedFromTopToBottom(second.name, first.name)
        appendToSetlist(setlist, first)
        awaitDisplayedTimes(first.name, 2)
        releaseAllDownloads()

        assertExistsWhenShown(READY)
        assertSheetsServed(2 * SHEETS_PER_SONG)
        assertSheetsRequested(2 * SHEETS_PER_SONG)
    }

    @Test
    fun stopKeepingOfflineKeepsTheFilesAndLeavesAnOverlappingSetlistKept() = runVglsUiTest {
        val (shared, other) = songsWithSevenSheets(2)
        val released = seedSetlist(shared)
        val overlapping = seedSetlist(shared, other)
        openSetlist(overlapping)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(READY)
        openSetlist(released)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(READY)

        clickCta(STOP)

        waitForContent(DOWNLOAD)
        assertCtaDisplayed(DOWNLOAD)
        openSetlist(overlapping)
        assertExistsWhenShown(READY)
        openSetlist(released)
        val passes = upkeepPasses()
        clickCta(DOWNLOAD)
        assertExistsWhenShown(READY)
        awaitUpkeepSettled(after = passes, allowed = true, wanted = 2 * SHEETS_PER_SONG)
        assertSheetsServedNow(2 * SHEETS_PER_SONG)
    }

    @Test
    fun anUnknownSongBlocksTheSetlistAndIsSkipped() = runVglsUiTest {
        val (known, vanished) = songsWithSevenSheets(2)
        val setlist = seedSetlist(known, vanished)
        forgetSong(vanished)
        openSetlist(setlist)

        clickCta(DOWNLOAD)

        assertExistsWhenShown(BLOCKED)
        waitForContent(unknownEntry(2))
        assertSingleTextItemDisplayed(unknownEntry(2))
        assertExistsWhenShown(unknownSkipped(1))
        assertSheetsServed(SHEETS_PER_SONG)
    }

    @Test
    fun failedDownloadsAreRetriedOnceTheConnectionComesBack() = runVglsUiTest {
        val (song) = songsWithSevenSheets(1)
        val setlist = seedSetlist(song)
        failDownloads(true)
        openSetlist(setlist)

        clickCta(DOWNLOAD)

        assertExistsWhenShown(BLOCKED)
        waitForContent(song.name)
        assertSingleTextItemDisplayed(song.name)
        setOnline(false)
        assertExistsWhenShown(WAITING)
        failDownloads(false)
        setOnline(true)
        assertExistsWhenShown(READY)
        assertSheetsServed(SHEETS_PER_SONG)
    }

    @Test
    fun aRefreshThatChangesAKeptSetlistsSongKeepsItDownloadedWhileItsUpdateDownloads() = runVglsUiTest {
        val song = catalogSong()
        val sheets = song.offlineSheetFiles().size
        val setlist = seedSetlist(song)
        openSetlist(setlist)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(READY)
        assertSheetsServed(sheets)
        driftFromCatalog(song)
        holdDownloads()

        refreshCatalog()

        awaitHeldDownload()
        assertExistsWhenShown(UPDATE_PENDING)
        releaseAllDownloads()
        assertExistsWhenShown(READY)
        assertSheetsServedInAll(2 * sheets)
    }

    @Test
    fun aCancelledSetlistWithEverySheetInReadsReadyAndCanBeResumed() = runVglsUiTest {
        val (song) = songsWithSevenSheets(1)
        val cancelled = seedSetlist(song)
        val other = seedSetlist(song)
        holdDownloads()
        openSetlist(cancelled)
        clickCta(DOWNLOAD)
        awaitHeldDownload()
        clickCta(CANCEL)
        assertExistsWhenShown(PAUSED)
        assertExistsWhenShown(progress(0, SHEETS_PER_SONG))
        releaseAllDownloads()

        openSetlist(other)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(READY)
        openSetlist(cancelled)

        assertExistsWhenShown(READY)
        assertCtaDisplayed(RESUME)
    }

    @Test
    fun aSetlistOfUnknownSongsIsBlockedAndAnEmptyOneHasNothingToDownload() = runVglsUiTest {
        val (known, vanished) = songsWithSevenSheets(2)
        val unknownOnly = seedSetlist(vanished)
        forgetSong(vanished)
        openSetlist(unknownOnly)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(BLOCKED)
        waitForContent(unknownEntry(1))
        assertSingleTextItemDisplayed(unknownEntry(1))
        assertExistsWhenShown(unknownSkipped(1))

        val emptied = seedSetlist(known)
        openSetlist(emptied)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(READY)
        emptySetlist(emptied)

        assertExistsWhenShown(NOTHING)
    }

    @Test
    fun anEmptySetlistCanBeKeptOfflineAndASongAddedLaterDownloads() = runVglsUiTest {
        val (song) = songsWithSevenSheets(1)
        val setlist = seedSetlist()
        openSetlist(setlist)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(NOTHING)
        assertTextNotInRow(READY)

        appendToSetlist(setlist, song)

        assertExistsWhenShown(READY)
        assertSheetsServed(SHEETS_PER_SONG)
    }

    @Test
    fun deletingAKeptSetlistStopsItsDownload() = runVglsUiTest {
        val (song) = songsWithSevenSheets(1)
        val setlist = seedSetlist(song)
        holdDownloads()
        openSetlist(setlist)
        clickCta(DOWNLOAD)
        awaitHeldDownload()
        val passes = upkeepPasses()

        deleteSetlist(setlist)

        awaitUpkeepSettled(after = passes, allowed = true, wanted = 0)
        releaseAllDownloads()
        assertSheetsServedNow(0)
        assertSheetsRequested(1)
    }
}

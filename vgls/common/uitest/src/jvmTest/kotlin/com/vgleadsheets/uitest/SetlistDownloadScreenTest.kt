package com.vgleadsheets.uitest

import com.vgleadsheets.uitest.SetlistDownloadText.CANCEL
import com.vgleadsheets.uitest.SetlistDownloadText.DOWNLOAD
import com.vgleadsheets.uitest.SetlistDownloadText.DOWNLOADED
import com.vgleadsheets.uitest.SetlistDownloadText.RESUME
import com.vgleadsheets.uitest.SetlistDownloadText.STOP
import com.vgleadsheets.uitest.SetlistDownloadText.WAITING
import com.vgleadsheets.uitest.SetlistDownloadText.downloading
import com.vgleadsheets.uitest.SetlistDownloadText.incomplete
import com.vgleadsheets.uitest.SetlistDownloadText.paused
import com.vgleadsheets.uitest.SetlistDownloadText.unknownSkipped
import kotlin.test.Test

/**
 * Download Setlist, on the Setlist screen: it downloads every part of every Song into the shared
 * store and keeps that set complete while the app is open, waiting for a connection when there is
 * none; Cancel pauses it until Resume, and Stop keeping offline releases it without deleting files.
 */
class SetlistDownloadScreenTest {
    @Test
    fun downloadingASetlistShowsProgressAndFinishes() = runVglsUiTest {
        val (song) = songsWithSevenSheets(1)
        val setlist = seedSetlist(song)
        holdDownloads()
        openSetlist(setlist)

        clickCta(DOWNLOAD)

        assertExistsWhenShown(downloading(0, SHEETS_PER_SONG))
        releaseDownloads(1)
        assertExistsWhenShown(downloading(1, SHEETS_PER_SONG))
        releaseAllDownloads()
        assertExistsWhenShown(DOWNLOADED)
        assertCtaDisplayed(STOP)
        assertSheetsServed(SHEETS_PER_SONG)
    }

    @Test
    fun aDownloadAskedForOfflineWaitsForAConnectionThenRunsByItself() = runVglsUiTest {
        val (song) = songsWithSevenSheets(1)
        val setlist = seedSetlist(song)
        setOnline(false)
        openSetlist(setlist)

        clickCta(DOWNLOAD)

        assertExistsWhenShown(WAITING)
        assertCtaDisplayed(CANCEL)
        assertSheetsStillServed(0)

        setOnline(true)

        assertExistsWhenShown(DOWNLOADED)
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
        assertExistsWhenShown(downloading(2, SHEETS_PER_SONG))
        awaitHeldDownload()

        clickCta(CANCEL)

        assertExistsWhenShown(paused(2, SHEETS_PER_SONG))
        assertCtaDisplayed(RESUME)
        releaseAllDownloads()
        setOnline(false)
        setOnline(true)
        assertSheetsStillServed(2)
        assertExistsWhenShown(paused(2, SHEETS_PER_SONG))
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
        assertExistsWhenShown(paused(1, SHEETS_PER_SONG))
        releaseAllDownloads()

        clickCta(RESUME)

        assertExistsWhenShown(DOWNLOADED)
        assertSheetsServed(SHEETS_PER_SONG)
    }

    @Test
    fun aSongAddedToAKeptSetlistDownloadsOnlyItsOwnSheets() = runVglsUiTest {
        val (first, second) = songsWithSevenSheets(2)
        val setlist = seedSetlist(first)
        openSetlist(setlist)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(DOWNLOADED)
        assertSheetsServed(SHEETS_PER_SONG)

        appendToSetlist(setlist, second)

        assertSheetsServed(2 * SHEETS_PER_SONG)
        assertExistsWhenShown(DOWNLOADED)
    }

    @Test
    fun aRepeatOrAReorderDownloadsNothing() = runVglsUiTest {
        val (first, second) = songsWithSevenSheets(2)
        val setlist = seedSetlist(first, second)
        openSetlist(setlist)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(DOWNLOADED)
        assertSheetsServed(2 * SHEETS_PER_SONG)

        reverseSetlist(setlist)
        assertDisplayedFromTopToBottom(second.name, first.name)
        appendToSetlist(setlist, first)
        awaitDisplayedTimes(first.name, 2)

        assertSheetsStillServed(2 * SHEETS_PER_SONG)
        assertExistsWhenShown(DOWNLOADED)
    }

    @Test
    fun stopKeepingOfflineKeepsTheFilesAndLeavesAnOverlappingSetlistKept() = runVglsUiTest {
        val (shared, other) = songsWithSevenSheets(2)
        val released = seedSetlist(shared)
        val overlapping = seedSetlist(shared, other)
        openSetlist(overlapping)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(DOWNLOADED)
        openSetlist(released)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(DOWNLOADED)

        clickCta(STOP)

        assertCtaDisplayed(DOWNLOAD)
        openSetlist(overlapping)
        assertExistsWhenShown(DOWNLOADED)
        openSetlist(released)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(DOWNLOADED)
        assertSheetsStillServed(2 * SHEETS_PER_SONG)
    }

    @Test
    fun anUnknownSongIsSkipped() = runVglsUiTest {
        val (known, vanished) = songsWithSevenSheets(2)
        val setlist = seedSetlist(known, vanished)
        forgetSong(vanished)
        openSetlist(setlist)

        clickCta(DOWNLOAD)

        assertExistsWhenShown(DOWNLOADED)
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

        assertExistsWhenShown(incomplete(0, SHEETS_PER_SONG))
        failDownloads(false)
        setOnline(false)
        assertExistsWhenShown(WAITING)
        setOnline(true)
        assertExistsWhenShown(DOWNLOADED)
        assertSheetsServed(SHEETS_PER_SONG)
    }
}

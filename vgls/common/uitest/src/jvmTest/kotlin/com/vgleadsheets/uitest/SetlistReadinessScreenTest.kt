package com.vgleadsheets.uitest

import com.vgleadsheets.uitest.SetlistDownloadText.BLOCKED
import com.vgleadsheets.uitest.SetlistDownloadText.DOWNLOAD
import com.vgleadsheets.uitest.SetlistDownloadText.NOT_STARTED
import com.vgleadsheets.uitest.SetlistDownloadText.READY
import com.vgleadsheets.uitest.SetlistDownloadText.unknownEntry
import kotlin.test.Test

/**
 * Setlist readiness: what a Setlist screen and the Setlists index say about playing a Setlist offline,
 * and how that changes live as blockers go away. Downloading, update pending and failed downloads are
 * covered by the Download Setlist specs.
 */
class SetlistReadinessScreenTest {
    @Test
    fun anUnkeptSetlistWhoseSheetsAreAllOnTheDeviceIsNotStarted() = runVglsUiTest {
        val (song) = songsWithSevenSheets(1)
        val setlist = seedSetlist(song)
        putSheetsOnDevice(song)

        openSetlist(setlist)

        assertExistsWhenShown(NOT_STARTED)
        assertCtaDisplayed(DOWNLOAD)
        assertTextNotInRow(READY)
    }

    @Test
    fun removingAnUnknownSongClearsTheBlockerLive() = runVglsUiTest {
        val (known, vanished) = songsWithSevenSheets(2)
        val setlist = seedSetlist(known, vanished)
        forgetSong(vanished)
        openSetlist(setlist)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(BLOCKED)
        waitForContent(unknownEntry(2))
        assertSingleTextItemDisplayed(unknownEntry(2))

        removeEntryFor(setlist, vanished)

        assertExistsWhenShown(READY)
    }

    @Test
    fun theSetlistsIndexCaptionsEachSetlistsReadiness() = runVglsUiTest {
        val (keptSong, otherSong) = songsWithSevenSheets(2)
        val kept = seedSetlist(keptSong)
        seedSetlist(otherSong)
        openSetlist(kept)
        clickCta(DOWNLOAD)
        assertExistsWhenShown(READY)

        openSetlists()

        waitForContent(READY)
        assertIconNameCaptionItemDisplayed("Setlist 1", READY)
        assertIconNameCaptionItemDisplayed("Setlist 2", NOT_STARTED)
    }
}

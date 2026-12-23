package com.vgleadsheets.uitest

import net.sigmabeta.sage.components.IconNameCaptionListModel
import net.sigmabeta.sage.components.ImageNameCaptionListModel
import kotlin.test.Test

/**
 * Setlist entries, from Song detail's Add to Setlist picker to the Setlist screen that lists them:
 * appending to an existing Setlist, creating one from the picker, repeats, ordering and entry taps.
 */
class SetlistEntriesScreenTest {
    @Test
    fun addToSetlistAppendsToAnExistingSetlistAndReturnsToTheSong() = runVglsUiTest {
        val song = songWith { it.id > 0 }
        openSetlistsFromBrowse()
        newSetlist("Setlist 1")
        openSongDetail(song)

        addToExistingSetlist("Setlist 1")

        openSetlistsFromBrowse()
        waitForContent("Setlist 1")
        clickItem<IconNameCaptionListModel>("Setlist 1")
        assertImageNameCaptionItemDisplayed(song.name, song.gameName)
    }

    @Test
    fun addToSetlistCanCreateASetlistWhoseFirstEntryIsTheSong() = runVglsUiTest {
        val song = songWith { it.id > 0 }
        openSongDetail(song)

        clickCta(ADD_TO_SETLIST)
        clickCta("New Setlist")
        waitForContentGone("New Setlist")
        waitForContent(ADD_TO_SETLIST)
        assertCtaDisplayed(ADD_TO_SETLIST)

        openSetlistsFromBrowse()
        waitForContent("Setlist 1")
        assertIconNameCaptionItemDisplayed("Setlist 1")
        clickItem<IconNameCaptionListModel>("Setlist 1")
        assertImageNameCaptionItemDisplayed(song.name, song.gameName)
    }

    @Test
    fun theSameSongCanBeAddedTwiceWithIndependentEntries() = runVglsUiTest {
        val song = songWith { it.id > 0 }
        openSetlistsFromBrowse()
        newSetlist("Setlist 1")
        openSongDetail(song)

        addToExistingSetlist("Setlist 1")
        addToExistingSetlist("Setlist 1")

        openSetlistsFromBrowse()
        waitForContent("Setlist 1")
        clickItem<IconNameCaptionListModel>("Setlist 1")
        assertDisplayedTimes(song.name, 2)
    }

    @Test
    fun thePickerListsTheMostRecentlyUpdatedSetlistFirst() = runVglsUiTest {
        val song = songWith { it.id > 0 }
        openSetlistsFromBrowse()
        newSetlist("Setlist 1")
        newSetlist("Setlist 2")
        openSongDetail(song)

        clickCta(ADD_TO_SETLIST)
        assertTitle(ADD_TO_SETLIST)
        assertDisplayedFromTopToBottom("Setlist 2", "Setlist 1")
        clickItem<IconNameCaptionListModel>("Setlist 1")
        waitForContentGone("Setlist 2")
        waitForContent(ADD_TO_SETLIST)

        clickCta(ADD_TO_SETLIST)
        assertDisplayedFromTopToBottom("Setlist 1", "Setlist 2")
    }

    @Test
    fun tappingAnEntryOpensTheReader() = runVglsUiTest {
        val song = songWith { it.id > 0 }
        openSetlistsFromBrowse()
        newSetlist("Setlist 1")
        openSongDetail(song)
        addToExistingSetlist("Setlist 1")

        openSetlistsFromBrowse()
        waitForContent("Setlist 1")
        clickItem<IconNameCaptionListModel>("Setlist 1")
        clickItem<ImageNameCaptionListModel>(song.name)

        assertViewerFocusedPage(0)
    }

    @Test
    fun anEntryWhoseSongLeftTheCatalogueReadsAsUnknownSong() = runVglsUiTest {
        val song = songWith { it.id > 0 }
        openSetlistsFromBrowse()
        newSetlist("Setlist 1")
        openSongDetail(song)
        addToExistingSetlist("Setlist 1")
        forgetSong(song)

        openSetlistsFromBrowse()
        waitForContent("Setlist 1")
        clickItem<IconNameCaptionListModel>("Setlist 1")
        assertImageNameCaptionItemDisplayed(UNKNOWN_SONG)
    }

    @Test
    fun anUnknownEntryStaysInItsPlaceBetweenTheEntriesAroundIt() = runVglsUiTest {
        val (first, dropped, last) = distinctSongs(3)
        openSetlist(saveSetlist(first, dropped, last), first)

        forgetSong(dropped)

        assertDisplayedFromTopToBottom(first.name, UNKNOWN_SONG, last.name)
    }

    @Test
    fun aRefreshThatDropsASongTurnsItsEntryUnknownWhileTheSetlistIsOpen() = runVglsUiTest {
        val first = songWith { it.id > 0 }
        val second = songWith { it.id > 0 && it.name != first.name }
        openSetlist(saveSetlist(first, second), first)

        forgetSong(first)
        waitForContent(UNKNOWN_SONG)
        assertImageNameCaptionItemDisplayed(UNKNOWN_SONG)
        assertImageNameCaptionItemDisplayed(second.name, second.gameName)

        rememberSong(first)
        waitForContent(first.name)
        assertImageNameCaptionItemDisplayed(first.name, first.gameName)
    }

    /** On the Setlists index: creates the next Setlist (its expected [name]) and comes back. */
    private fun VglsUiTest.newSetlist(name: String) {
        clickCta("New Setlist")
        waitForContent(name)
        clickContentDescription("Go back")
        waitForContent("New Setlist")
    }

    /** From Song detail: adds the Song to the named Setlist through the picker, and returns. */
    private fun VglsUiTest.addToExistingSetlist(name: String) {
        clickCta(ADD_TO_SETLIST)
        waitForContent(name)
        clickItem<IconNameCaptionListModel>(name)
        waitForContentGone(name)
        waitForContent(ADD_TO_SETLIST)
        assertCtaDisplayed(ADD_TO_SETLIST)
    }

    private companion object {
        const val ADD_TO_SETLIST = "Add to Setlist"
        const val UNKNOWN_SONG = "Unknown Song"
    }
}

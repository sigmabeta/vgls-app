package com.vgleadsheets.uitest

import com.vgleadsheets.model.Song
import net.sigmabeta.sage.components.IconNameCaptionListModel
import kotlin.test.Test

/** Edit mode on a Setlist: renaming, and deleting the whole list, in place. */
class SetlistEditScreenTest {
    @Test
    fun editModeOffersDoneRenameAndDeleteAndDoneReturnsToViewing() = runVglsUiTest(
        launchLink = "vgleadsheets://setlists",
    ) {
        awaitRoute("setlists")
        openEmptySetlist()

        clickCta(EDIT)
        assertCtaDisplayed(DONE)
        assertCtaDisplayed(RENAME)
        assertCtaDisplayed(DELETE)

        clickCta(DONE)
        assertCtaDisplayed(EDIT)
    }

    @Test
    fun renameStartsBlankForAnUntouchedDefaultAndSavesTheTypedName() = runVglsUiTest(
        launchLink = "vgleadsheets://setlists",
    ) {
        awaitRoute("setlists")
        openEmptySetlist()

        clickCta(EDIT)
        clickCta(RENAME)
        assertExistsWhenShown(RENAME_HINT)
        typeIntoRenameField(RENAMED)
        clickWhenShown(SAVE)
        waitForContentGone(RENAME_HINT)
        assertTitle(RENAMED)

        clickCta(DONE)
        clickContentDescription(GO_BACK)
        waitForContent(NEW_SETLIST)
        waitForContent(RENAMED)
        assertIconNameCaptionItemDisplayed(RENAMED)
    }

    @Test
    fun renameStartsWithTheCurrentNameOnceTheSetlistHasOne() = runVglsUiTest(launchLink = "vgleadsheets://setlists") {
        awaitRoute("setlists")
        openEmptySetlist()
        renameTo(RENAMED)

        clickCta(EDIT)
        clickCta(RENAME)

        assertRenameFieldShows(RENAMED)
    }

    @Test
    fun cancellingARenameKeepsTheOldName() = runVglsUiTest(launchLink = "vgleadsheets://setlists") {
        awaitRoute("setlists")
        openEmptySetlist()

        clickCta(EDIT)
        clickCta(RENAME)
        typeIntoRenameField(RENAMED)
        clickWhenShown(CANCEL)
        assertCtaDisplayed(RENAME)
        clickCta(DONE)

        assertTitle(DEFAULT_NAME)
    }

    @Test
    fun openingTheDeleteConfirmationClosesTheRenameFieldAndViceVersa() = runVglsUiTest(
        launchLink = "vgleadsheets://setlists",
    ) {
        awaitRoute("setlists")
        openEmptySetlist()

        clickCta(EDIT)
        clickCta(RENAME)
        assertExistsWhenShown(RENAME_HINT)

        clickCta(DELETE)
        waitForContentGone(RENAME_HINT)
        assertExistsWhenShown(DELETE_HEADER)

        clickCta(RENAME)
        waitForContentGone(DELETE_HEADER)
        assertExistsWhenShown(RENAME_HINT)
    }

    @Test
    fun cancellingTheDeleteKeepsTheSetlist() = runVglsUiTest(launchLink = "vgleadsheets://setlists") {
        awaitRoute("setlists")
        openEmptySetlist()

        clickCta(EDIT)
        clickCta(DELETE)
        assertExistsWhenShown(DELETE_HEADER)
        clickWhenShown(KEEP)
        waitForContentGone(DELETE_HEADER)
        clickCta(DONE)

        assertTitle(DEFAULT_NAME)
        clickContentDescription(GO_BACK)
        waitForContent(NEW_SETLIST)
        waitForContent(DEFAULT_NAME)
        assertIconNameCaptionItemDisplayed(DEFAULT_NAME)
    }

    @Test
    fun confirmingTheDeleteReturnsToTheIndexWithoutTheSetlistButLeavesSiblings() = runVglsUiTest(
        launchLink = "vgleadsheets://setlists",
    ) {
        awaitRoute("setlists")
        openEmptySetlist()
        clickContentDescription(GO_BACK)
        waitForContent(NEW_SETLIST)
        clickCta(NEW_SETLIST)
        waitForContent(SIBLING_NAME)
        clickContentDescription(GO_BACK)
        waitForContent(NEW_SETLIST)

        waitForContent(DEFAULT_NAME)
        clickItem<IconNameCaptionListModel>(DEFAULT_NAME)
        waitForContent(EDIT)
        clickCta(EDIT)
        clickCta(DELETE)
        clickWhenShown(DELETE_CONFIRM)

        waitForContent(NEW_SETLIST)
        waitForContentGone(DEFAULT_NAME)
        waitForContent(SIBLING_NAME)
        assertIconNameCaptionItemDisplayed(SIBLING_NAME)
    }

    @Test
    fun draggingAnEntryDownReordersTheRunningOrderAndItSticks() = runVglsUiTest(
        launchLink = "vgleadsheets://setlists",
    ) {
        awaitRoute("setlists")
        val songs = threeDistinctSongs()
        openSetlistWith(*songs.toTypedArray())

        clickCta(EDIT)
        dragSetlistEntry(fromRow = 0, rows = 2)

        assertDisplayedFromTopToBottom(songs[1].name, songs[2].name, songs[0].name)

        clickCta(DONE)
        clickContentDescription(GO_BACK)
        waitForContent(NEW_SETLIST)
        waitForContent(DEFAULT_NAME)
        clickItem<IconNameCaptionListModel>(DEFAULT_NAME)
        waitForContent(EDIT)
        assertDisplayedFromTopToBottom(songs[1].name, songs[2].name, songs[0].name)
    }

    @Test
    fun swipingOneOccurrenceRemovesOnlyThatEntryAndItSticks() = runVglsUiTest(
        launchLink = "vgleadsheets://setlists",
    ) {
        awaitRoute("setlists")
        val song = songWith { it.id > 0 }
        val other = songWith { it.id > 0 && it.name != song.name }
        openSetlistWith(song, other, song)

        clickCta(EDIT)
        swipeSetlistEntryLeft(row = 0)

        waitForDisplayedTimes(song.name, 1)
        assertImageNameCaptionItemDisplayed(other.name)

        clickCta(DONE)
        clickContentDescription(GO_BACK)
        waitForContent(NEW_SETLIST)
        waitForContent(DEFAULT_NAME)
        clickItem<IconNameCaptionListModel>(DEFAULT_NAME)
        waitForContent(EDIT)
        waitForDisplayedTimes(song.name, 1)
        assertImageNameCaptionItemDisplayed(other.name)
    }

    @Test
    fun draggingAnUnknownEntryReordersItAndItSticks() = runVglsUiTest(
        launchLink = "vgleadsheets://setlists",
    ) {
        awaitRoute("setlists")
        val songs = threeDistinctSongs()
        openSetlistWith(*songs.toTypedArray())
        songs.forEach { waitForContent(it.name) }
        forgetSong(songs[1])
        waitForContent(UNKNOWN_SONG)

        clickCta(EDIT)
        dragSetlistEntry(fromRow = 1, rows = -1)

        assertDisplayedFromTopToBottom(UNKNOWN_SONG, songs[0].name, songs[2].name)

        clickCta(DONE)
        clickContentDescription(GO_BACK)
        waitForContent(NEW_SETLIST)
        waitForContent(DEFAULT_NAME)
        clickItem<IconNameCaptionListModel>(DEFAULT_NAME)
        waitForContent(EDIT)
        assertDisplayedFromTopToBottom(UNKNOWN_SONG, songs[0].name, songs[2].name)
    }

    @Test
    fun swipingAnUnknownEntryRemovesOnlyItAndItSticks() = runVglsUiTest(
        launchLink = "vgleadsheets://setlists",
    ) {
        awaitRoute("setlists")
        val songs = threeDistinctSongs()
        openSetlistWith(*songs.toTypedArray())
        songs.forEach { waitForContent(it.name) }
        forgetSong(songs[1])
        waitForContent(UNKNOWN_SONG)

        clickCta(EDIT)
        swipeSetlistEntryLeft(row = 1)

        waitForContentGone(UNKNOWN_SONG)
        assertImageNameCaptionItemDisplayed(songs[0].name)
        assertImageNameCaptionItemDisplayed(songs[2].name)

        clickCta(DONE)
        clickContentDescription(GO_BACK)
        waitForContent(NEW_SETLIST)
        waitForContent(DEFAULT_NAME)
        clickItem<IconNameCaptionListModel>(DEFAULT_NAME)
        waitForContent(EDIT)
        waitForContentGone(UNKNOWN_SONG)
        assertDisplayedFromTopToBottom(songs[0].name, songs[2].name)
    }

    /** Three catalogue Songs with distinct names, so their rows are told apart by title. */
    private fun VglsUiTest.threeDistinctSongs(): List<Song> {
        val first = songWith { it.id > 0 }
        val second = songWith { it.id > 0 && it.name != first.name }
        val third = songWith { it.id > 0 && it.name != first.name && it.name != second.name }
        return listOf(first, second, third)
    }

    /** From the Setlists index: creates a Setlist holding [songs] in order, and opens it. */
    private fun VglsUiTest.openSetlistWith(vararg songs: Song) {
        waitForContent(NEW_SETLIST)
        clickCta(NEW_SETLIST)
        waitForContent(DEFAULT_NAME)
        clickContentDescription(GO_BACK)
        waitForContent(NEW_SETLIST)
        songs.forEach { song ->
            openSongDetail(song)
            addToSetlist(DEFAULT_NAME)
        }
        openSetlists()
        waitForContent(DEFAULT_NAME)
        clickItem<IconNameCaptionListModel>(DEFAULT_NAME)
        waitForContent(EDIT)
    }

    /** From Song detail: appends the Song to the named Setlist through the picker, and returns. */
    private fun VglsUiTest.addToSetlist(name: String) {
        clickCta(ADD_TO_SETLIST)
        waitForContent(name)
        clickItem<IconNameCaptionListModel>(name)
        waitForContentGone(name)
        waitForContent(ADD_TO_SETLIST)
    }

    /** From the Setlists index: creates an empty Setlist called [name] and opens it. */
    private fun VglsUiTest.openEmptySetlist(name: String = DEFAULT_NAME) {
        waitForContent(NEW_SETLIST)
        clickCta(NEW_SETLIST)
        waitForContent(name)
        clickContentDescription(GO_BACK)
        waitForContent(NEW_SETLIST)
        waitForContent(name)
        clickItem<IconNameCaptionListModel>(name)
        waitForContent(EDIT)
    }

    /** In the open Setlist: renames it to [name] through the inline editor, and stays there. */
    private fun VglsUiTest.renameTo(name: String) {
        clickCta(EDIT)
        clickCta(RENAME)
        typeIntoRenameField(name)
        clickWhenShown(SAVE)
        waitForContent(name)
        clickCta(DONE)
    }

    private companion object {
        const val NEW_SETLIST = "New Setlist"
        const val DEFAULT_NAME = "Setlist 1"
        const val SIBLING_NAME = "Setlist 2"
        const val RENAMED = "Jazz Night"

        const val EDIT = "Edit Setlist"
        const val DONE = "Done"
        const val RENAME = "Rename Setlist"
        const val DELETE = "Delete Setlist"
        const val RENAME_HINT = "Setlist name"
        const val SAVE = "Save"
        const val CANCEL = "Cancel"
        const val DELETE_HEADER = "Delete this Setlist?"
        const val DELETE_CONFIRM = "Delete"
        const val KEEP = "Keep"
        const val ADD_TO_SETLIST = "Add to Setlist"
        const val UNKNOWN_SONG = "Unknown Song"

        const val GO_BACK = "Go back"
    }
}

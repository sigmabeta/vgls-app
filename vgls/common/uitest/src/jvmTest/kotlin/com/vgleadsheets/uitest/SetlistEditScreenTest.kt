package com.vgleadsheets.uitest

import net.sigmabeta.sage.components.IconNameListModel
import kotlin.test.Test

/** Edit mode on a Setlist: renaming, and deleting the whole list, in place. */
class SetlistEditScreenTest {
    @Test
    fun editModeOffersDoneRenameAndDeleteAndDoneReturnsToViewing() = runVglsUiTest {
        openEmptySetlist()

        clickCta(EDIT)
        assertCtaDisplayed(DONE)
        assertCtaDisplayed(RENAME)
        assertCtaDisplayed(DELETE)

        clickCta(DONE)
        assertCtaDisplayed(EDIT)
    }

    @Test
    fun renameStartsBlankForAnUntouchedDefaultAndSavesTheTypedName() = runVglsUiTest {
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
        assertIconNameItemDisplayed(RENAMED)
    }

    @Test
    fun renameStartsWithTheCurrentNameOnceTheSetlistHasOne() = runVglsUiTest {
        openEmptySetlist()
        renameTo(RENAMED)

        clickCta(EDIT)
        clickCta(RENAME)

        assertRenameFieldShows(RENAMED)
    }

    @Test
    fun cancellingARenameKeepsTheOldName() = runVglsUiTest {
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
    fun openingTheDeleteConfirmationClosesTheRenameFieldAndViceVersa() = runVglsUiTest {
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
    fun cancellingTheDeleteKeepsTheSetlist() = runVglsUiTest {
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
        assertIconNameItemDisplayed(DEFAULT_NAME)
    }

    @Test
    fun confirmingTheDeleteReturnsToTheIndexWithoutTheSetlistButLeavesSiblings() = runVglsUiTest {
        openEmptySetlist()
        clickContentDescription(GO_BACK)
        waitForContent(NEW_SETLIST)
        clickCta(NEW_SETLIST)
        waitForContent(SIBLING_NAME)
        clickContentDescription(GO_BACK)
        waitForContent(NEW_SETLIST)

        clickItem<IconNameListModel>(DEFAULT_NAME)
        waitForContent(EDIT)
        clickCta(EDIT)
        clickCta(DELETE)
        clickWhenShown(DELETE_CONFIRM)

        waitForContent(NEW_SETLIST)
        waitForContentGone(DEFAULT_NAME)
        assertIconNameItemDisplayed(SIBLING_NAME)
    }

    /** From the Setlists index: creates an empty Setlist called [name] and opens it. */
    private fun VglsUiTest.openEmptySetlist(name: String = DEFAULT_NAME) {
        waitForContent(APP_NAME)
        clickWhenShown(NAV_SETLISTS)
        clickCta(NEW_SETLIST)
        waitForContent(name)
        clickContentDescription(GO_BACK)
        waitForContent(NEW_SETLIST)
        clickItem<IconNameListModel>(name)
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
        const val APP_NAME = "VGLeadSheets"
        const val NAV_SETLISTS = "Setlists"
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

        const val GO_BACK = "Go back"
    }
}

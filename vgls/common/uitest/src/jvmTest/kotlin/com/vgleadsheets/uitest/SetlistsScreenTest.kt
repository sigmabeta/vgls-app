package com.vgleadsheets.uitest

import androidx.compose.ui.unit.dp
import net.sigmabeta.sage.components.IconNameCaptionListModel
import kotlin.test.Test

/** The Setlists index, reached from Browse and the wide navigation rail, and creating Setlists. */
class SetlistsScreenTest {
    @Test
    fun browseLinkOpensTheEmptySetlists() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Browse")
        clickBrowseLink("Setlists")
        assertEmptyStateDisplayedWhenShown(EMPTY_SETLISTS)
        assertCtaDisplayed("New Setlist")
    }

    @Test
    fun wideRailOpensTheSetlists() = runVglsUiTest {
        setWindowSize(width = WIDE_WIDTH, height = WINDOW_HEIGHT, reportToApp = true)
        assertExistsWhenShown("VGLeadSheets")
        clickWhenShown("Setlists")
        assertEmptyStateDisplayedWhenShown(EMPTY_SETLISTS)
    }

    @Test
    fun newSetlistOpensANumberedSetlistAndListsIt() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        openSetlistsFromBrowse()
        clickWhenShown("New Setlist")
        assertExistsWhenShown("Setlist 1")
        assertEmptyStateDisplayedWhenShown(EMPTY_SETLIST)

        clickContentDescription("Go back")
        waitForContent("New Setlist")
        waitForContent("Setlist 1")
        assertIconNameCaptionItemDisplayed("Setlist 1")

        clickWhenShown("New Setlist")
        assertExistsWhenShown("Setlist 2")
        assertEmptyStateDisplayedWhenShown(EMPTY_SETLIST)

        clickContentDescription("Go back")
        waitForContent("New Setlist")
        waitForContent("Setlist 2")
        waitForContent("Setlist 1")
        assertIconNameCaptionItemDisplayed("Setlist 2")
        assertIconNameCaptionItemDisplayed("Setlist 1")
    }

    @Test
    fun aListedSetlistOpensAgain() = runVglsUiTest {
        assertExistsWhenShown("VGLeadSheets")
        openSetlistsFromBrowse()
        clickWhenShown("New Setlist")
        assertExistsWhenShown("Setlist 1")
        clickContentDescription("Go back")

        waitForContent("New Setlist")
        waitForContent("Setlist 1")
        clickItem<IconNameCaptionListModel>("Setlist 1")
        assertExistsWhenShown("Setlist 1")
        assertEmptyStateDisplayedWhenShown(EMPTY_SETLIST)
    }

    private fun VglsUiTest.assertEmptyStateDisplayedWhenShown(text: String) {
        waitForContent(text)
        assertEmptyStateDisplayed(text)
    }

    private companion object {
        val WIDE_WIDTH = 1024.dp
        val WINDOW_HEIGHT = 480.dp

        const val EMPTY_SETLISTS = "Make a Setlist to keep the Songs for your next jam in order."
        const val EMPTY_SETLIST = "This Setlist has no Songs yet."
    }
}

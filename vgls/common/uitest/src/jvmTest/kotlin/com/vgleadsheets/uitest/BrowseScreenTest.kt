package com.vgleadsheets.uitest

import kotlin.test.Test

/** The Browse screen, opened straight from an app link, shows its links. */
class BrowseScreenTest {
    @Test
    fun browseScreen_doesntCrash() = runVglsUiTest(launchLink = "vgleadsheets://browse") {
        awaitRoute("browse")
        assertExistsWhenShown("All Sheets")
    }
}

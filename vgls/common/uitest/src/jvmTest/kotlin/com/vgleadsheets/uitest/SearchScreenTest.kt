package com.vgleadsheets.uitest

import kotlin.test.Test

/** The Search screen, opened straight from an app link, shows its field. */
class SearchScreenTest {
    @Test
    fun searchScreen_doesntCrash() = runVglsUiTest(launchLink = "vgleadsheets://search") {
        awaitRoute("search")
        assertExistsWhenShown("Search for a song or game…")
    }
}

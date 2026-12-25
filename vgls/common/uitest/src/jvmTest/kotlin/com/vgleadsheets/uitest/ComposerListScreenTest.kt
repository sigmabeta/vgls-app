package com.vgleadsheets.uitest

import kotlin.test.Test

/** The composer list, opened straight from an app link, lists the catalogue's composers. */
class ComposerListScreenTest {
    @Test
    fun composerListScreen_doesntCrash() = runVglsUiTest(launchLink = "vgleadsheets://composers") {
        awaitRoute("composers")
        assertExistsWhenShown("Alona Franco")
    }
}

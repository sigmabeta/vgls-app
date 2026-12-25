package com.vgleadsheets.uitest

import kotlin.test.Test

/** The song list, opened straight from an app link, lists the catalogue's songs. */
class SongListScreenTest {
    @Test
    fun songListScreen_doesntCrash() = runVglsUiTest(launchLink = "vgleadsheets://songs") {
        awaitRoute("songs")
        assertExistsWhenShown("Amet")
    }
}

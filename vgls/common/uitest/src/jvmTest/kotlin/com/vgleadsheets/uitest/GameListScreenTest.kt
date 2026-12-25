package com.vgleadsheets.uitest

import kotlin.test.Test

/** The game list, opened straight from an app link, lists the catalogue's games. */
class GameListScreenTest {
    @Test
    fun gameListScreen_doesntCrash() = runVglsUiTest(launchLink = "vgleadsheets://games") {
        awaitRoute("games")
        assertExistsWhenShown("A Curabitur Hendrerit")
    }
}

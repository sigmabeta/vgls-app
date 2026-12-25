package com.vgleadsheets.uitest

import kotlin.test.Test

/** The empty Favorites screen, opened straight from an app link. */
class FavoriteScreenTest {
    @Test
    fun favoriteScreen_doesntCrash() = runVglsUiTest(launchLink = "vgleadsheets://favorites") {
        awaitRoute("favorites")
        assertExistsWhenShown("Add a game, song, or composer to your favorites to find them here quickly.")
    }
}

package com.vgleadsheets.uitest

import kotlin.test.Test

/** The shared Settings screen, opened straight from an app link. */
class MenuScreenTest {
    @Test
    fun menuScreen_doesntCrash() = runVglsUiTest(launchLink = "vgleadsheets://menu") {
        awaitRoute("menu")
        assertExistsWhenShown("Settings")
        assertExistsWhenShown("Appearance")
        assertExistsWhenShown("Theme")
        assertExistsWhenShown("Sheet colors")
    }
}

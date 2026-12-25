package com.vgleadsheets.uitest

import kotlin.test.Test

/** The offline update history, opened straight from an app link, is empty. */
class OfflineUpdatesScreenTest {
    @Test
    fun offlineUpdatesScreen_doesntCrash() = runVglsUiTest(launchLink = "vgleadsheets://offline/updates") {
        awaitRoute("offline/updates")
        assertExistsWhenShown("No offline sync runs yet.")
    }
}

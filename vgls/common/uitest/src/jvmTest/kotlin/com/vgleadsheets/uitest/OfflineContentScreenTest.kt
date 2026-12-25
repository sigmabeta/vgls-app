package com.vgleadsheets.uitest

import kotlin.test.Test

/** The empty offline screen, opened straight from an app link. */
class OfflineContentScreenTest {
    @Test
    fun offlineContentScreen_doesntCrash() = runVglsUiTest(launchLink = "vgleadsheets://offline") {
        awaitRoute("offline")
        assertExistsWhenShown(
            "Games, songs, and composers that you've asked to keep available offline. " +
                "Once you've marked some, they'll be here.",
        )
    }
}

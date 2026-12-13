package com.vgleadsheets.remaster.setlists

import net.sigmabeta.sage.appcomm.SageAction

/** What the Setlist screen's offline section sends. */
sealed class SetlistOfflineAction : SageAction() {
    data object DownloadClicked : SetlistOfflineAction()
    data object CancelClicked : SetlistOfflineAction()
    data object ResumeClicked : SetlistOfflineAction()
    data object StopKeepingClicked : SetlistOfflineAction()
}

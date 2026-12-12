package com.vgleadsheets.remaster.setlists

import net.sigmabeta.sage.appcomm.SageAction

sealed class SetlistAction : SageAction() {
    /** A known entry was tapped: read the Setlist from it. Unknown entries send nothing. */
    data class EntryClicked(val entryId: Long) : SetlistAction()
}

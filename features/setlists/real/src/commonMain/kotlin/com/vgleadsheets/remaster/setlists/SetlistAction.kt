package com.vgleadsheets.remaster.setlists

import net.sigmabeta.sage.appcomm.SageAction

sealed class SetlistAction : SageAction() {
    /** A known entry was tapped: open its Song. Unknown entries send nothing. */
    data class EntryClicked(val songId: Long) : SetlistAction()
}

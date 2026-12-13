package com.vgleadsheets.remaster.setlists

import net.sigmabeta.sage.appcomm.SageAction

sealed class SetlistAction : SageAction() {
    /** A known entry was tapped: read the Setlist from it. Unknown entries send nothing. */
    data class EntryClicked(val entryId: Long) : SetlistAction()

    /** The view row's Edit action: show the fixed edit header and make the entries editable. */
    data object EditClicked : SetlistAction()

    /** Leave edit mode, closing any open rename or delete prompt. */
    data object DoneClicked : SetlistAction()

    /** Open the inline rename row, closing the delete confirmation if it is open. */
    data object RenameClicked : SetlistAction()

    /** Open the inline delete confirmation, closing the rename row if it is open. */
    data object DeleteClicked : SetlistAction()

    /** An entry row was swiped away: remove that single occurrence, by entry id. */
    data class EntryRemoved(val entryId: Long) : SetlistAction()
}

package com.vgleadsheets.remaster.setlists

import net.sigmabeta.sage.appcomm.SageAction

sealed class SetlistsAction : SageAction() {
    data object NewSetlistClicked : SetlistsAction()
    data class SetlistClicked(val id: Long) : SetlistsAction()
}

package com.vgleadsheets.topbar

import net.sigmabeta.sage.appcomm.SageState

/** What the app's top bar shows beyond the screen's title: the selected part's id, once known. */
data class TopBarState(
    val selectedPart: String? = null,
) : SageState

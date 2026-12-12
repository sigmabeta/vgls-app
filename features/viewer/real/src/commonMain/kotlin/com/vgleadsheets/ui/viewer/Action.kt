package com.vgleadsheets.ui.viewer

import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.ui.pagestrip.TurnDirection

sealed class Action : SageAction() {
    data object ScreenClicked : Action()
    data object PrevButtonClicked : Action()
    data object NextButtonClicked : Action()
    data object LeftArrowPressed : Action()
    data object RightArrowPressed : Action()

    /** The page strip moved its Focused page to the 0-based [page]. */
    data class FocusedPageChanged(val page: Int) : Action()

    /**
     * A Turn in [direction] past the end of the Sheet, from a button, a key or a pedal, while the
     * reader is in a Setlist: open the neighbouring entry there.
     */
    data class TurnPastSheet(val direction: TurnDirection) : Action()
}

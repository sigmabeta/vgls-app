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
     * A Turn in [direction] past the end of the Sheet of the Setlist entry [fromEntryId], from a
     * button, a key or a pedal: open the neighbouring entry there. Once the reader has left that entry
     * (a pedal bounce, a key repeat, two quick taps), the Turn is stale and does nothing.
     */
    data class TurnPastSheet(val direction: TurnDirection, val fromEntryId: Long?) : Action()

    /**
     * The musician chose Skip on the Setlist entry [entryId], whose Sheet could not be opened: leave it
     * out of the rest of this reading pass and move on to the next entry the reader can open.
     */
    data class SkipEntry(val entryId: Long) : Action()
}

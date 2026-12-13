package com.vgleadsheets.ui.viewer

import net.sigmabeta.sage.appcomm.SageAction

sealed class Action : SageAction() {
    data object ScreenClicked : Action()
    data object PrevButtonClicked : Action()
    data object NextButtonClicked : Action()
    data object LeftArrowPressed : Action()
    data object RightArrowPressed : Action()

    /** The page strip moved its Focused page to the 0-based [page]. */
    data class FocusedPageChanged(val page: Int) : Action()

    /**
     * In a Setlist, the strip moved its Focused page to the 0-based [page] of the Setlist entry
     * [entryId]'s Sheet: by a Turn, a swipe, a scroll, or the entries changing under it.
     */
    data class EntryFocused(val entryId: Long, val page: Int) : Action()

    /**
     * The musician chose Skip on the Setlist entry [entryId], whose Sheet could not be opened: leave it
     * out of the rest of this reading pass. The strip then moves on to the next entry it can open.
     */
    data class SkipEntry(val entryId: Long) : Action()

    /**
     * In a Setlist, the strip's viewport holds [count] Pages side by side at the fitted size (1 in
     * portrait), rounded up: how far from the Focused page a Sheet may be on screen.
     */
    data class PagesInView(val count: Int) : Action()
}

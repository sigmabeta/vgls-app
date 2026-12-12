package com.vgleadsheets.ui.viewer

/** What the viewer was opened on. */
sealed interface ViewerArgs {
    /** One Sheet on its own, opened on the 0-based [page]. */
    data class Sheet(val songId: Long, val page: Long) : ViewerArgs

    /**
     * The Setlist entry [entryId] of the Setlist [setlistId], opened on its Page 1. Turns past either end
     * of its Sheet carry on into the neighbouring entries.
     */
    data class InSetlist(val setlistId: Long, val entryId: Long) : ViewerArgs
}

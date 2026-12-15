package com.vgleadsheets.repository

import com.vgleadsheets.model.time.Time
import kotlinx.coroutines.flow.Flow

/** Decides when the local catalog is refreshed from the VGLS API, and reports when it last changed there. */
interface UpdateManager {
    /** Makes the next update check ask the API, without waiting for the usual interval. */
    fun refresh()

    /** When the VGLS catalog was last updated on the server, as last reported by the API. */
    fun getLastApiUpdateTime(): Flow<Time>

    /** Checks the API and refreshes the catalog if it is out of date; false if either step failed. */
    suspend fun refreshAndAwait(): Boolean
}

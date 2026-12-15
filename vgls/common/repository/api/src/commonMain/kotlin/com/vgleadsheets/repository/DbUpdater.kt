package com.vgleadsheets.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Rewrites the local catalog from the VGLS API. */
interface DbUpdater {
    /**
     * How many refreshes have finished writing the catalog and handling the Sheets of the Songs they
     * changed; counts up from 0 once per completed refresh.
     */
    val completedRefreshes: StateFlow<Int>

    /** Empties the catalog tables. */
    suspend fun clearSheets()

    /** Fetches the catalog and writes it; emits true once written, false if the API had nothing to give. */
    fun refresh(): Flow<Boolean>
}

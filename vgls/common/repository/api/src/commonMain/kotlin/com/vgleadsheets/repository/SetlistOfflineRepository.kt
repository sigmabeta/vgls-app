package com.vgleadsheets.repository

import com.vgleadsheets.model.setlist.KeptSetlist
import kotlinx.coroutines.flow.Flow

/**
 * The Setlists kept available offline, separate from [SetlistRepository]: the request to keep each
 * one, whether Cancel paused it, and its Songs resolved against the catalog.
 */
interface SetlistOfflineRepository {
    /**
     * Counts completed catalog refreshes. A refresh deletes the stored Sheets of the Songs it
     * changed once its database writes are done, so the store is worth checking again after each.
     */
    val catalogRefreshes: Flow<Int>

    /** Every kept Setlist, with its Songs resolved; re-emitted only when that changes. */
    fun getKept(): Flow<List<KeptSetlist>>

    /** Keeps the Setlist available offline. A Setlist already kept keeps its paused state. */
    suspend fun keep(setlistId: Long)

    /** Cancel ([paused] true) or Resume ([paused] false) the Setlist's downloads. */
    suspend fun setPaused(setlistId: Long, paused: Boolean)

    /** Stops keeping the Setlist offline. Its downloaded Sheets stay where they are. */
    suspend fun release(setlistId: Long)
}

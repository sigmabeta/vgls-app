package com.vgleadsheets.database.source

import com.vgleadsheets.model.setlist.SetlistUpkeep
import kotlinx.coroutines.flow.Flow

/** The Setlists kept available offline. A Setlist's request goes when the Setlist does. */
interface SetlistUpkeepDataSource {
    /** Every kept Setlist with its entries' Song ids, re-emitted as requests or entries change. */
    fun getKept(): Flow<List<SetlistUpkeep>>

    /** Keeps the Setlist offline, from [timeMs]; one already kept stays as it is, one deleted gets nothing. */
    suspend fun keep(setlistId: Long, timeMs: Long)

    suspend fun setPaused(setlistId: Long, paused: Boolean)

    /** Stops keeping the Setlist offline. */
    suspend fun release(setlistId: Long)
}

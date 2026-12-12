package com.vgleadsheets.database.source

import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.model.setlist.SetlistEntry
import kotlinx.coroutines.flow.Flow

interface SetlistDataSource {
    /** Every Setlist, most recently updated first. */
    fun getAll(): Flow<List<Setlist>>

    /** The Setlist with [id], or null when there is none. */
    fun getSetlist(id: Long): Flow<Setlist?>

    /** The entries of the Setlist with [setlistId], in running order, with the Song unresolved. */
    fun getEntries(setlistId: Long): Flow<List<SetlistEntry>>

    suspend fun getAllNames(): List<String>

    /** Saves a new, empty Setlist called [name], created and updated at [timeMs]; returns its id. */
    suspend fun addSetlist(name: String, timeMs: Long): Long

    /**
     * Appends [songId] to the Setlist with [setlistId], at the end of its running order, and stamps
     * the Setlist as updated at [timeMs]. Returns the new entry's id.
     */
    suspend fun addEntry(setlistId: Long, songId: Long, timeMs: Long): Long
}

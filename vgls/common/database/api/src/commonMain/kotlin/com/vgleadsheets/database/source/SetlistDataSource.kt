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
     * Saves a new Setlist called [name], created and updated at [timeMs], with [firstSongId] as its
     * entry at position 0 when non-null, in one transaction; returns its id.
     */
    suspend fun addSetlistWithEntry(name: String, firstSongId: Long?, timeMs: Long): Long

    /**
     * Appends [songId] to the Setlist with [setlistId], at the end of its running order, and stamps
     * the Setlist as updated at [timeMs]. Returns the new entry's id.
     */
    suspend fun addEntry(setlistId: Long, songId: Long, timeMs: Long): Long

    /** Renames the Setlist with [id] to [name] and stamps it as updated at [timeMs]. */
    suspend fun renameSetlist(id: Long, name: String, timeMs: Long)

    /**
     * Rewrites the running order of the Setlist with [setlistId] to [entryIdsInOrder] (positions
     * 0..n-1) and stamps the Setlist as updated at [timeMs], in one transaction.
     */
    suspend fun reorderEntries(setlistId: Long, entryIdsInOrder: List<Long>, timeMs: Long)

    /**
     * Removes the single entry [entryId] from the Setlist with [setlistId] and stamps the Setlist as
     * updated at [timeMs], in one transaction.
     */
    suspend fun removeEntry(setlistId: Long, entryId: Long, timeMs: Long)

    /** Deletes the Setlist with [id]; its entries go with it. */
    suspend fun deleteSetlist(id: Long)
}

package com.vgleadsheets.repository

import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.model.setlist.SetlistEntry
import kotlinx.coroutines.flow.Flow

/** The musician's saved, named sequences of Songs, with their entries resolved against the catalog. */
interface SetlistRepository {
    /** Every Setlist, most recently updated first. */
    fun getAll(): Flow<List<Setlist>>

    /** The Setlist with [id], or null once there is none. */
    fun getSetlist(id: Long): Flow<Setlist?>

    /**
     * The entries of the Setlist with [setlistId], in running order, with each Song resolved. They are
     * resolved again whenever either the entry rows or the catalog change.
     */
    fun getEntries(setlistId: Long): Flow<List<SetlistEntry>>

    /**
     * Saves a new, empty Setlist named by [defaultName] with the smallest positive number no
     * existing Setlist's name already uses, and returns its id.
     */
    suspend fun createSetlist(defaultName: (Int) -> String): Long

    /**
     * Saves a new Setlist named as [createSetlist] names it, with [songId] as its only entry, and
     * returns it. Used when a musician adds a Song to a Setlist that does not exist yet.
     */
    suspend fun createSetlistWithSong(
        songId: Long,
        defaultName: (Int) -> String,
    ): Setlist

    /** Appends [songId] to the end of the Setlist's running order and marks it updated. */
    suspend fun addEntry(setlistId: Long, songId: Long)

    /** Renames the Setlist with [id] to [name] and marks it updated. */
    suspend fun rename(id: Long, name: String)

    /** Rewrites the running order of the Setlist with [setlistId] to [entryIdsInOrder]. */
    suspend fun reorderEntries(setlistId: Long, entryIdsInOrder: List<Long>)

    /** Removes the single entry [entryId] from the Setlist with [setlistId] and marks it updated. */
    suspend fun removeEntry(setlistId: Long, entryId: Long)

    /** Deletes the Setlist with [id], entries, offline request and all. No Sheet file is deleted. */
    suspend fun delete(id: Long)
}

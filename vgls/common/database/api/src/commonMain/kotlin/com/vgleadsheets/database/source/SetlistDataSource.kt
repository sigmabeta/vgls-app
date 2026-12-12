package com.vgleadsheets.database.source

import com.vgleadsheets.model.setlist.Setlist
import kotlinx.coroutines.flow.Flow

interface SetlistDataSource {
    /** Every Setlist, most recently updated first. */
    fun getAll(): Flow<List<Setlist>>

    /** The Setlist with [id], or null when there is none. */
    fun getSetlist(id: Long): Flow<Setlist?>

    suspend fun getAllNames(): List<String>

    /** Saves a new, empty Setlist called [name], created and updated at [timeMs]; returns its id. */
    suspend fun addSetlist(name: String, timeMs: Long): Long
}

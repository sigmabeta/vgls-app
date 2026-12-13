package com.vgleadsheets.database.android.dao

import androidx.room.Dao
import androidx.room.Query
import com.vgleadsheets.database.android.enitity.SetlistEntity
import com.vgleadsheets.database.android.enitity.SetlistEntryEntity
import com.vgleadsheets.database.android.enitity.SetlistUpkeepEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SetlistUpkeepRoomDao {
    /**
     * Keeps a Setlist offline, from [timeMs]. A Setlist already kept keeps its row, and so its paused
     * state; a Setlist that no longer exists (deleted a moment ago) gets none.
     */
    @Query(QUERY_KEEP)
    suspend fun keep(setlistId: Long, timeMs: Long)

    @Query(QUERY_SET_PAUSED)
    suspend fun setPaused(setlistId: Long, paused: Boolean)

    @Query(QUERY_DELETE)
    suspend fun delete(setlistId: Long)

    /**
     * One row per entry of every kept Setlist, in running order, and one row with a null
     * [SetlistUpkeepRow.songId] for a kept Setlist with no entries.
     */
    @Query(QUERY_KEPT)
    fun getKept(): Flow<List<SetlistUpkeepRow>>

    companion object {
        private const val TABLE = SetlistUpkeepEntity.TABLE
        private const val TABLE_ENTRY = SetlistEntryEntity.TABLE
        private const val TABLE_SETLIST = SetlistEntity.TABLE

        const val QUERY_KEEP = "INSERT OR IGNORE INTO $TABLE (setlistId, paused, requestedAt) " +
            "SELECT id, 0, :timeMs FROM $TABLE_SETLIST WHERE id = :setlistId"

        const val QUERY_SET_PAUSED = "UPDATE $TABLE SET paused = :paused WHERE setlistId = :setlistId"
        const val QUERY_DELETE = "DELETE FROM $TABLE WHERE setlistId = :setlistId"
        const val QUERY_KEPT = "SELECT u.setlistId AS setlistId, u.paused AS paused, e.songId AS songId " +
            "FROM $TABLE u LEFT JOIN $TABLE_ENTRY e ON e.setlistId = u.setlistId " +
            "ORDER BY u.setlistId, e.position, e.id"
    }
}

data class SetlistUpkeepRow(
    val setlistId: Long,
    val paused: Boolean,
    val songId: Long?,
)

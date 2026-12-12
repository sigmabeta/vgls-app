package com.vgleadsheets.database.android.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.vgleadsheets.database.android.enitity.SetlistEntryEntity
import com.vgleadsheets.database.android.enitity.SetlistUpkeepEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SetlistUpkeepRoomDao {
    /** Keeps a Setlist offline; a Setlist already kept keeps its row, and so its paused state. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: SetlistUpkeepEntity)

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

package com.vgleadsheets.database.android.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.vgleadsheets.database.android.dao.RoomDao.Companion.GET
import com.vgleadsheets.database.android.dao.RoomDao.Companion.WHERE_SINGLE
import com.vgleadsheets.database.android.enitity.SetlistEntity
import com.vgleadsheets.database.android.enitity.SetlistEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SetlistRoomDao {
    @Insert
    suspend fun insert(entity: SetlistEntity): Long

    @Insert
    suspend fun insertEntry(entity: SetlistEntryEntity): Long

    @Query(QUERY_SINGLE)
    fun getSetlist(id: Long): Flow<SetlistEntity?>

    @Query(QUERY_ALL)
    fun getAll(): Flow<List<SetlistEntity>>

    @Query(QUERY_ENTRIES)
    fun getEntries(setlistId: Long): Flow<List<SetlistEntryEntity>>

    @Query(QUERY_NAMES)
    suspend fun getAllNames(): List<String>

    @Query(QUERY_NEXT_POSITION)
    suspend fun nextPosition(setlistId: Long): Int

    @Query(QUERY_TOUCH)
    suspend fun touch(id: Long, timeMs: Long)

    /**
     * Appends [songId] at the end of the Setlist's running order and stamps the Setlist updated, in
     * one transaction, so a reader never sees the entry without the bumped [SetlistEntity.updatedAt].
     */
    @Transaction
    suspend fun appendEntry(setlistId: Long, songId: Long, timeMs: Long): Long {
        val id = insertEntry(
            SetlistEntryEntity(
                setlistId = setlistId,
                songId = songId,
                position = nextPosition(setlistId),
            )
        )
        touch(setlistId, timeMs)
        return id
    }

    companion object {
        private const val TABLE = SetlistEntity.TABLE
        private const val TABLE_ENTRY = SetlistEntryEntity.TABLE

        const val QUERY_SINGLE = "$GET $TABLE $WHERE_SINGLE"
        const val QUERY_ALL = "$GET $TABLE ORDER BY updatedAt DESC, id DESC"
        const val QUERY_ENTRIES = "$GET $TABLE_ENTRY WHERE setlistId = :setlistId ORDER BY position, id"
        const val QUERY_NAMES = "SELECT name FROM $TABLE"
        const val QUERY_NEXT_POSITION =
            "SELECT COALESCE(MAX(position), -1) + 1 FROM $TABLE_ENTRY WHERE setlistId = :setlistId"
        const val QUERY_TOUCH = "UPDATE $TABLE SET updatedAt = :timeMs WHERE id = :id"
    }
}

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

    @Query(QUERY_RENAME)
    suspend fun rename(id: Long, name: String, timeMs: Long)

    @Query(QUERY_SET_POSITION)
    suspend fun setPosition(id: Long, position: Int)

    @Query(QUERY_DELETE_ENTRY)
    suspend fun deleteEntry(id: Long)

    @Query(QUERY_DELETE)
    suspend fun delete(id: Long)

    /**
     * Saves a new Setlist called [name] and, when [firstSongId] is non-null, its entry at position 0,
     * in one transaction, so a failed entry write leaves no empty Setlist behind.
     */
    @Transaction
    suspend fun insertWithEntry(name: String, firstSongId: Long?, timeMs: Long): Long {
        val id = insert(SetlistEntity(name = name, createdAt = timeMs, updatedAt = timeMs))
        if (firstSongId != null) {
            insertEntry(
                SetlistEntryEntity(
                    setlistId = id,
                    songId = firstSongId,
                    position = 0,
                )
            )
            touch(id, timeMs)
        }
        return id
    }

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

    /**
     * Rewrites every entry's [SetlistEntryEntity.position] to its place in [entryIds], and stamps the
     * Setlist updated, in one transaction, so the running order is never left half-moved.
     */
    @Transaction
    suspend fun reorderEntries(setlistId: Long, entryIds: List<Long>, timeMs: Long) {
        entryIds.forEachIndexed { position, id -> setPosition(id, position) }
        touch(setlistId, timeMs)
    }

    /**
     * Removes the single entry [entryId] from the Setlist with [setlistId] and stamps the Setlist
     * updated, in one transaction. Other entries — including repeats of the same Song — stay put.
     */
    @Transaction
    suspend fun removeEntry(setlistId: Long, entryId: Long, timeMs: Long) {
        deleteEntry(entryId)
        touch(setlistId, timeMs)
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
        const val QUERY_RENAME = "UPDATE $TABLE SET name = :name, updatedAt = :timeMs WHERE id = :id"
        const val QUERY_SET_POSITION = "UPDATE $TABLE_ENTRY SET position = :position WHERE id = :id"
        const val QUERY_DELETE_ENTRY = "DELETE FROM $TABLE_ENTRY WHERE id = :id"
        const val QUERY_DELETE = "DELETE FROM $TABLE WHERE id = :id"
    }
}

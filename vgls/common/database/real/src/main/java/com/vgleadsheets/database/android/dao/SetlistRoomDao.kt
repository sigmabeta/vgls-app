package com.vgleadsheets.database.android.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.vgleadsheets.database.android.dao.RoomDao.Companion.GET
import com.vgleadsheets.database.android.dao.RoomDao.Companion.WHERE_SINGLE
import com.vgleadsheets.database.android.enitity.SetlistEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SetlistRoomDao {
    @Insert
    suspend fun insert(entity: SetlistEntity): Long

    @Query(QUERY_SINGLE)
    fun getSetlist(id: Long): Flow<SetlistEntity?>

    @Query(QUERY_ALL)
    fun getAll(): Flow<List<SetlistEntity>>

    @Query(QUERY_NAMES)
    suspend fun getAllNames(): List<String>

    companion object {
        private const val TABLE = SetlistEntity.TABLE

        const val QUERY_SINGLE = "$GET $TABLE $WHERE_SINGLE"
        const val QUERY_ALL = "$GET $TABLE ORDER BY updatedAt DESC, id DESC"
        const val QUERY_NAMES = "SELECT name FROM $TABLE"
    }
}

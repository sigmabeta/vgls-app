package com.vgleadsheets.database.android.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.vgleadsheets.database.android.enitity.PendingSheetChangeEntity

@Dao
interface PendingSheetChangeRoomDao {
    @Query(QUERY_ALL)
    suspend fun getAll(): List<PendingSheetChangeEntity>

    @Insert
    suspend fun insert(entities: List<PendingSheetChangeEntity>)

    @Query(QUERY_REMOVE)
    suspend fun remove(ids: List<Long>)

    companion object {
        private const val TABLE = PendingSheetChangeEntity.TABLE

        const val QUERY_ALL = "SELECT * FROM $TABLE ORDER BY id"
        const val QUERY_REMOVE = "DELETE FROM $TABLE WHERE id IN (:ids)"
    }
}

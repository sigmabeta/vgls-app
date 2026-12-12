package com.vgleadsheets.database.android.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import com.vgleadsheets.database.android.enitity.RetainedSheetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RetainedSheetRoomDao {
    @Query(QUERY_ALL)
    fun getAll(): Flow<List<RetainedSheetEntity>>

    @Upsert
    suspend fun upsert(entity: RetainedSheetEntity)

    @Query(QUERY_MARK_OUTDATED)
    suspend fun markOutdated(songIds: List<Long>)

    @Query(QUERY_REMOVE)
    suspend fun remove(songIds: List<Long>)

    companion object {
        private const val TABLE = RetainedSheetEntity.TABLE

        const val QUERY_ALL = "SELECT * FROM $TABLE ORDER BY songId, partApiId, isAlternate"
        const val QUERY_MARK_OUTDATED = "UPDATE $TABLE SET outdated = 1 WHERE songId IN (:songIds)"
        const val QUERY_REMOVE = "DELETE FROM $TABLE WHERE songId IN (:songIds)"
    }
}

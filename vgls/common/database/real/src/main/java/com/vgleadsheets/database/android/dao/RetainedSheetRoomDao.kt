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

    @Query(QUERY_ONE)
    suspend fun getOne(songId: Long, partApiId: String, isAlternate: Boolean): RetainedSheetEntity?

    @Query(QUERY_SONGS_NAMING)
    suspend fun songsNaming(fileName: String, partApiId: String, isAlternate: Boolean): List<Long>

    @Upsert
    suspend fun upsert(entity: RetainedSheetEntity)

    @Query(QUERY_MARK_OUTDATED)
    suspend fun markOutdated(songIds: List<Long>)

    @Query(QUERY_MARK_OUTDATED_BEFORE)
    suspend fun markOutdatedBefore(songIds: List<Long>, verifiedBefore: Long)

    @Query(QUERY_REMOVE_ONE)
    suspend fun removeOne(songId: Long, partApiId: String, isAlternate: Boolean)

    @Query(QUERY_REMOVE)
    suspend fun remove(songIds: List<Long>)

    companion object {
        private const val TABLE = RetainedSheetEntity.TABLE

        const val QUERY_ALL = "SELECT * FROM $TABLE ORDER BY songId, partApiId, isAlternate"
        const val QUERY_ONE =
            "SELECT * FROM $TABLE WHERE songId = :songId AND partApiId = :partApiId AND isAlternate = :isAlternate"
        const val QUERY_SONGS_NAMING = "SELECT songId FROM $TABLE WHERE fileName = :fileName " +
            "AND partApiId = :partApiId AND isAlternate = :isAlternate"
        const val QUERY_MARK_OUTDATED = "UPDATE $TABLE SET outdated = 1 WHERE songId IN (:songIds)"
        const val QUERY_MARK_OUTDATED_BEFORE =
            "UPDATE $TABLE SET outdated = 1 WHERE songId IN (:songIds) AND verifiedAt < :verifiedBefore"
        const val QUERY_REMOVE_ONE =
            "DELETE FROM $TABLE WHERE songId = :songId AND partApiId = :partApiId AND isAlternate = :isAlternate"
        const val QUERY_REMOVE = "DELETE FROM $TABLE WHERE songId IN (:songIds)"
    }
}

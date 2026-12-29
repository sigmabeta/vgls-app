package com.vgleadsheets.database.source

import com.vgleadsheets.model.history.SongPlayCount
import kotlinx.coroutines.flow.Flow

interface SongPlayCountDataSource {
    suspend fun incrementPlayCount(songId: Long, mostRecentPlay: Long)

    fun getPlayCount(songId: Long): Flow<SongPlayCount?>

    /** Every played Song's count, in no particular order. */
    fun getAll(): Flow<List<SongPlayCount>>

    /** The counts of the few most played Songs, most played first. */
    fun getMostPlays(): Flow<List<SongPlayCount>>

    suspend fun nukeTable()
}

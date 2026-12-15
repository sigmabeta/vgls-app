package com.vgleadsheets.repository

import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.updates.OfflineJobStatus
import com.vgleadsheets.model.updates.OfflineUpdateResult
import kotlinx.coroutines.flow.Flow

/**
 * The Songs, Games and Composers the musician marked to keep offline, and the results of the offline
 * update jobs. It lives in the JVM-shared source set because [OfflineUpdateResult] does.
 */
interface OfflineRepository {
    suspend fun addOfflineSong(id: Long)

    suspend fun setSongLastDownloaded(songId: Long, timestamp: Long)

    suspend fun removeOfflineSong(id: Long)

    fun getAllSongs(): Flow<List<Song>>

    /** The ids of the Songs with an Offline mark of their own, whether or not the catalog has them. */
    suspend fun getOfflineSongIds(): List<Long>

    fun isOfflineSong(id: Long): Flow<Boolean>

    suspend fun addOfflineComposer(id: Long)

    suspend fun removeOfflineComposer(id: Long)

    fun getAllComposers(): Flow<List<Composer>>

    fun isOfflineComposer(id: Long): Flow<Boolean>

    suspend fun addOfflineGame(id: Long)

    suspend fun removeOfflineGame(id: Long)

    fun isOfflineGame(id: Long): Flow<Boolean>

    fun getAllGames(): Flow<List<Game>>

    /** Every Song of every Game marked offline. */
    fun getAllGameSongs(): Flow<List<Song>>

    /** Every Song of every Composer marked offline. */
    fun getAllComposerSongs(): Flow<List<Song>>

    fun getAllUpdateResults(): Flow<List<OfflineUpdateResult>>

    suspend fun insertUpdateResult(successfulOfflines: Int, status: OfflineJobStatus)
}

package com.vgleadsheets.repository

import com.vgleadsheets.conversion.mapListNotNullTo
import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.DbStatisticsDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.OfflineComposerDataSource
import com.vgleadsheets.database.source.OfflineGameDataSource
import com.vgleadsheets.database.source.OfflineSongDataSource
import com.vgleadsheets.database.source.OfflineUpdateResultDataSource
import com.vgleadsheets.model.time.TimeType
import com.vgleadsheets.model.updates.OfflineJobStatus
import com.vgleadsheets.model.updates.OfflineUpdateResult
import net.sigmabeta.sage.time.TimeProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

class RealOfflineRepository(
    private val songDataSource: SongDataSource,
    private val composerDataSource: ComposerDataSource,
    private val gameDataSource: GameDataSource,
    private val offlineSongDataSource: OfflineSongDataSource,
    private val offlineComposerDataSource: OfflineComposerDataSource,
    private val offlineGameDataSource: OfflineGameDataSource,
    private val offlineUpdateResultDataSource: OfflineUpdateResultDataSource,
    private val dbStatisticsDataSource: DbStatisticsDataSource,
    private val threeTenTime: TimeProvider,
) : OfflineRepository {
    override suspend fun addOfflineSong(id: Long) {
        offlineSongDataSource.addOffline(id)
    }

    override suspend fun setSongLastDownloaded(songId: Long, timestamp: Long) {
        songDataSource.setLastDownloaded(songId, timestamp)
    }

    override suspend fun removeOfflineSong(id: Long) {
        offlineSongDataSource.removeOffline(id)
    }

    override fun getAllSongs() = offlineSongDataSource
        .getAll()
        .mapListNotNullTo {
            songDataSource.getOneByIdOrNull(it.id)
        }

    /** The ids of the Songs with an Offline mark of their own, whether or not the catalog has them. */
    override suspend fun getOfflineSongIds(): List<Long> = offlineSongDataSource.getAll().first().map { it.id }

    override fun isOfflineSong(id: Long) = offlineSongDataSource.isOfflineSong(id)

    override suspend fun addOfflineComposer(id: Long) {
        offlineComposerDataSource.addOffline(id)
    }

    override suspend fun removeOfflineComposer(id: Long) {
        offlineComposerDataSource.removeOffline(id)
    }

    override fun getAllComposers() = offlineComposerDataSource
        .getAll()
        .mapListNotNullTo {
            composerDataSource.getOneByIdOrNull(it.id)
        }

    override fun isOfflineComposer(id: Long) = offlineComposerDataSource.isOfflineComposer(id)

    override suspend fun addOfflineGame(id: Long) {
        offlineGameDataSource.addOffline(id)
    }

    override suspend fun removeOfflineGame(id: Long) {
        offlineGameDataSource.removeOffline(id)
    }

    override fun isOfflineGame(id: Long) = offlineGameDataSource.isOfflineGame(id)

    override fun getAllGames() = offlineGameDataSource
        .getAll()
        .mapListNotNullTo {
            gameDataSource.getOneByIdOrNull(it.id)
        }

    override fun getAllGameSongs() = offlineGameDataSource
        .getAll()
        .map { games ->
            games.flatMap { offline ->
                songDataSource.getSongsForGameSync(offline.id)
            }
        }

    override fun getAllComposerSongs() = offlineComposerDataSource
        .getAll()
        .map { composers ->
            composers.flatMap { offline ->
                songDataSource.getSongsForComposerSync(offline.id)
            }
        }

    override fun getAllUpdateResults() = offlineUpdateResultDataSource.getAll()

    override suspend fun insertUpdateResult(successfulOfflines: Int, status: OfflineJobStatus) {
        val serverUpdateTimeMs = dbStatisticsDataSource
            .getTime(TimeType.LAST_VGLS_UPDATE.ordinal)
            .first()
            .timeMs
        val serverUpdateTime = Instant.fromEpochMilliseconds(serverUpdateTimeMs)

        offlineUpdateResultDataSource.insert(
            OfflineUpdateResult(
                id = 0,
                dateTime = threeTenTime.now(),
                serverUpdateTime = serverUpdateTime,
                updatedSongs = 0,
                successfulOfflines = successfulOfflines,
                status = status,
            )
        )
    }
}

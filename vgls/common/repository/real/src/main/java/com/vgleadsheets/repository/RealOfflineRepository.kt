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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

/**
 * Room-backed [OfflineRepository].
 *
 * Each list re-resolves its stored catalog ids when its catalog table changes, so a list opened while
 * the catalog is missing rows picks them up after a refresh without reopening. A catalog write that
 * leaves the resolved list alone does not re-emit it.
 */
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
    private val songCatalogChanges: Flow<Long> = flowOf(0L),
    private val composerCatalogChanges: Flow<Long> = flowOf(0L),
    private val gameCatalogChanges: Flow<Long> = flowOf(0L),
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
        .onCatalogChange(songCatalogChanges)
        .mapListNotNullTo {
            songDataSource.getOneByIdOrNull(it.id)
        }
        .distinctUntilChanged()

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
        .onCatalogChange(composerCatalogChanges)
        .mapListNotNullTo {
            composerDataSource.getOneByIdOrNull(it.id)
        }
        .distinctUntilChanged()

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
        .onCatalogChange(gameCatalogChanges)
        .mapListNotNullTo {
            gameDataSource.getOneByIdOrNull(it.id)
        }
        .distinctUntilChanged()

    override fun getAllGameSongs() = offlineGameDataSource
        .getAll()
        .onCatalogChange(songCatalogChanges)
        .map { games ->
            games.flatMap { offline ->
                songDataSource.getSongsForGameSync(offline.id)
            }
        }
        .distinctUntilChanged()

    override fun getAllComposerSongs() = offlineComposerDataSource
        .getAll()
        .onCatalogChange(songCatalogChanges)
        .map { composers ->
            composers.flatMap { offline ->
                songDataSource.getSongsForComposerSync(offline.id)
            }
        }
        .distinctUntilChanged()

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

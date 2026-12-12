package com.vgleadsheets.repository

import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.OfflineComposerDataSource
import com.vgleadsheets.database.source.OfflineGameDataSource
import com.vgleadsheets.database.source.OfflineSongDataSource
import com.vgleadsheets.database.source.SetlistUpkeepDataSource
import com.vgleadsheets.downloader.ProtectedSongs
import kotlinx.coroutines.flow.first

/**
 * The Songs kept offline: those with an ordinary Offline mark of their own, their Game's or a
 * Composer's, and those in a kept Setlist (paused or not).
 *
 * It reads the marks' data sources rather than [OfflineRepository], which tells the retention when
 * a mark is removed, so the two don't depend on each other.
 */
class KeptSongs(
    private val offlineSongs: OfflineSongDataSource,
    private val offlineGames: OfflineGameDataSource,
    private val offlineComposers: OfflineComposerDataSource,
    private val songs: SongDataSource,
    private val setlistUpkeep: SetlistUpkeepDataSource,
) : ProtectedSongs {
    override suspend fun songIds(): Set<Long> = buildSet {
        offlineSongs.getAll().first().mapTo(this) { it.id }
        offlineGames.getAll().first().forEach { game -> songs.getSongsForGameSync(game.id).mapTo(this) { it.id } }
        offlineComposers.getAll().first().forEach { composer ->
            songs.getSongsForComposerSync(composer.id).mapTo(this) { it.id }
        }
        setlistUpkeep.getKept().first().forEach { addAll(it.songIds) }
    }
}

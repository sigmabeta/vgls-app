package com.vgleadsheets.repository

import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.OfflineComposerDataSource
import com.vgleadsheets.database.source.OfflineGameDataSource
import com.vgleadsheets.database.source.OfflineSongDataSource
import com.vgleadsheets.database.source.SetlistUpkeepDataSource
import com.vgleadsheets.downloader.ProtectedSongs
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * The Songs kept offline: those with an ordinary Offline mark of their own, their Game's or a
 * Composer's, and those in a kept Setlist (paused or not).
 *
 * It reads the marks' data sources rather than the `OfflineRepository`, which tells the retention when
 * a mark is removed, so the two don't depend on each other.
 *
 * Each call reads the marks and the kept Setlists, so one added or removed before it counts; they
 * are small. The Songs of each Offline Game and Composer, which are many and change only when a
 * catalog refresh writes the catalog, are read once and remembered until a refresh begins (see
 * [catalogChanging]); while one is under way they are read on each call. Watching the marks' flows
 * instead would leave a moment after each write when a call still sees the old marks.
 *
 * Nothing here takes a lock: what it remembers is touched only on [confined], one coroutine at a
 * time, and never while it reads a data source.
 *
 * @param confined runs the bookkeeping, one coroutine at a time (`limitedParallelism(1)`).
 */
class KeptSongs(
    private val offlineSongs: OfflineSongDataSource,
    private val offlineGames: OfflineGameDataSource,
    private val offlineComposers: OfflineComposerDataSource,
    private val songs: SongDataSource,
    private val setlistUpkeep: SetlistUpkeepDataSource,
    private val confined: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1),
) : ProtectedSongs {
    /** What the catalog said lately; replaced, never changed, and only on [confined]. */
    private var catalog = CatalogView()

    override suspend fun songIds(): Set<Long> {
        val view = bookkeeping { catalog }
        val games = offlineGames.getAll().first().map { it.id }
        val composers = offlineComposers.getAll().first().map { it.id }
        val gameSongs = view.gameSongs.forMarked(games) { songs.getSongsForGameSync(it).map { song -> song.id } }
        val composerSongs = view.composerSongs.forMarked(composers) { composer ->
            songs.getSongsForComposerSync(composer).map { it.id }
        }
        // Not when a refresh began since view was read: what was read may be from before its commit.
        if (view.refreshing == 0) {
            bookkeeping {
                if (catalog === view) catalog = view.copy(gameSongs = gameSongs, composerSongs = composerSongs)
            }
        }

        return buildSet {
            offlineSongs.getAll().first().mapTo(this) { it.id }
            gameSongs.values.forEach(::addAll)
            composerSongs.values.forEach(::addAll)
            setlistUpkeep.getKept().first().forEach { addAll(it.songIds) }
        }
    }

    /**
     * Forgets the catalog's Songs as [block], a refresh, begins and once more as it ends; meanwhile,
     * each call reads them again and none is remembered.
     */
    override suspend fun <T> catalogChanging(block: suspend () -> T): T {
        bookkeeping { catalog = CatalogView(refreshing = catalog.refreshing + 1) }
        try {
            return block()
        } finally {
            bookkeeping { catalog = CatalogView(refreshing = catalog.refreshing - 1) }
        }
    }

    /** The marked ids' Songs: those remembered, and the others read now. */
    private suspend fun Map<Long, List<Long>>.forMarked(
        ids: List<Long>,
        songsOf: suspend (Long) -> List<Long>,
    ): Map<Long, List<Long>> = ids.associateWith { id -> this[id] ?: songsOf(id) }

    /**
     * Runs [action] on [confined] to the end even when the caller is cancelled, so a refresh's
     * beginning and end are always both counted.
     */
    private suspend fun <T> bookkeeping(action: () -> T): T = withContext(NonCancellable + confined) { action() }

    /**
     * The Songs of the Offline Games and Composers as the catalog had them, while [refreshing]
     * refreshes are under way. Each refresh's beginning and end puts a new one in place, so a call
     * that finds the one it began with still there knows no refresh began meanwhile.
     */
    private class CatalogView(
        val refreshing: Int = 0,
        val gameSongs: Map<Long, List<Long>> = emptyMap(),
        val composerSongs: Map<Long, List<Long>> = emptyMap(),
    ) {
        fun copy(gameSongs: Map<Long, List<Long>>, composerSongs: Map<Long, List<Long>>) =
            CatalogView(refreshing, gameSongs, composerSongs)
    }
}

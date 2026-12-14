package com.vgleadsheets.repository

import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.OfflineComposerDataSource
import com.vgleadsheets.database.source.OfflineGameDataSource
import com.vgleadsheets.database.source.OfflineSongDataSource
import com.vgleadsheets.database.source.SetlistUpkeepDataSource
import com.vgleadsheets.downloader.ProtectedSongs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update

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
 */
class KeptSongs(
    private val offlineSongs: OfflineSongDataSource,
    private val offlineGames: OfflineGameDataSource,
    private val offlineComposers: OfflineComposerDataSource,
    private val songs: SongDataSource,
    private val setlistUpkeep: SetlistUpkeepDataSource,
) : ProtectedSongs {
    /** What the catalog said lately. Nothing locks it: it changes only by compare-and-set. */
    private val catalog = MutableStateFlow(CatalogView())

    override suspend fun songIds(): Set<Long> {
        val view = catalog.value
        val games = offlineGames.getAll().first().map { it.id }
        val composers = offlineComposers.getAll().first().map { it.id }
        val gameSongs = view.gameSongs.forMarked(games) { songs.getSongsForGameSync(it).map { song -> song.id } }
        val composerSongs = view.composerSongs.forMarked(composers) { composer ->
            songs.getSongsForComposerSync(composer).map { it.id }
        }
        // Not when a refresh began since view was read: what was read may be from before its commit.
        if (view.refreshing == 0) {
            catalog.compareAndSet(view, view.copy(gameSongs = gameSongs, composerSongs = composerSongs))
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
        catalog.update { it.next(refreshing = it.refreshing + 1) }
        try {
            return block()
        } finally {
            catalog.update { it.next(refreshing = it.refreshing - 1) }
        }
    }

    /** The marked ids' Songs: those remembered, and the others read now. */
    private suspend fun Map<Long, List<Long>>.forMarked(
        ids: List<Long>,
        songsOf: suspend (Long) -> List<Long>,
    ): Map<Long, List<Long>> = ids.associateWith { id -> this[id] ?: songsOf(id) }

    /**
     * The Songs of the Offline Games and Composers as the catalog had them at [generation], which
     * counts each refresh's beginning and end, while [refreshing] refreshes are under way.
     */
    private data class CatalogView(
        val generation: Long = 0,
        val refreshing: Int = 0,
        val gameSongs: Map<Long, List<Long>> = emptyMap(),
        val composerSongs: Map<Long, List<Long>> = emptyMap(),
    ) {
        fun next(refreshing: Int) = CatalogView(generation = generation + 1, refreshing = refreshing)
    }
}

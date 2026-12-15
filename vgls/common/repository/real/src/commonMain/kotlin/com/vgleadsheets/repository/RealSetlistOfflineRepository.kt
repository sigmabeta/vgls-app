package com.vgleadsheets.repository

import com.vgleadsheets.database.source.SetlistUpkeepDataSource
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.setlist.KeptSetlist
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import net.sigmabeta.sage.time.TimeProvider

/**
 * The Setlists kept available offline, separate from [SetlistRepository]: the request to keep each
 * one, whether Cancel paused it, and its Songs resolved against the catalog.
 *
 * [catalogChanges] emits whenever the catalog's Songs change (a refresh), so a kept Setlist's Songs
 * are resolved again: a Song can gain an alternate, change its file, or leave the catalog. A repeat of
 * the value it last emitted changes nothing, so it resolves nothing again.
 * [catalogRefreshes] ticks once a refresh has also cleared the files of the Songs it changed.
 */
class RealSetlistOfflineRepository(
    private val upkeepDataSource: SetlistUpkeepDataSource,
    private val songLookup: SongLookup,
    private val timeProvider: TimeProvider,
    private val catalogChanges: Flow<Any?> = flowOf(Unit),
    /**
     * Counts completed catalog refreshes. A refresh deletes the stored Sheets of the Songs it
     * changed once its database writes are done, so the store is worth checking again after each.
     */
    override val catalogRefreshes: Flow<Int> = flowOf(0),
) : SetlistOfflineRepository {
    /** Every kept Setlist, with its Songs resolved; re-emitted only when that changes. */
    override fun getKept(): Flow<List<KeptSetlist>> = upkeepDataSource
        .getKept()
        .combine(catalogChanges.distinctUntilChanged().onStart { emit(Unit) }) { kept, _ -> kept }
        .map { kept ->
            val songs = mutableMapOf<Long, Song?>()
            kept.map { upkeep ->
                val ids = upkeep.songIds.distinct()
                val resolved = ids.associateWith { id -> songs.getOrPut(id) { songLookup.songWithId(id) } }
                KeptSetlist(
                    setlistId = upkeep.setlistId,
                    paused = upkeep.paused,
                    songs = resolved.values.filterNotNull(),
                    unknownSongIds = resolved.filterValues { it == null }.keys,
                )
            }
        }
        .distinctUntilChanged()

    /** Keeps the Setlist available offline. A Setlist already kept keeps its paused state. */
    override suspend fun keep(setlistId: Long) {
        upkeepDataSource.keep(setlistId, timeProvider.now().toEpochMilliseconds())
    }

    /** Cancel ([paused] true) or Resume ([paused] false) the Setlist's downloads. */
    override suspend fun setPaused(setlistId: Long, paused: Boolean) {
        upkeepDataSource.setPaused(setlistId, paused)
    }

    /** Stops keeping the Setlist offline. Its downloaded Sheets stay where they are. */
    override suspend fun release(setlistId: Long) {
        upkeepDataSource.release(setlistId)
    }
}

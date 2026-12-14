package com.vgleadsheets.repository

import com.vgleadsheets.database.source.SetlistDataSource
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.model.setlist.SetlistEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import net.sigmabeta.sage.time.TimeProvider

/**
 * Resolves a stored Song id against the catalog, returning null once the catalog no longer has it.
 * A Setlist entry outlives its Song, so this must never fail for a missing id.
 */
fun interface SongLookup {
    suspend fun songWithId(id: Long): Song?
}

/**
 * Room-backed [SetlistRepository].
 *
 * @param catalogChanges a flow that emits whenever the catalog's Songs change (the highest Song id
 *   does, on any insert or delete). Entries are re-resolved on each emission, so a refresh that drops
 *   or restores a Song turns its entries Unknown or known without reopening the Setlist.
 */
class RealSetlistRepository(
    private val setlistDataSource: SetlistDataSource,
    private val songLookup: SongLookup,
    private val timeProvider: TimeProvider,
    private val catalogChanges: Flow<Long>,
) : SetlistRepository {
    private val creating = Mutex()

    override fun getAll(): Flow<List<Setlist>> = setlistDataSource.getAll()

    override fun getSetlist(id: Long): Flow<Setlist?> = setlistDataSource.getSetlist(id)

    override fun getEntries(setlistId: Long): Flow<List<SetlistEntry>> = combine(
        setlistDataSource.getEntries(setlistId),
        catalogChanges,
    ) { entries, _ -> entries }
        .map { entries ->
            entries.map { entry -> entry.copy(song = songLookup.songWithId(entry.songId)) }
        }
        .distinctUntilChanged()

    override suspend fun createSetlist(defaultName: (Int) -> String): Long = creating.withLock {
        insertSetlist(defaultName, firstSongId = null).id
    }

    override suspend fun createSetlistWithSong(
        songId: Long,
        defaultName: (Int) -> String,
    ): Setlist = creating.withLock {
        insertSetlist(defaultName, firstSongId = songId)
    }

    override suspend fun addEntry(setlistId: Long, songId: Long) {
        setlistDataSource.addEntry(setlistId, songId, now())
    }

    override suspend fun rename(id: Long, name: String) {
        setlistDataSource.renameSetlist(id, name, now())
    }

    override suspend fun reorderEntries(setlistId: Long, entryIdsInOrder: List<Long>) {
        setlistDataSource.reorderEntries(setlistId, entryIdsInOrder, now())
    }

    override suspend fun removeEntry(setlistId: Long, entryId: Long) {
        setlistDataSource.removeEntry(setlistId, entryId, now())
    }

    override suspend fun delete(id: Long) {
        setlistDataSource.deleteSetlist(id)
    }

    private fun now() = timeProvider.now().toEpochMilliseconds()

    private suspend fun insertSetlist(
        defaultName: (Int) -> String,
        firstSongId: Long?,
    ): Setlist {
        val name = uniqueDefaultName(setlistDataSource.getAllNames().toSet(), defaultName)
        val now = timeProvider.now().toEpochMilliseconds()
        val id = setlistDataSource.addSetlist(name, now)
        firstSongId?.let { setlistDataSource.addEntry(id, it, now) }
        return Setlist(id = id, name = name, createdAt = now, updatedAt = now)
    }
}

/** [defaultName] for the smallest positive number whose name is not in [existingNames]. */
fun uniqueDefaultName(existingNames: Set<String>, defaultName: (Int) -> String): String =
    generateSequence(1) { it + 1 }
        .map(defaultName)
        .first { it !in existingNames }

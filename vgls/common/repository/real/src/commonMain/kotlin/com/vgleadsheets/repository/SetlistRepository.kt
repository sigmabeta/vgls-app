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
 * @param catalogChanges a flow that emits whenever the catalog's Songs change (the highest Song id
 *   does, on any insert or delete). Entries are re-resolved on each emission, so a refresh that drops
 *   or restores a Song turns its entries Unknown or known without reopening the Setlist.
 * @param releaseSheets forgets the retained Sheets of Songs nobody keeps now, after a [delete].
 */
class SetlistRepository(
    private val setlistDataSource: SetlistDataSource,
    private val songLookup: SongLookup,
    private val timeProvider: TimeProvider,
    private val catalogChanges: Flow<Long>,
    private val releaseSheets: suspend () -> Unit = {},
) {
    private val creating = Mutex()

    /** Every Setlist, most recently updated first. */
    fun getAll() = setlistDataSource.getAll()

    /** The Setlist with [id], or null once there is none. */
    fun getSetlist(id: Long) = setlistDataSource.getSetlist(id)

    /**
     * The entries of the Setlist with [setlistId], in running order, with each Song resolved. They are
     * resolved again whenever either the entry rows or the catalog change.
     */
    fun getEntries(setlistId: Long): Flow<List<SetlistEntry>> = combine(
        setlistDataSource.getEntries(setlistId),
        catalogChanges,
    ) { entries, _ -> entries }
        .map { entries ->
            entries.map { entry -> entry.copy(song = songLookup.songWithId(entry.songId)) }
        }
        .distinctUntilChanged()

    /**
     * Saves a new, empty Setlist named by [defaultName] with the smallest positive number no
     * existing Setlist's name already uses, and returns its id.
     */
    suspend fun createSetlist(defaultName: (Int) -> String): Long = creating.withLock {
        insertSetlist(defaultName, firstSongId = null).id
    }

    /**
     * Saves a new Setlist named as [createSetlist] names it, with [songId] as its only entry, and
     * returns it. Used when a musician adds a Song to a Setlist that does not exist yet.
     */
    suspend fun createSetlistWithSong(
        songId: Long,
        defaultName: (Int) -> String,
    ): Setlist = creating.withLock {
        insertSetlist(defaultName, firstSongId = songId)
    }

    /** Appends [songId] to the end of the Setlist's running order and marks it updated. */
    suspend fun addEntry(setlistId: Long, songId: Long) {
        setlistDataSource.addEntry(setlistId, songId, now())
    }

    /** Renames the Setlist with [id] to [name] and marks it updated. */
    suspend fun rename(id: Long, name: String) {
        setlistDataSource.renameSetlist(id, name, now())
    }

    /** Rewrites the running order of the Setlist with [setlistId] to [entryIdsInOrder]. */
    suspend fun reorderEntries(setlistId: Long, entryIdsInOrder: List<Long>) {
        setlistDataSource.reorderEntries(setlistId, entryIdsInOrder, now())
    }

    /** Removes the single entry [entryId] from the Setlist with [setlistId] and marks it updated. */
    suspend fun removeEntry(setlistId: Long, entryId: Long) {
        setlistDataSource.removeEntry(setlistId, entryId, now())
    }

    /**
     * Deletes the Setlist with [id], entries, offline request and all, then [releaseSheets]. No file
     * is deleted.
     */
    suspend fun delete(id: Long) {
        setlistDataSource.deleteSetlist(id)
        releaseSheets()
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

package com.vgleadsheets.repository

import com.vgleadsheets.database.source.RetainedSheetDataSource
import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.SheetFileResult
import com.vgleadsheets.downloader.SheetFileStore
import com.vgleadsheets.downloader.SheetSourceType
import com.vgleadsheets.downloader.offlineSheetFiles
import com.vgleadsheets.model.RetainedSheet
import com.vgleadsheets.model.Song
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import net.sigmabeta.sage.time.TimeProvider

/** The Songs whose Sheets are kept offline, by an ordinary Offline mark or a kept Setlist. */
fun interface ProtectedSongs {
    suspend fun songIds(): Set<Long>
}

/** Where a kept Sheet's readable copy is, as [SheetRetention.copyOf] finds it. */
enum class SheetCopy {
    /** The catalog's current version is in the store and readable. */
    CURRENT,

    /** Only an older version is readable: kept until its replacement has downloaded. */
    RETAINED,

    /** No readable copy at all. */
    MISSING,
}

/**
 * Keeps the last readable copy of every kept Song's Sheets until a verified replacement is ready
 * (ADR 0004). A Song is kept while [protectedSongs] names it. For each kept Sheet that downloads
 * whole, [records] notes the file it went to, so the copy can still be found after a catalog refresh
 * renames the Song's Sheets or changes their Pages:
 *
 * - [readableCopy] serves the current file if it is readable, else the recorded copy if that is.
 * - [download] and [keepCurrent] fetch through the store, which replaces a file only once the new one
 *   is whole; then they record it and delete the copy it superseded under another name.
 * - [catalogChanged] keeps a kept Song's Sheets through a refresh, marking them outdated, and deletes
 *   the changed Sheets of Songs nobody keeps, as refreshes always did.
 *
 * Releasing a Song ([forgetUnkept]) forgets its records but never deletes its files. Readability is
 * the store's [SheetFileStore.isReadable], blocking file IO, so call from a disk dispatcher.
 */
class SheetRetention(
    private val store: SheetFileStore,
    private val records: RetainedSheetDataSource,
    private val protectedSongs: ProtectedSongs,
    private val timeProvider: TimeProvider,
) {
    /** Every record, re-emitted as Sheets are downloaded, outdated or forgotten. */
    val retained: Flow<List<RetainedSheet>> get() = records.getAll()

    /** The copy of [songId]'s [file] to read: the current one if readable, else the retained one if readable. */
    suspend fun readableCopy(songId: Long, file: SheetFile): SheetFile? {
        if (store.isReadable(file)) return file
        return recordOf(songId, file)?.let(::fileOf)?.takeIf(store::isReadable)
    }

    /**
     * The Sheet the viewer and the Setlist reader open for [songId]'s [file]: its [readableCopy] if
     * there is one, else a fresh [download] once [beforeDownload] (which throws when downloading is
     * not possible, such as with no network) allows it. A retained copy may have other Pages than
     * the catalog says, so the reader takes its Pages from the opened document.
     */
    suspend fun open(songId: Long, file: SheetFile, beforeDownload: () -> Unit = {}): SheetFileResult {
        readableCopy(songId, file)?.let { return SheetFileResult(store.pathOf(it), SheetSourceType.DISK) }
        beforeDownload()
        download(songId, file)
        return SheetFileResult(store.pathOf(file), SheetSourceType.NETWORK)
    }

    /** How the store holds [file], given its Song's [record] (null when it has none). */
    fun copyOf(file: SheetFile, record: RetainedSheet?): SheetCopy = when {
        store.isReadable(file) && !(record != null && record.outdated && record.fileName == file.fileName) ->
            SheetCopy.CURRENT

        record != null && store.isReadable(fileOf(record)) -> SheetCopy.RETAINED

        else -> SheetCopy.MISSING
    }

    /**
     * Downloads [songId]'s [file] even when the store has it. Throws, leaving every copy as it was,
     * when the download fails; otherwise records it for a kept Song.
     */
    suspend fun download(songId: Long, file: SheetFile) {
        val before = recordOf(songId, file)
        store.download(file)
        verified(songId, file, before)
    }

    /**
     * Makes sure the store has the current version of [songId]'s [file], downloading it when it is
     * missing or outdated; returns true when it downloaded. A current copy downloaded before it was
     * recorded is recorded now. Throws, keeping the old copy, when the download fails.
     */
    suspend fun keepCurrent(songId: Long, file: SheetFile): Boolean {
        val before = recordOf(songId, file)
        val outdated = before != null && before.outdated && before.fileName == file.fileName
        val downloaded = if (outdated) {
            store.download(file)
            true
        } else {
            store.ensure(file)
        }
        if (downloaded || before?.fileName != file.fileName) verified(songId, file, before)
        return downloaded
    }

    /**
     * A refresh changed these Songs ([SongChange.before] as they were, [SongChange.after] as they
     * are). A kept Song's Sheets stay where they are, recorded as outdated (adopting any readable one
     * not yet recorded); a Song nobody keeps loses its Sheets under both names, unless a kept Song's
     * record still names the file.
     */
    suspend fun catalogChanged(changes: List<SongChange>) {
        if (changes.isEmpty()) return
        val kept = protectedSongs.songIds()
        val all = records.getAll().first()
        val (keptChanges, unkeptChanges) = changes.partition { it.after.id in kept }

        keptChanges.forEach { change -> adoptUnrecorded(change.before, all) }
        records.markOutdated(keptChanges.map { it.after.id })

        val unkeptIds = unkeptChanges.mapTo(HashSet()) { it.after.id }
        records.remove(unkeptIds)
        val stillNamed = all.filterNot { it.songId in unkeptIds }.mapTo(HashSet()) { it.fileName }
        unkeptChanges
            .flatMapTo(LinkedHashSet()) { listOf(it.before.filename, it.after.filename) }
            .minus(stillNamed)
            .forEach(store::deleteAll)
    }

    /** Forgets the records of Songs no longer kept; their files stay for existing cleanup. */
    suspend fun forgetUnkept() {
        val kept = protectedSongs.songIds()
        val unkept = records.getAll().first().map { it.songId }.filterNot { it in kept }.toSet()
        if (unkept.isNotEmpty()) records.remove(unkept)
    }

    private suspend fun adoptUnrecorded(song: Song, all: List<RetainedSheet>) {
        song.offlineSheetFiles()
            .filter { file -> all.none { it.songId == song.id && it.sameSheetAs(file) } }
            .filter(store::isReadable)
            .forEach { file -> records.record(file.recordFor(song.id, outdated = true)) }
    }

    private suspend fun verified(songId: Long, file: SheetFile, before: RetainedSheet?) {
        if (songId !in protectedSongs.songIds()) return
        records.record(file.recordFor(songId, outdated = false))
        val superseded = before?.takeIf { it.fileName != file.fileName }?.let(::fileOf) ?: return
        val stillNamed = records.getAll().first().any { fileOf(it) == superseded }
        if (!stillNamed) store.delete(superseded)
    }

    private suspend fun recordOf(songId: Long, file: SheetFile): RetainedSheet? =
        records.getAll().first().firstOrNull { it.songId == songId && it.sameSheetAs(file) }

    private fun SheetFile.recordFor(songId: Long, outdated: Boolean) = RetainedSheet(
        songId = songId,
        partApiId = partApiId,
        isAlternate = isAlternate,
        fileName = fileName,
        verifiedAt = timeProvider.now().toEpochMilliseconds(),
        outdated = outdated,
    )

    companion object {
        /** The file a record names. */
        fun fileOf(record: RetainedSheet) = SheetFile(record.fileName, record.partApiId, record.isAlternate)

        /** Whether [record] is for the same part and alternate as [file]. */
        fun RetainedSheet.sameSheetAs(file: SheetFile) =
            partApiId == file.partApiId && isAlternate == file.isAlternate
    }
}

/** A Song a catalog refresh changed: as it was [before] and as it is [after]. */
data class SongChange(val before: Song, val after: Song)

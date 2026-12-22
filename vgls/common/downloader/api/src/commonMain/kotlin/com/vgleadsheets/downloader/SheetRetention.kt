package com.vgleadsheets.downloader

import com.vgleadsheets.model.RetainedSheet
import kotlinx.coroutines.flow.Flow
import okio.Path

/** The Songs whose Sheets are kept offline, by an ordinary Offline mark or a kept Setlist. */
fun interface ProtectedSongs {
    /** The Songs kept now: a mark or a kept Setlist added or removed before the call counts. */
    suspend fun songIds(): Set<Long>

    /**
     * Runs [block], a catalog refresh writing the catalog, which may change the Songs an Offline Game
     * or Composer keeps: what [songIds] remembers of the catalog doesn't count meanwhile or after.
     */
    suspend fun <T> catalogChanging(block: suspend () -> T): T = block()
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
 * A Song a catalog refresh changed, as far as Sheet retention needs it: its id, when the refresh
 * committed, and the Sheets (file name, part and alternate) it had before the refresh and has after
 * it.
 */
data class SongChange(
    val songId: Long,
    val changedAt: Long,
    val beforeFileName: String,
    val beforeHasVocals: Boolean,
    val beforeAltPageCount: Int,
    val afterFileName: String,
    val afterHasVocals: Boolean,
    val afterAltPageCount: Int,
) {
    val beforeFiles: List<SheetFile>
        get() = offlineSheetFiles(beforeFileName, beforeHasVocals, beforeAltPageCount)

    val afterFiles: List<SheetFile>
        get() = offlineSheetFiles(afterFileName, afterHasVocals, afterAltPageCount)
}

/**
 * Keeps the last readable copy of every kept Song's Sheets until a verified replacement is ready
 * (ADR 0004). A Song is kept while its [ProtectedSongs] name it. For each kept Sheet that downloads
 * whole, a [RetainedSheet] record notes the file it went to, so the copy can still be found after a
 * catalog refresh renames the Song's Sheets or changes their Pages.
 *
 * Releasing a Song deletes nothing and keeps its records, which count again once it is kept again:
 * a record counts (is served, or keeps its file from the sweep) only while its Song is kept. Each
 * completed catalog refresh forgets the records of the Songs nobody keeps then, so a Song released
 * past a refresh has none left; its file stays until the sweep takes it. Readability is
 * the store's [SheetFileStore.isReadable], blocking file IO, so call from a disk dispatcher.
 */
interface SheetRetention {
    /** Every record, re-emitted as Sheets are downloaded, outdated or forgotten. */
    val retained: Flow<List<RetainedSheet>>

    /**
     * The id of a kept Song each time one of its Sheets' updates lands: a verified download replaced
     * the outdated copy, or the copy under an older name, that [open] served until then. A collector
     * sees only what lands while it collects.
     */
    val updatesLanded: Flow<Long>

    /** The copy of [songId]'s [file] to read: the current one if readable, else the retained one if readable. */
    suspend fun readableCopy(songId: Long, file: SheetFile): SheetFile?

    /**
     * The Sheet the viewer and the Setlist reader open for [songId]'s [file], never waiting on the
     * network while a readable copy is on disk: the current file if it is readable and not outdated;
     * for a kept Song, else its readable retained copy, while its update downloads in the background
     * once [beforeDownload] allows it; else a fresh [download] once [beforeDownload] (which throws
     * when downloading is not possible, such as with no network) allows it. A retained copy may have
     * other Pages than the catalog says, so the reader takes its Pages from the opened document.
     * [beforeDownload] is asked when the download is about to start, which for a background update can
     * be after this returns; it must not block, since other updates' bookkeeping waits for it.
     */
    suspend fun open(songId: Long, file: SheetFile, beforeDownload: () -> Unit = {}): SheetFileResult

    /** How the store holds [file], given its Song's [record] (null when it has none). */
    fun copyOf(file: SheetFile, record: RetainedSheet?): SheetCopy

    /**
     * The Songs kept now. A caller that downloads or keeps many Sheets reads it once per pass and
     * hands it to [download] and [keepCurrent], which otherwise read it for each Sheet.
     */
    suspend fun keptSongIds(): Set<Long>

    /**
     * Downloads [songId]'s [file] even when the store has it. Throws, leaving every copy as it was,
     * when the download fails; otherwise records it for a kept Song ([kept], or [keptSongIds] when
     * null, says which are).
     */
    suspend fun download(songId: Long, file: SheetFile, kept: Set<Long>? = null)

    /**
     * Makes sure the store has the current version of [songId]'s [file], downloading it when it is
     * missing or outdated; returns true when it downloaded. A current copy downloaded before it was
     * recorded is recorded now, for a kept Song ([kept], or [keptSongIds] when null, says which are).
     * Throws, keeping the old copy, when the download fails.
     */
    suspend fun keepCurrent(songId: Long, file: SheetFile, kept: Set<Long>? = null): Boolean

    /**
     * A refresh that committed at each Song's [SongChange.changedAt] changed these Songs. A kept
     * Song's Sheets stay where they are, recorded as outdated unless verified after the change; a
     * Song nobody keeps loses its Sheets under both names, unless a kept Song's record still names
     * the file.
     */
    suspend fun catalogChanged(changes: List<SongChange>)

    /**
     * Runs [block], a catalog refresh from before it writes the catalog until [catalogChanged]
     * returns, while no [sweepOrphans] judges a file orphaned: between the two, the catalog no
     * longer names a kept Song's old file and its record may not be written yet. A sweep waits for
     * the refreshes under way and looks again at what one made it skip.
     *
     * Before running [block], applies any catalog changes an earlier refresh recorded but did not
     * finish handing to [catalogChanged], unless another refresh or a sweep is applying them. The
     * changes [block] commits are applied in [applyingPendingChanges], so a refresh may wait there
     * for another refresh or a sweep to finish applying recorded changes: short local work on the
     * records and the store's files, never the network. A refresh never waits for a sweep's look at
     * the files or for a download. Once [block] returns, the refresh has completed: the records of
     * the Songs nobody keeps then are forgotten (no file is deleted). When [block] throws, nothing is.
     */
    suspend fun <T> catalogChanging(block: suspend () -> T): T

    /**
     * Runs [block], which hands recorded catalog changes to [catalogChanged] and clears them, while
     * no other refresh or [sweepOrphans] applies recorded changes, so none is applied twice or out
     * of order. It waits only for that bookkeeping (local work, never the network); a sweep that
     * finds the changes being applied skips its pass. With no record of changes to guard, it just
     * runs [block].
     */
    suspend fun <T> applyingPendingChanges(block: suspend () -> T): T = block()

    /**
     * The store's file at [path] failed to render (with [cause]). Deletes it, so the next request
     * downloads it again, unless it is a kept Song's current Sheet or a kept Song's record names it,
     * or [cause] is a Page past the document's end; returns true when it did.
     */
    suspend fun discardUnrenderable(path: Path, cause: Throwable): Boolean

    /**
     * Applies any catalog changes an earlier refresh recorded but did not finish handing to
     * [catalogChanged] (for example after the process stopped), then deletes the Sheets in the
     * store that no kept Song's record and no Song in the catalog names any more, left by a delete
     * that failed, a released Song or a process that stopped half-way. Leaves downloads in flight
     * alone, and does nothing until the catalog has Songs. A file it cannot delete is logged and
     * left.
     */
    suspend fun sweepOrphans()
}

/** The file a record names. */
fun RetainedSheet.file() = SheetFile(fileName, partApiId, isAlternate)

/** Whether this record is for the same part and alternate as [file]. */
fun RetainedSheet.sameSheetAs(file: SheetFile) = partApiId == file.partApiId && isAlternate == file.isAlternate

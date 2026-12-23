package com.vgleadsheets.repository

import com.vgleadsheets.database.source.PendingSheetChangeDataSource
import com.vgleadsheets.database.source.RetainedSheetDataSource
import com.vgleadsheets.downloader.ProtectedSongs
import com.vgleadsheets.downloader.SheetCopy
import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.SheetFileResult
import com.vgleadsheets.downloader.SheetFileStore
import com.vgleadsheets.downloader.SheetRetention
import com.vgleadsheets.downloader.SheetSourceType
import com.vgleadsheets.downloader.SongChange
import com.vgleadsheets.downloader.file
import com.vgleadsheets.downloader.sameSheetAs
import com.vgleadsheets.model.RetainedSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.time.TimeProvider
import okio.Path

/**
 * The [SheetRetention] over the store and the records: keeps the last readable copy of every kept
 * Song's Sheets until a verified replacement is ready (ADR 0004). A Song is kept while
 * [protectedSongs] names it. For each kept Sheet that downloads whole, [records] notes the file it
 * went to, so the copy can still be found after a catalog refresh renames the Song's Sheets or
 * changes their Pages:
 *
 * - [open] serves the current file if it is readable and not outdated; for a kept Song it otherwise
 *   serves the recorded copy at once and fetches the update on [updates] while the app is in the
 *   [foreground], cutting a background update off when the app leaves and trying again when it
 *   returns. A record counts only while its Song is kept.
 * - [download] and [keepCurrent] fetch through the store, which replaces a file only once the new one
 *   is whole; then they record it and delete the copy it superseded under another name, logging a
 *   delete that fails. When that replaces the copy [open] served, [updatesLanded] says so. A copy a
 *   reader has open (on Windows) is not replaced: the store lands the update beside it as a newer
 *   version, which its [SheetFileStore.pathOf] then names, and deletes the open copy once released.
 * - [catalogChanged] keeps a kept Song's Sheets through a refresh, marking them outdated, and deletes
 *   the changed Sheets of Songs nobody keeps, as refreshes always did.
 * - [discardUnrenderable] and [sweepOrphans] delete only files no record and no kept or current Song
 *   needs.
 *
 * Releasing a Song deletes nothing and keeps its records, which count only while it is kept, so
 * they serve and protect its copies again if it is kept again before the next catalog refresh
 * completes; that one forgets them ([catalogChanging]). Readability is
 * the store's [SheetFileStore.isReadable], blocking file IO, so call from a disk dispatcher.
 *
 * Nothing here takes a lock. Its bookkeeping (the Sheets being downloaded or kept, the background
 * updates and their backoff, the refreshes under way) is touched only on [confined]. It holds the
 * work under way and the failed updates of the last backoff period, which it forgets as later
 * updates are claimed or fail.
 *
 * @param updates runs the updates [open] starts in the background; it must outlive the screens that
 *   open Sheets and run on a disk dispatcher.
 * @param confined runs the bookkeeping, one coroutine at a time (`limitedParallelism(1)`).
 * @param foreground whether the app's UI is in the foreground; background updates only run while it
 *   is, and leaving the foreground cuts one in flight off. A cut-off is no failure and does not back
 *   off: the update keeps its claim and runs again when the app returns, unless it had already been
 *   refused (no network), which ends it.
 */
class RetainingSheetRetention(
    private val store: SheetFileStore,
    private val records: RetainedSheetDataSource,
    private val pendingChanges: PendingSheetChangeDataSource,
    private val protectedSongs: ProtectedSongs,
    private val fileNames: CatalogFileNames,
    private val timeProvider: TimeProvider,
    private val hatchet: Hatchet,
    private val updates: CoroutineScope,
    private val confined: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1),
    private val foreground: Flow<Boolean> = flowOf(true),
) : SheetRetention {
    /** Each Sheet's downloads and keeps, one at a time, whatever its file name. */
    private val sheetTurns = Turns<RetainedSheet>(confined)

    /** The Sheets [open] is updating in the background, and those whose update failed lately. */
    private val claims = UpdateClaims<RetainedSheet>(UPDATE_BACKOFF_MS)

    /** The refreshes between their commit and [catalogChanged] returning. */
    private val refreshes = CatalogRefreshes()

    /** Applying [pendingChanges], one refresh or sweep at a time, so none applies a change twice. */
    private val pendingTurn = Turns<Unit>(confined)

    private val landed = MutableSharedFlow<Long>(
        extraBufferCapacity = LANDED_BUFFER,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )

    /** Every record, re-emitted as Sheets are downloaded, outdated or forgotten. */
    override val retained: Flow<List<RetainedSheet>> get() = records.getAll()

    /** A kept Song's id each time [verified] replaces the outdated or older-named copy [open] served. */
    override val updatesLanded: Flow<Long> get() = landed

    /** The copy of [songId]'s [file] to read: the current one if readable, else the retained one if readable. */
    override suspend fun readableCopy(songId: Long, file: SheetFile): SheetFile? {
        if (store.isReadable(file)) return file
        return keptRecordOf(songId, file)?.file()?.takeIf(store::isReadable)
    }

    /**
     * The Sheet the viewer and the Setlist reader open for [songId]'s [file]:
     *
     * - the current file when it is readable and not outdated;
     * - for a kept Song with only an older readable copy (outdated, or under its old name), that copy
     *   at once, while [updates] fetches the update with [keepCurrent] once [beforeDownload] allows
     *   it, so a slow connection never holds the reader up; a later open serves the update;
     * - otherwise a fresh [download], once [beforeDownload] (which throws when downloading is not
     *   possible, such as with no network) allows it.
     *
     * Only a Song kept now falls back to its record: a record a release left behind is never served.
     * A retained copy may have other Pages than the catalog says, so the reader takes its Pages from
     * the opened document.
     */
    override suspend fun open(songId: Long, file: SheetFile, beforeDownload: () -> Unit): SheetFileResult {
        val record = keptRecordOf(songId, file)
        val outdated = record != null && record.outdated && record.fileName == file.fileName
        val older = record?.file()?.takeIf(store::isReadable)
        return when {
            !outdated && store.isReadable(file) -> SheetFileResult(store.pathOf(file), SheetSourceType.DISK)

            older == null -> {
                beforeDownload()
                download(songId, file)
                SheetFileResult(store.pathOf(file), SheetSourceType.NETWORK)
            }

            else -> {
                // Name the copy before the update can land and supersede it.
                val olderPath = store.pathOf(older)
                updateInBackground(songId, file, beforeDownload)
                SheetFileResult(olderPath, SheetSourceType.DISK)
            }
        }
    }

    /**
     * Fetches [songId]'s [file] on [updates], unless that is already under way or its last download
     * failed less than [UPDATE_BACKOFF_MS] ago, so opening it again doesn't fetch a bad file each time.
     * It waits for the app to be in the [foreground] before starting, is cut off when the app leaves,
     * and tries again when it returns; that cut-off is not a failure and does not back off.
     */
    private fun updateInBackground(songId: Long, file: SheetFile, beforeDownload: () -> Unit) {
        val key = sheetKey(songId, file)
        updates.launch {
            val owner = Any()
            try {
                val now = now()
                if (bookkeeping { claims.claim(key, owner, now) }) {
                    updateWhileForeground(songId, file, key, owner, beforeDownload)
                }
            } finally {
                bookkeeping { claims.finish(key, owner) }
            }
        }
    }

    /**
     * Runs [update] while the [foreground] signal allows it, retrying after a cut-off on return. An
     * update refused before the cut-off is over: it has given its claim up, so a retry could run
     * beside the update of an open that claimed the Sheet since.
     */
    private suspend fun updateWhileForeground(
        songId: Long,
        file: SheetFile,
        key: RetainedSheet,
        owner: Any,
        beforeDownload: () -> Unit,
    ) {
        while (true) {
            foreground.first { it }
            val backgrounded = MutableStateFlow(false)
            try {
                coroutineScope {
                    val watching = launch {
                        foreground.collect { shown ->
                            if (!shown) {
                                backgrounded.value = true
                                this@coroutineScope.cancel()
                            }
                        }
                    }
                    update(songId, file, key, owner, beforeDownload)
                    watching.cancel()
                }
                return
            } catch (e: CancellationException) {
                currentCoroutineContext().ensureActive()
                if (!backgrounded.value) throw e
                if (!bookkeeping { claims.holds(key, owner) }) return
            }
        }
    }

    /**
     * Downloads the update once [beforeDownload] allows it. Not being able to download (no network)
     * is no failure: the next open tries again. So [owner] gives its claim up in the same step that
     * refuses it; between the two, an open whose download is allowed by then would find the Sheet
     * still claimed and its update would never run. A failed download is logged, gives up its claim
     * and backs off for [UPDATE_BACKOFF_MS]; giving it up with the failure recorded keeps a cut-off
     * that lands meanwhile from retrying it on return, past that backoff.
     */
    @Suppress("TooGenericExceptionCaught") // a failed update leaves the older copy, read meanwhile
    private suspend fun update(
        songId: Long,
        file: SheetFile,
        key: RetainedSheet,
        owner: Any,
        beforeDownload: () -> Unit,
    ) {
        val allowed = bookkeeping {
            runCatching(beforeDownload).onFailure {
                claims.finish(key, owner)
                if (it is CancellationException) throw it
            }.isSuccess
        }
        if (!allowed) return
        try {
            keepCurrent(songId, file)
            bookkeeping { claims.succeeded(key) }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val now = now()
            bookkeeping {
                claims.failed(key, now)
                claims.finish(key, owner)
            }
            hatchet.w("Couldn't update $file, so its older copy stays: ${e.message}")
        }
    }

    private fun now() = timeProvider.now().toEpochMilliseconds()

    /** How the store holds [file], given its Song's [record] (null when it has none). */
    override fun copyOf(file: SheetFile, record: RetainedSheet?): SheetCopy = when {
        store.isReadable(file) && !(record != null && record.outdated && record.fileName == file.fileName) ->
            SheetCopy.CURRENT

        record != null && store.isReadable(record.file()) -> SheetCopy.RETAINED

        else -> SheetCopy.MISSING
    }

    /**
     * Downloads [songId]'s [file] even when the store has it. Throws, leaving every copy as it was,
     * when the download fails; otherwise records it for a kept Song.
     */
    override suspend fun keptSongIds(): Set<Long> = protectedSongs.songIds()

    override suspend fun download(songId: Long, file: SheetFile, kept: Set<Long>?) = inTurn(songId, file) {
        val before = recordOf(songId, file)
        store.download(file)
        verified(songId, file, before, kept)
    }

    /**
     * Makes sure the store has the current version of [songId]'s [file], downloading it when it is
     * missing or outdated; returns true when it downloaded. A current copy downloaded before it was
     * recorded is recorded now. Throws, keeping the old copy, when the download fails.
     */
    override suspend fun keepCurrent(songId: Long, file: SheetFile, kept: Set<Long>?): Boolean = inTurn(
        songId,
        file,
    ) {
        val before = recordOf(songId, file)
        val outdated = before != null && before.outdated && before.fileName == file.fileName
        val downloaded = if (outdated) {
            store.download(file)
            true
        } else {
            store.ensure(file)
        }
        if (downloaded || before?.fileName != file.fileName) verified(songId, file, before, kept)
        downloaded
    }

    /**
     * A refresh changed these Songs ([SongChange.beforeFileName] and its variants as they were,
     * [SongChange.afterFileName] and its variants as they are). A kept Song's Sheets stay where they
     * are, recorded as outdated unless verified since [SongChange.changedAt] (adopting any readable
     * one not yet recorded), and the records of parts or alternates it no longer has are forgotten;
     * a Song nobody keeps loses its Sheets under both names, unless a kept Song's record still names
     * the file. A delete that fails is logged; the sweep takes the file later.
     */
    override suspend fun catalogChanged(changes: List<SongChange>) {
        if (changes.isEmpty()) return
        val kept = protectedSongs.songIds()
        val all = records.getAll().first()
        val (keptChanges, unkeptChanges) = changes.partition { it.songId in kept }

        keptChanges.forEach { change -> adoptUnrecorded(change.songId, change.beforeFiles, all) }
        keptChanges.groupBy { it.changedAt }.forEach { (changedAt, songs) ->
            records.markOutdated(songs.map { it.songId }, verifiedBefore = changedAt)
        }
        keptChanges.forEach { change -> forgetDroppedVariants(change, all) }

        val unkeptIds = unkeptChanges.mapTo(HashSet()) { it.songId }
        records.remove(unkeptIds)
        val stillNamed = all.filter { it.songId in kept }.mapTo(HashSet()) { it.fileName }
        unkeptChanges
            .flatMapTo(LinkedHashSet()) { listOf(it.beforeFileName, it.afterFileName) }
            .minus(stillNamed)
            .forEach { fileName -> deleteAllOrLog(fileName) }
    }

    @Suppress("TooGenericExceptionCaught") // a file that stays is the sweep's, not the refresh's failure
    private fun deleteAllOrLog(fileName: String) {
        try {
            store.deleteAll(fileName)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            hatchet.w("Couldn't delete $fileName, so a later sweep will: ${e.message}")
        }
    }

    /**
     * Deletes the file nobody keeps, readable or not, so it downloads again. A Page asked for past the
     * document's end (the renderer's [IllegalArgumentException]) says nothing about the file: a
     * retained copy can have fewer Pages than the catalog. A kept Song's current Sheet, or a file a
     * kept Song's record names, stays: the store replaces an unreadable one when it next downloads
     * it, and deleting it could lose the only copy. That is decided in the file's turn in the
     * store; while a download of it is under way, nothing is deleted and the next failure decides.
     */
    override suspend fun discardUnrenderable(path: Path, cause: Throwable): Boolean {
        val file = store.fileAt(path)?.takeUnless { cause is IllegalArgumentException } ?: return false
        return store.deleteIfIdle(file) {
            val kept = protectedSongs.songIds()
            file.songsNaming().none { it in kept } && !file.isCurrentFor(kept)
        }
    }

    private suspend fun SheetFile.isCurrentFor(kept: Set<Long>) = fileNames.songsUsing(fileName).any { it in kept }

    /**
     * Notes the refresh as under way while [block] runs, so [sweepOrphans] deletes nothing meanwhile,
     * and tells [protectedSongs] the catalog is changing. First it applies the changes earlier
     * refreshes committed but did not finish, unless another refresh or a sweep is applying them
     * (the changes [block] commits are applied in [applyingPendingChanges] then, after those). Once
     * [block] returns, the refresh has completed: [forgetReleased] forgets the records of the Songs
     * nobody keeps then. A refresh waits for another refresh or a sweep only in
     * [applyingPendingChanges], while that one applies recorded changes (local records and file
     * deletes, never the network); never for a sweep's look at the files or for a download, whose
     * Sheets [forgetReleased] skips.
     */
    override suspend fun <T> catalogChanging(block: suspend () -> T): T {
        try {
            bookkeeping { refreshes.begin() }
            pendingTurn.takeIfFree(Unit) { applyPendingChanges() }
            val result = protectedSongs.catalogChanging(block)
            forgetReleased()
            return result
        } finally {
            bookkeeping { refreshes.end() }
        }
    }

    /**
     * Runs [block] in the pending changes' turn, after any refresh or sweep applying them, so each
     * pending change is applied once and in the order it was committed. The turn guards only that
     * bookkeeping: no catalog write or network call runs in it.
     */
    override suspend fun <T> applyingPendingChanges(block: suspend () -> T): T = pendingTurn.take(Unit, block)

    /**
     * Forgets the records of the Songs nobody keeps now. It holds the turns of a batch of their
     * Sheets, asks again which Songs are kept and forgets the records of those still not kept, so a
     * download that recorded a Song kept meanwhile keeps its record. A Sheet whose turn a download or
     * keep holds is skipped rather than waited for, so a refresh never waits on the network; a later
     * refresh forgets its record. Deletes no file: a released Song's records protect none from
     * [sweepOrphans] anyway, which takes those the catalog doesn't name. A failure is logged and
     * leaves the rest for the next refresh.
     */
    @Suppress("TooGenericExceptionCaught") // a record left behind is the next refresh's, not this one's failure
    private suspend fun forgetReleased() {
        try {
            val kept = protectedSongs.songIds()
            records.getAll().first().filter { it.songId !in kept }.chunked(FORGET_BATCH).forEach { batch ->
                holdingFreeTurns(batch) { held ->
                    val keptNow = protectedSongs.songIds()
                    held.filter { it.songId !in keptNow }
                        .forEach { records.removeOne(it.songId, it.partApiId, it.isAlternate) }
                }
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            hatchet.w("Couldn't forget the records of Songs nobody keeps, so a later refresh will: ${e.message}")
        }
    }

    /**
     * Runs [block] with the records of [batch], from [from] on, whose Sheets' turns were free, while
     * holding those turns; nesting is as deep as the batch, at most [FORGET_BATCH].
     */
    private suspend fun holdingFreeTurns(
        batch: List<RetainedSheet>,
        from: Int = 0,
        held: List<RetainedSheet> = emptyList(),
        block: suspend (List<RetainedSheet>) -> Unit,
    ) {
        if (from == batch.size) return block(held)
        val record = batch[from]
        sheetTurns.takeIfFree(record.sheetKey()) { holdingFreeTurns(batch, from + 1, held + record, block) }
            ?: holdingFreeTurns(batch, from + 1, held, block)
    }

    /**
     * Lists the store before reading the catalog and the records, so a file that lands meanwhile
     * under a name just added is either not listed or named by then; and checks each orphan again in
     * its turn in the store, so one that its Song, kept again meanwhile, names is not deleted. That
     * check deletes nothing while a refresh is between its commit and [catalogChanged], or when one
     * began during it, since the catalog may no longer name a file whose record is not written yet.
     *
     * So the sweep first waits for the refreshes under way to end, and once more for those that
     * made it skip a file, then sweeps again; a file skipped twice is left for the next sweep. An
     * orphan a download holds is left for the next sweep too, and no refresh waits for a sweep's
     * look at the files.
     *
     * Each pass first applies the pending changes an earlier refresh committed but did not finish,
     * in their turn ([applyingPendingChanges]); a refresh applying its own then waits for that
     * bookkeeping only. When a refresh or another sweep holds the turn, the pass counts as skipped.
     * The files a change that could not be applied names are left for a later sweep; when the
     * pending changes cannot be read at all, the sweep stops, deleting nothing.
     */
    override suspend fun sweepOrphans() {
        repeat(SWEEP_PASSES) {
            refreshes.underWay.first { it == 0 }
            val pending = pendingTurn.takeIfFree(Unit) { applyPendingChanges() }
            when {
                pending == null -> Unit
                pending.unread -> return
                !sweepOnce(waiting = pending.unappliedFileNames) -> return
            }
        }
    }

    /**
     * Sweeps the orphans once, leaving the files [waiting] names for changes still to apply; true
     * when a refresh made it skip one.
     */
    private suspend fun sweepOnce(waiting: Set<String>): Boolean {
        val stored = store.storedFiles()
        val current = fileNames.all()
        if (current.isEmpty()) return false
        // A released Song's records keep nothing: it may be kept again, but its copies may go.
        val kept = protectedSongs.songIds()
        val named = records.getAll().first().filter { it.songId in kept }.mapTo(HashSet()) { it.fileName }
        var skipped = false
        val unnamed = stored.filterNot { it.fileName in current || it.fileName in named || it.fileName in waiting }
        unnamed.forEach { orphan ->
            deleteOrLog(orphan, waiting = false) {
                when (orphan.orphanedWithNoRefresh()) {
                    Orphaned.YES -> true
                    Orphaned.NO -> false
                    Orphaned.UNKNOWN -> false.also { skipped = true }
                }
            }
        }
        return skipped
    }

    /**
     * [isOrphan], asked while no refresh is under way and with none beginning until it answers;
     * [Orphaned.UNKNOWN] when a refresh was under way or began meanwhile.
     */
    private suspend fun SheetFile.orphanedWithNoRefresh(): Orphaned {
        val before = bookkeeping { refreshes.quiet() } ?: return Orphaned.UNKNOWN
        val orphaned = isOrphan()
        return when {
            bookkeeping { refreshes.quiet() } != before -> Orphaned.UNKNOWN
            orphaned -> Orphaned.YES
            else -> Orphaned.NO
        }
    }

    private enum class Orphaned { YES, NO, UNKNOWN }

    /**
     * Applies pending catalog changes recorded with earlier catalog commits, oldest first, clearing
     * each batch once applied; call it holding [pendingTurn].
     */
    private suspend fun applyPendingChanges(): PendingApplyOutcome =
        pendingChanges.applyPending(hatchet) { changes -> catalogChanged(changes) }

    /** Forgets the records of the parts and alternates [change] took from its Song. */
    private suspend fun forgetDroppedVariants(change: SongChange, all: List<RetainedSheet>) {
        val songId = change.songId
        val wanted = change.afterFiles.mapTo(HashSet()) { it.partApiId to it.isAlternate }
        val had = change.beforeFiles.map { it.partApiId to it.isAlternate } +
            all.filter { it.songId == songId }.map { it.partApiId to it.isAlternate }
        had.toSet().minus(wanted).forEach { (part, isAlternate) -> records.removeOne(songId, part, isAlternate) }
    }

    private suspend fun adoptUnrecorded(songId: Long, files: List<SheetFile>, all: List<RetainedSheet>) {
        files
            .filter { file -> all.none { it.songId == songId && it.sameSheetAs(file) } }
            .filter(store::isReadable)
            .forEach { file -> records.record(file.recordFor(songId, outdated = true)) }
    }

    /**
     * Records [file] as [songId]'s verified copy if the Song is kept, and deletes the copy it
     * supersedes under another name unless a record still names it. A delete that fails (the file is
     * open, on Windows) is logged; the sweep takes the file later.
     */
    private suspend fun verified(songId: Long, file: SheetFile, before: RetainedSheet?, kept: Set<Long>?) {
        if (songId !in (kept ?: protectedSongs.songIds())) return
        records.record(file.recordFor(songId, outdated = false))
        if (before != null && (before.outdated || before.fileName != file.fileName)) landed.tryEmit(songId)
        val superseded = before?.takeIf { it.fileName != file.fileName }?.file() ?: return
        deleteOrLog(superseded, waiting = true) { superseded.songsNaming().isEmpty() }
    }

    /** True when neither the catalog nor a kept Song's record names this file. */
    private suspend fun SheetFile.isOrphan(): Boolean {
        val kept = protectedSongs.songIds()
        return songsNaming().none { it in kept } && fileNames.songsUsing(fileName).isEmpty()
    }

    private suspend fun SheetFile.songsNaming() = records.songsNaming(fileName, partApiId, isAlternate)

    @Suppress("TooGenericExceptionCaught") // a file left behind is the sweep's, not the caller's failure
    private suspend fun deleteOrLog(file: SheetFile, waiting: Boolean, unwanted: suspend () -> Boolean) {
        try {
            if (waiting) store.deleteIf(file, unwanted) else store.deleteIfIdle(file, unwanted)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            hatchet.w("Couldn't delete $file, so a later sweep will: ${e.message}")
        }
    }

    /**
     * Runs [block] while no other download or keep of [songId]'s Sheet for [file]'s part and
     * alternate runs, so the record it reads first is still the record when it writes its own and
     * deletes the copy that one superseded.
     */
    private suspend fun <T> inTurn(songId: Long, file: SheetFile, block: suspend () -> T): T =
        sheetTurns.take(sheetKey(songId, file), block)

    /**
     * Runs [action] on [confined] to the end even when the caller is cancelled, so the bookkeeping
     * never stops half-way. The caller may still see a [CancellationException] afterwards.
     */
    private suspend fun <T> bookkeeping(action: () -> T): T = withContext(NonCancellable + confined) { action() }

    /** Names [songId]'s Sheet for [file]'s part and alternate, whatever its file name. */
    private fun sheetKey(songId: Long, file: SheetFile) = file.recordFor(songId, outdated = false).sheetKey()

    /** Names this record's Sheet, whatever its file name. */
    private fun RetainedSheet.sheetKey() = copy(fileName = "", verifiedAt = 0, outdated = false)

    /** [songId]'s record of [file] while the Song is kept; a record a release left behind is none. */
    private suspend fun keptRecordOf(songId: Long, file: SheetFile): RetainedSheet? =
        recordOf(songId, file)?.takeIf { songId in protectedSongs.songIds() }

    private suspend fun recordOf(songId: Long, file: SheetFile): RetainedSheet? =
        records.getOne(songId, file.partApiId, file.isAlternate)

    private fun SheetFile.recordFor(songId: Long, outdated: Boolean) = RetainedSheet(
        songId = songId,
        partApiId = partApiId,
        isAlternate = isAlternate,
        fileName = fileName,
        verifiedAt = timeProvider.now().toEpochMilliseconds(),
        outdated = outdated,
    )

    private companion object {
        /** How long a failed background update waits before an open tries it again. */
        const val UPDATE_BACKOFF_MS = 60_000L

        /** How many times a sweep looks at the orphans: again once, if a refresh made it skip one. */
        const val SWEEP_PASSES = 2

        /** How many released Sheets' records a refresh forgets for each time it asks which Songs are kept. */
        const val FORGET_BATCH = 64

        /** How many landed updates wait for a slow collector before the oldest is dropped. */
        const val LANDED_BUFFER = 64
    }
}

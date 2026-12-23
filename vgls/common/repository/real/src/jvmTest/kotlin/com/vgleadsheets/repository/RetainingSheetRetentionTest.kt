package com.vgleadsheets.repository

import com.vgleadsheets.database.source.PendingSheetChange
import com.vgleadsheets.database.source.PendingSheetChangeDataSource
import com.vgleadsheets.database.source.RetainedSheetDataSource
import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.SheetFileStore
import com.vgleadsheets.downloader.file
import com.vgleadsheets.model.RetainedSheet
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.time.TimeProvider
import okio.Path.Companion.toPath
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

/** What the Sheet retention reads and deletes, without databases or files. */
class RetainingSheetRetentionTest {
    private val unused: (String) -> Any? = { error("unexpected call to $it") }

    @Test
    fun aFailedRenderAsksTheCatalogOnceHoweverManySongsAreKept() = runTest {
        val file = SheetFile(fileName = "Game - Tune", partApiId = "C", isAlternate = false)
        val catalogReads = mutableListOf<String>()
        val retention = RetainingSheetRetention(
            store = object : SheetFileStore by stub<SheetFileStore>("fileAt" to { file }, fallback = unused) {
                override suspend fun deleteIfIdle(file: SheetFile, unwanted: suspend () -> Boolean) = unwanted()
            },
            records = object : RetainedSheetDataSource by stub<RetainedSheetDataSource>(fallback = unused) {
                override suspend fun songsNaming(fileName: String, partApiId: String, isAlternate: Boolean) =
                    emptySet<Long>()
            },
            pendingChanges = stub<PendingSheetChangeDataSource>(fallback = unused),
            protectedSongs = { (1L..KEPT_SONGS).toSet() },
            fileNames = object : CatalogFileNames {
                override suspend fun all(): Set<String> = emptySet<String>().also { catalogReads += "all" }

                override suspend fun songsUsing(fileName: String) = setOf(KEPT_SONGS).also { catalogReads += "using" }
            },
            timeProvider = stub<TimeProvider>(fallback = unused),
            hatchet = RecordingHatchet(),
            updates = stub<CoroutineScope>(fallback = unused),
            foreground = flowOf(true),
        )

        val discarded = retention.discardUnrenderable("/pdfs/Game - Tune/C.pdf".toPath(), Exception("no PDF"))

        assertFalse(discarded, "the last kept Song's current Sheet stays")
        assertEquals(1, catalogReads.size, "catalog reads: $catalogReads")
    }

    @Test
    fun aRefreshThatBeginsWhileTheSweepChecksAFileKeepsTheFileItIsAboutToAdopt() = runBlocking {
        val rig = SweepRig()
        val refresh = rig.refreshDuringTheCheck(adopts = true)

        val sweep = async(Dispatchers.Default) { rig.retention.sweepOrphans() }
        rig.committed.awaitPromptly()
        rig.proceed.complete(Unit)
        refresh.awaitPromptly()
        sweep.awaitPromptly()

        assertEquals(emptyList(), rig.deleted.toList(), "the refresh's commit no longer names it, but it records it")
    }

    @Test
    fun aFileSkippedForARefreshIsSweptOnceTheRefreshEndsIfItIsStillAnOrphan() = runBlocking {
        val rig = SweepRig()
        val refresh = rig.refreshDuringTheCheck(adopts = false)

        val sweep = async(Dispatchers.Default) { rig.retention.sweepOrphans() }
        rig.committed.awaitPromptly()
        rig.awaitSettled()
        assertEquals(emptyList(), rig.deleted.toList(), "nothing goes while the refresh is under way")
        rig.proceed.complete(Unit)
        refresh.awaitPromptly()
        sweep.awaitPromptly()

        assertEquals(listOf(rig.old), rig.deleted.toList())
    }

    @Test
    fun aSweepWaitsForARefreshUnderWayWithoutHoldingAnotherRefreshUp() = runBlocking {
        val rig = SweepRig()
        val proceed = CompletableDeferred<Unit>()
        val began = CompletableDeferred<Unit>()
        val refresh = async(Dispatchers.Default) {
            rig.retention.catalogChanging {
                began.complete(Unit)
                proceed.await()
                rig.adopt()
            }
        }
        began.awaitPromptly()

        val sweep = async(Dispatchers.Default) { rig.retention.sweepOrphans() }
        rig.awaitSettled()
        assertFalse(sweep.isCompleted, "the sweep waits for the refresh under way")
        assertEquals(0, rig.checks, "and asks nothing of the catalog meanwhile")
        withTimeout(PROMPT_MS) { rig.retention.catalogChanging { } }

        proceed.complete(Unit)
        refresh.awaitPromptly()
        sweep.awaitPromptly()

        assertEquals(emptyList(), rig.deleted.toList(), "the refresh recorded the file the sweep would have taken")
    }

    @Test
    fun aCompletedRefreshForgetsTheRecordsOfSongsNobodyKeepsThenAndOnlyThose() = runBlocking {
        val rig = ForgetRig(keptAnswers = listOf(setOf(KEPT_SONGS)))

        rig.retention.catalogChanging {
            assertEquals(emptyList(), rig.forgotten.toList(), "nothing is forgotten while the refresh writes")
        }

        assertEquals(listOf(rig.released, rig.releasedAlternate), rig.forgotten.toList())
        assertEquals(listOf(rig.kept), rig.records.value)
    }

    @Test
    fun aRefreshThatFailsForgetsNothing() = runBlocking {
        val rig = ForgetRig(keptAnswers = listOf(setOf(KEPT_SONGS)))

        assertFailsWith<IllegalStateException> {
            rig.retention.catalogChanging { error("The catalog write failed.") }
        }

        assertEquals(emptyList(), rig.forgotten.toList())
    }

    @Test
    fun aSongKeptAgainAsItsRecordIsAboutToBeForgottenKeepsIt() = runBlocking {
        val rig = ForgetRig(keptAnswers = listOf(setOf(KEPT_SONGS), setOf(KEPT_SONGS, RELEASED_SONG)))

        rig.retention.catalogChanging { }

        assertEquals(emptyList(), rig.forgotten.toList(), "each record is looked at again in its Sheet's turn")
    }

    @Test
    fun aRefreshNeverWaitsForADownloadOfAReleasedSongsSheetAndALaterOneForgetsItsRecord() = runBlocking {
        val rig = ForgetRig(keptAnswers = listOf(setOf(KEPT_SONGS)))
        val download = async(Dispatchers.Default) { rig.retention.download(RELEASED_SONG, rig.released.file()) }
        rig.downloading.awaitPromptly()

        withTimeout(PROMPT_MS) { rig.retention.catalogChanging { } }
        assertEquals(listOf(rig.releasedAlternate), rig.forgotten.toList(), "the Sheet downloading is left")

        rig.downloadArrives.complete(Unit)
        download.awaitPromptly()
        rig.retention.catalogChanging { }
        assertEquals(listOf(rig.releasedAlternate, rig.released), rig.forgotten.toList())
    }

    @Test
    fun aRefreshAsksForTheKeptSongsOnceForManyRecordsNotOncePerRecord() = runBlocking {
        val rig = ForgetRig(keptAnswers = listOf(setOf(KEPT_SONGS)), moreReleased = MANY_RECORDS)

        rig.retention.catalogChanging { }

        assertEquals(listOf(rig.kept), rig.records.value)
        assertTrue(rig.keptReads <= MAX_KEPT_READS, "kept Songs read ${rig.keptReads} times")
    }

    @Test
    fun aSweepTakesAnUnrelatedOrphanWhileKeepingFilesAWaitingChangeStillNeeds() = runTest {
        val orphan = SheetFile(fileName = "Game - Orphan", partApiId = "C", isAlternate = false)
        val waitingBefore = SheetFile(fileName = "Game - Waiting", partApiId = "C", isAlternate = false)
        val waitingAfter = SheetFile(fileName = "Game - Waiting (New)", partApiId = "C", isAlternate = false)
        val pending = PendingSheetChange(
            id = 1,
            committedAt = 100,
            songId = 1,
            beforeFileName = waitingBefore.fileName,
            beforeHasVocals = false,
            beforeAltPageCount = 0,
            afterFileName = waitingAfter.fileName,
            afterHasVocals = false,
            afterAltPageCount = 0,
        )
        var failMarkOutdated = true
        val stored = mutableListOf(orphan, waitingBefore, waitingAfter)
        val attemptedDeletes = mutableListOf<SheetFile>()
        val retention = RetainingSheetRetention(
            store = object : SheetFileStore by stub<SheetFileStore>(
                "storedFiles" to { stored.toList() },
                fallback = unused,
            ) {
                override fun isReadable(file: SheetFile) = false

                override suspend fun deleteIfIdle(file: SheetFile, unwanted: suspend () -> Boolean): Boolean {
                    attemptedDeletes += file
                    if (!unwanted()) return false
                    stored.remove(file)
                    return true
                }
            },
            records = object : RetainedSheetDataSource by stub<RetainedSheetDataSource>(fallback = unused) {
                override fun getAll() = flowOf(emptyList<RetainedSheet>())

                override suspend fun songsNaming(fileName: String, partApiId: String, isAlternate: Boolean) =
                    emptySet<Long>()

                override suspend fun markOutdated(songIds: Collection<Long>, verifiedBefore: Long?) {
                    if (failMarkOutdated) throw IOException("database is busy")
                }
            },
            pendingChanges = object : PendingSheetChangeDataSource {
                var rows = listOf(pending)

                override suspend fun getAll() = rows

                override suspend fun insert(changes: List<PendingSheetChange>) = Unit

                override suspend fun remove(ids: Collection<Long>) {
                    rows = rows.filterNot { it.id in ids }
                }
            },
            protectedSongs = { setOf(1L) },
            fileNames = object : CatalogFileNames {
                override suspend fun all() = setOf("Game - Current")

                override suspend fun songsUsing(fileName: String) = emptySet<Long>()
            },
            timeProvider = stub<TimeProvider>(fallback = unused),
            hatchet = RecordingHatchet(),
            updates = stub<CoroutineScope>(fallback = unused),
        )

        retention.sweepOrphans()

        assertEquals(listOf(orphan), attemptedDeletes, "only the orphan is swept while its Song waits")

        failMarkOutdated = false
        attemptedDeletes.clear()
        retention.sweepOrphans()
        assertFalse(orphan in attemptedDeletes, "the orphan is gone")
    }

    @Test
    fun aSweepWhileARefreshAppliesPendingChangesAppliesNoneAgainAndDeletesNothing() = runBlocking {
        val orphan = SheetFile(fileName = "Game - Orphan", partApiId = "C", isAlternate = false)
        val pendingReads = AtomicInteger()
        val deleted = CopyOnWriteArrayList<SheetFile>()
        val retention = RetainingSheetRetention(
            store = object : SheetFileStore by stub<SheetFileStore>(fallback = unused) {
                override fun storedFiles() = listOf(orphan).filterNot { it in deleted }

                override suspend fun deleteIfIdle(file: SheetFile, unwanted: suspend () -> Boolean) =
                    unwanted().also { if (it) deleted += file }
            },
            records = object : RetainedSheetDataSource by stub<RetainedSheetDataSource>(fallback = unused) {
                override fun getAll() = flowOf(emptyList<RetainedSheet>())

                override suspend fun songsNaming(fileName: String, partApiId: String, isAlternate: Boolean) =
                    emptySet<Long>()
            },
            pendingChanges = object : PendingSheetChangeDataSource by NoPendingChanges {
                override suspend fun getAll() = NoPendingChanges.getAll().also { pendingReads.incrementAndGet() }
            },
            protectedSongs = { emptySet() },
            fileNames = object : CatalogFileNames {
                override suspend fun all() = setOf("Game - Current")

                override suspend fun songsUsing(fileName: String) = emptySet<Long>()
            },
            timeProvider = stub<TimeProvider>(fallback = unused),
            hatchet = RecordingHatchet(),
            updates = stub<CoroutineScope>(fallback = unused),
        )
        val applying = CompletableDeferred<Unit>()
        val proceed = CompletableDeferred<Unit>()
        val refresh = async(Dispatchers.Default) {
            retention.applyingPendingChanges {
                applying.complete(Unit)
                proceed.await()
            }
        }
        applying.awaitPromptly()

        withTimeout(PROMPT_MS) { retention.sweepOrphans() }
        assertEquals(0, pendingReads.get(), "the sweep leaves the pending changes to the refresh applying them")
        assertEquals(emptyList(), deleted.toList(), "and judges no file while they are half applied")

        proceed.complete(Unit)
        refresh.awaitPromptly()
        retention.sweepOrphans()
        assertEquals(1, pendingReads.get())
        assertEquals(listOf(orphan), deleted.toList())
    }

    @Test
    fun anUpdateAllowedWhileAnEarlierOneIsBeingRefusedStillRuns() = runBlocking {
        val rig = UpdateRig()
        val refusing = CountDownLatch(1)
        rig.retention.open(KEPT_SONGS, rig.new) {
            // Offline when asked, and the network returns before this update has given its claim up.
            rig.onDispatch = refusing::countDown
            rig.asked.complete(Unit)
            check(refusing.await(PROMPT_MS, TimeUnit.MILLISECONDS)) { "No other update asked for the claim." }
            throw IOException("No network.")
        }
        withTimeout(PROMPT_MS) { rig.asked.await() }

        rig.retention.open(KEPT_SONGS, rig.new) { }

        withTimeout(PROMPT_MS) { rig.updated.await() }
    }

    @Test
    fun aRefusedUpdateTheAppLeavesMeanwhileDoesNotRunBesideTheNextOne() = runBlocking {
        val rig = UpdateRig()
        rig.failing = true
        val asks = AtomicInteger()
        rig.retention.open(KEPT_SONGS, rig.new) {
            if (asks.incrementAndGet() == 1) {
                // Refused, but the app has left, and so cut this update off, before the refusal is over.
                rig.shown.value = false
                rig.asked.complete(Unit)
                check(rig.left.await(PROMPT_MS, TimeUnit.MILLISECONDS)) { "The update never saw the app leave." }
                throw IOException("No network.")
            }
        }
        withTimeout(PROMPT_MS) { rig.asked.await() }

        val claiming = CompletableDeferred<Unit>()
        rig.onBookkeeping = { claiming.complete(Unit) }
        rig.retention.open(KEPT_SONGS, rig.new) { }
        withTimeout(PROMPT_MS) { claiming.await() }
        rig.shown.value = true
        rig.awaitUpdates()

        assertEquals(1, rig.fetches.get(), "only the update that holds the claim fetches, then it backs off")
        assertEquals(1, asks.get(), "a refused update is over; the next open asks again")
    }

    @Test
    fun aFailedUpdateThatTheAppLeavesMeanwhileStillBacksOff() = runBlocking {
        val rig = UpdateRig()
        rig.failing = true
        val tripped = AtomicBoolean(false)
        rig.onBookkeeping = {
            if (rig.fetches.get() > 0 && tripped.compareAndSet(false, true)) {
                rig.shown.value = false
                check(rig.left.await(PROMPT_MS, TimeUnit.MILLISECONDS)) { "The update never saw the app leave." }
                rig.shown.value = true
            }
        }
        rig.retention.open(KEPT_SONGS, rig.new) { }
        withTimeout(PROMPT_MS) { rig.awaitUpdates() }

        assertEquals(1, rig.fetches.get(), "a failed update the app left retried without its backoff")
        rig.retention.open(KEPT_SONGS, rig.new) { }
        withTimeout(PROMPT_MS) { rig.awaitUpdates() }
        assertEquals(1, rig.fetches.get(), "an open during the backoff fetched the failed update again")
    }

    /**
     * A retention with a kept Song whose [new] Sheet is not in the store yet, so each open serves its
     * [old] copy and asks for the update; [updated] completes once one is fetched. Its bookkeeping
     * runs in the order it is asked for; [onBookkeeping] runs on the confined dispatcher just before
     * each block, and [onDispatch] when a block is scheduled. The app is in the foreground while
     * [shown]; [left] opens once an update has seen it leave.
     */
    private inner class UpdateRig {
        val new = SheetFile(fileName = "Game - New", partApiId = "C", isAlternate = false)
        val asked = CompletableDeferred<Unit>()
        val updated = CompletableDeferred<Unit>()
        val shown = MutableStateFlow(true)
        val left = CountDownLatch(1)
        val fetches = AtomicInteger()

        /** While true, every fetch fails. */
        @Volatile
        var failing = false

        /** Called on the confined dispatcher just before each bookkeeping block runs. */
        @Volatile
        var onBookkeeping: () -> Unit = {}

        /** Called when a bookkeeping block is scheduled, before the confined dispatcher runs it. */
        @Volatile
        var onDispatch: (() -> Unit)? = null

        private val updates = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        private val old = new.copy(fileName = "Game - Old")
        private val confined = object : CoroutineDispatcher() {
            private val inner = Dispatchers.Default.limitedParallelism(1)

            override fun dispatch(context: CoroutineContext, block: Runnable) {
                val before = onBookkeeping
                val dispatched = onDispatch
                inner.dispatch(context) {
                    before()
                    block.run()
                }
                dispatched?.invoke()
            }
        }

        val retention = RetainingSheetRetention(
            store = object : SheetFileStore by stub<SheetFileStore>(fallback = unused) {
                override fun isReadable(file: SheetFile) = file == old

                override fun pathOf(file: SheetFile) = "/pdfs/${file.fileName}/C.pdf".toPath()

                override suspend fun ensure(file: SheetFile): Boolean {
                    fetches.incrementAndGet()
                    if (failing) throw IOException("The PDF server failed $file.")
                    return updated.complete(Unit)
                }

                override suspend fun deleteIf(file: SheetFile, unwanted: suspend () -> Boolean) = false
            },
            records = object : RetainedSheetDataSource by stub<RetainedSheetDataSource>(fallback = unused) {
                override suspend fun getOne(songId: Long, partApiId: String, isAlternate: Boolean) = RetainedSheet(
                    songId = songId,
                    partApiId = partApiId,
                    isAlternate = isAlternate,
                    fileName = old.fileName,
                    verifiedAt = 0,
                    outdated = true,
                )

                override suspend fun record(sheet: RetainedSheet) = Unit
            },
            pendingChanges = NoPendingChanges,
            protectedSongs = { setOf(KEPT_SONGS) },
            fileNames = stub<CatalogFileNames>(fallback = unused),
            timeProvider = stub<TimeProvider>("now" to { Instant.fromEpochMilliseconds(0) }, fallback = unused),
            hatchet = RecordingHatchet(),
            updates = updates,
            confined = confined,
            foreground = flow {
                shown.collect {
                    emit(it)
                    if (!it) left.countDown()
                }
            },
        )

        /** Waits until every update the opens so far started is over. */
        suspend fun awaitUpdates() = withTimeout(PROMPT_MS) {
            updates.coroutineContext.job.children.forEach { it.join() }
        }
    }

    /**
     * A retention with a kept Song's record and two of a released Song's, plus [moreReleased] of
     * other parts; its kept Songs are each of [keptAnswers] in turn, then the last one. A download
     * waits for [downloadArrives].
     */
    private inner class ForgetRig(keptAnswers: List<Set<Long>>, moreReleased: Int = 0) {
        val kept = record(KEPT_SONGS, isAlternate = false)
        val released = record(RELEASED_SONG, isAlternate = false)
        val releasedAlternate = record(RELEASED_SONG, isAlternate = true)
        val records = MutableStateFlow(
            listOf(kept, released, releasedAlternate) +
                List(moreReleased) { record(RELEASED_SONG, isAlternate = false, part = "P$it") },
        )
        val forgotten = CopyOnWriteArrayList<RetainedSheet>()
        val downloading = CompletableDeferred<Unit>()
        val downloadArrives = CompletableDeferred<Unit>()
        private val answers = ArrayDeque(keptAnswers)

        @Volatile
        var keptReads = 0

        val retention = RetainingSheetRetention(
            store = object : SheetFileStore by stub<SheetFileStore>(fallback = unused) {
                override suspend fun download(file: SheetFile) {
                    downloading.complete(Unit)
                    downloadArrives.await()
                }
            },
            records = object : RetainedSheetDataSource by stub<RetainedSheetDataSource>(fallback = unused) {
                override fun getAll() = records

                override suspend fun getOne(songId: Long, partApiId: String, isAlternate: Boolean) =
                    records.value.firstOrNull {
                        it.songId == songId && it.partApiId == partApiId && it.isAlternate == isAlternate
                    }

                override suspend fun removeOne(songId: Long, partApiId: String, isAlternate: Boolean) {
                    val gone = records.value.filter {
                        it.songId == songId && it.partApiId == partApiId && it.isAlternate == isAlternate
                    }
                    forgotten += gone
                    records.value -= gone.toSet()
                }
            },
            pendingChanges = NoPendingChanges,
            protectedSongs = {
                keptReads++
                if (answers.size > 1) answers.removeFirst() else answers.first()
            },
            fileNames = object : CatalogFileNames {
                override suspend fun all(): Set<String> = error("unexpected catalog read")

                override suspend fun songsUsing(fileName: String): Set<Long> = error("unexpected catalog read")
            },
            timeProvider = stub<TimeProvider>("now" to { Instant.fromEpochMilliseconds(0) }, fallback = unused),
            hatchet = RecordingHatchet(),
            updates = stub<CoroutineScope>(fallback = unused),
        )

        private fun record(songId: Long, isAlternate: Boolean, part: String = "C") = RetainedSheet(
            songId = songId,
            partApiId = part,
            isAlternate = isAlternate,
            fileName = "Game - Tune $songId",
            verifiedAt = 0,
            outdated = false,
        )
    }

    /**
     * A retention over one stored file, [old], that the catalog no longer names; [adopt] records it
     * for a kept Song, as a refresh does with a kept Song's old file.
     */
    private inner class SweepRig {
        val old = SheetFile(fileName = "Game - Old", partApiId = "C", isAlternate = false)
        val deleted = CopyOnWriteArrayList<SheetFile>()
        val committed = CompletableDeferred<Unit>()
        val proceed = CompletableDeferred<Unit>()

        /** How many times the catalog was asked whether a Song uses a file: each orphan check asks once. */
        @Volatile
        var checks = 0

        private val records = MutableStateFlow(emptyList<RetainedSheet>())

        @Volatile
        private var duringCheck: suspend () -> Unit = {}

        val retention = RetainingSheetRetention(
            store = object : SheetFileStore by stub<SheetFileStore>(fallback = unused) {
                override fun storedFiles() = listOf(old).filterNot { it in deleted }

                override suspend fun deleteIfIdle(file: SheetFile, unwanted: suspend () -> Boolean) =
                    unwanted().also { if (it) deleted += file }
            },
            records = object : RetainedSheetDataSource by stub<RetainedSheetDataSource>(fallback = unused) {
                override fun getAll() = records

                override suspend fun songsNaming(fileName: String, partApiId: String, isAlternate: Boolean) =
                    records.value.filter { it.fileName == fileName }.mapTo(HashSet()) { it.songId }
            },
            pendingChanges = NoPendingChanges,
            protectedSongs = { setOf(KEPT_SONGS) },
            fileNames = object : CatalogFileNames {
                override suspend fun all() = setOf("Game - New")

                override suspend fun songsUsing(fileName: String): Set<Long> {
                    checks++
                    duringCheck().also { duringCheck = {} }
                    return emptySet()
                }
            },
            timeProvider = stub<TimeProvider>(fallback = unused),
            hatchet = RecordingHatchet(),
            updates = stub<CoroutineScope>(fallback = unused),
        )

        fun adopt() {
            val record = RetainedSheet(
                songId = KEPT_SONGS,
                partApiId = old.partApiId,
                isAlternate = old.isAlternate,
                fileName = old.fileName,
                verifiedAt = 0,
                outdated = true,
            )
            records.value = listOf(record)
        }

        /**
         * Starts a refresh while the sweep's first orphan check reads the catalog, so the check sees
         * the catalog the refresh committed; the refresh records [old] once [proceed] completes, when
         * it [adopts] it.
         */
        fun refreshDuringTheCheck(adopts: Boolean): Deferred<Unit> {
            val refresh = CompletableDeferred<Unit>()
            duringCheck = {
                val began = CompletableDeferred<Unit>()
                val job = CoroutineScope(Dispatchers.Default).async {
                    retention.catalogChanging {
                        began.complete(Unit)
                        committed.complete(Unit)
                        proceed.await()
                        if (adopts) adopt()
                    }
                }
                began.await()
                job.invokeOnCompletion { refresh.complete(Unit) }
            }
            return refresh
        }

        /** Lets whatever nothing holds back run. */
        suspend fun awaitSettled() = repeat(SETTLE_YIELDS) {
            yield()
            Thread.sleep(1)
        }
    }

    private suspend fun <T> Deferred<T>.awaitPromptly(): T = withTimeout(PROMPT_MS) { await() }

    /** No catalog change waiting to be applied. */
    // Also in SetlistUpkeepTest: the shared :vgls:common:testing doesn't depend on the database API, and this
    // three-line double doesn't warrant making it.
    private object NoPendingChanges : PendingSheetChangeDataSource {
        override suspend fun getAll() = emptyList<PendingSheetChange>()

        override suspend fun insert(changes: List<PendingSheetChange>) = Unit

        override suspend fun remove(ids: Collection<Long>) = Unit
    }

    private companion object {
        const val KEPT_SONGS = 20L
        const val RELEASED_SONG = 21L
        const val MANY_RECORDS = 200

        /** Once to find the records to forget, then once for each batch of them. */
        const val MAX_KEPT_READS = 6
        const val PROMPT_MS = 5_000L
        const val SETTLE_YIELDS = 50
    }
}

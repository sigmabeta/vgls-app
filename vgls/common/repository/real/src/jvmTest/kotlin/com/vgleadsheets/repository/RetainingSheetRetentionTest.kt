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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.time.TimeProvider
import okio.Path.Companion.toPath
import java.util.concurrent.CopyOnWriteArrayList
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

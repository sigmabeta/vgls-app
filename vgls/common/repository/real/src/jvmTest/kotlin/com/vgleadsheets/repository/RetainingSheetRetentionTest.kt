package com.vgleadsheets.repository

import com.vgleadsheets.database.source.RetainedSheetDataSource
import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.SheetFileStore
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
import kotlin.test.assertFalse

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

    private companion object {
        const val KEPT_SONGS = 20L
        const val PROMPT_MS = 5_000L
        const val SETTLE_YIELDS = 50
    }
}

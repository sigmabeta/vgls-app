package com.vgleadsheets.offline

import com.vgleadsheets.repository.RetainingSheetRetention
import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.SheetFileStore
import com.vgleadsheets.downloader.offlineSheetFiles
import com.vgleadsheets.model.Song
import com.vgleadsheets.offline.SetlistOfflineStatus.Phase
import com.vgleadsheets.database.source.PendingSheetChange
import com.vgleadsheets.database.source.PendingSheetChangeDataSource
import com.vgleadsheets.database.source.RetainedSheetDataSource
import com.vgleadsheets.model.RetainedSheet
import com.vgleadsheets.repository.RealSetlistOfflineRepository
import com.vgleadsheets.repository.CatalogFileNames
import com.vgleadsheets.repository.SongLookup
import com.vgleadsheets.timers.TimerScale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import net.sigmabeta.sage.connectivity.NetworkStatus
import net.sigmabeta.sage.connectivity.NetworkStatusProvider
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.logging.BasicHatchet
import net.sigmabeta.sage.time.TimeProvider
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import com.vgleadsheets.model.setlist.SetlistUpkeep as StoredUpkeep

/**
 * The upkeep driver against an in-memory store: it survives errors, restarts a Sheet only when that
 * Sheet stops being needed, re-checks the store after a catalog refresh, downloads only while the app
 * is in the foreground, and labels each kept Setlist.
 */
@Suppress("LargeClass") // the upkeep's specs share one harness
class SetlistUpkeepTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val kept = MutableStateFlow<List<StoredUpkeep>>(emptyList())
    private val catalog = ConcurrentHashMap<Long, Song>()
    private val catalogChanges = MutableStateFlow(0)
    private val refreshes = MutableStateFlow(0)
    private val foreground = MutableStateFlow(true)
    private val store = InMemoryStore()
    private val records = InMemoryRecords()
    private val protectedReads = AtomicInteger()

    private var retryDelay = 100.milliseconds
    private var maxRetryDelay = 60.seconds

    private val upkeep by lazy { newUpkeep() }

    private fun newUpkeep(
        scope: CoroutineScope = this.scope,
        dispatchers: SageDispatchers = Dispatchers.Default.let { SageDispatchers(it, it, it, it) },
        retryDelay: Duration = this.retryDelay,
        maxRetryDelay: Duration = this.maxRetryDelay,
        timerScale: TimerScale = TimerScale.Identity,
    ) = SetlistUpkeep(
        repository = RealSetlistOfflineRepository(
            upkeepDataSource = FakeUpkeepDataSource(kept),
            songLookup = SongLookup { id -> catalog[id] },
            timeProvider = FixedTime,
            catalogChanges = catalogChanges,
            catalogRefreshes = refreshes,
        ),
        store = store,
        retention = RetainingSheetRetention(
            store = store,
            records = records,
            pendingChanges = NoPendingChanges,
            protectedSongs = {
                protectedReads.incrementAndGet()
                kept.value.flatMapTo(HashSet()) { it.songIds }
            },
            fileNames = object : CatalogFileNames {
                override suspend fun all(): Set<String> = emptySet()

                override suspend fun songsUsing(fileName: String): Set<Long> = emptySet()
            },
            hatchet = BasicHatchet(),
            timeProvider = FixedTime,
            updates = scope,
            // On the upkeep's dispatcher, so a virtual-time test drives the retention's bookkeeping too.
            confined = dispatchers.disk.limitedParallelism(1),
            foreground = foreground,
        ),
        networkStatusProvider = AlwaysOnline,
        foreground = foreground,
        scope = scope,
        dispatchers = dispatchers,
        hatchet = BasicHatchet(),
        retryDelay = retryDelay,
        maxRetryDelay = maxRetryDelay,
        timerScale = timerScale,
    )

    @AfterTest
    fun stop() = scope.cancel()

    @Test
    fun anErrorWhileCheckingTheStoreIsSurvivedAndTheUpkeepCarriesOn() = runBlocking<Unit> {
        val song = song(1)
        store.failNextRead = true
        keep(1, song)

        val job = upkeep.start()

        awaitPhase(1, Phase.DOWNLOADED)
        assertTrue(job.isActive)
        val another = song(2)
        keep(2, another)
        awaitPhase(2, Phase.DOWNLOADED)
    }

    @Test
    fun anErrorDuringTheSweepIsSurvived() = runBlocking<Unit> {
        store.failSweep = true
        keep(1, song(1))

        val job = upkeep.start()

        awaitPhase(1, Phase.DOWNLOADED)
        assertTrue(job.isActive)
    }

    @Test
    fun aReorderARepeatAnotherSetlistsPauseOrASongRowWriteLeavesTheSheetInFlight() = runBlocking<Unit> {
        val first = song(1)
        val second = song(2)
        store.hold()
        keep(1, first, second)
        keep(2, second)
        upkeep.start()
        store.awaitRequests(1)

        setEntries(1, second, first)
        setEntries(1, second, first, first)
        val waits = upkeep.downloadWaits.value
        kept.update { all -> all.map { if (it.setlistId == 2L) it.copy(paused = true) else it } }
        catalog[first.id] = first.copy(playCount = 1, lastDownloaded = 1)
        catalogChanges.value++
        awaitStatus(2) { it is SetlistOfflineStatus.Kept && it.paused }
        awaitWaitAfter(waits)
        assertEquals(1, store.active.get(), "Downloads in flight after the restart")
        store.releaseAll()

        awaitPhase(1, Phase.DOWNLOADED)
        assertEquals(1, store.mostActive.get(), "Most downloads in flight at once")
        assertEquals(emptyList(), store.cutOff.toList())
        assertEquals(store.requests.distinct(), store.requests.toList(), "A Sheet was requested twice")
        assertEquals(2 * first.offlineSheetFiles().size, store.requests.size)
    }

    @Test
    fun pausingTheOnlySetlistThatNeedsTheSheetInFlightCutsItOff() = runBlocking<Unit> {
        store.hold()
        keep(1, song(1))
        upkeep.start()
        store.awaitRequests(1)

        kept.update { all -> all.map { it.copy(paused = true) } }

        withTimeout(WAIT) { while (store.cutOff.isEmpty()) kotlinx.coroutines.delay(5) }
        awaitPhase(1, Phase.PAUSED)
    }

    @Test
    fun aCompletedRefreshThatRemovedSheetsFetchesThemAgain() = runBlocking<Unit> {
        val song = song(1)
        val sheets = song.offlineSheetFiles().size
        keep(1, song)
        upkeep.start()
        awaitPhase(1, Phase.DOWNLOADED)

        store.hold()
        store.present.clear()
        refreshes.value++

        awaitStatus(1) { it is SetlistOfflineStatus.Kept && it.phase == Phase.DOWNLOADING && it.downloaded == 0 }
        store.releaseAll()
        awaitPhase(1, Phase.DOWNLOADED)
        assertEquals(2 * sheets, store.requests.size)
    }

    @Test
    fun aFetchThatFinishesAfterARefreshOutdatedItsRecordFetchesTheUpdateAgain() = runBlocking<Unit> {
        val song = song(1)
        val sheets = song.offlineSheetFiles()
        val recorded = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        records.onRecord = {
            if (recorded.complete(Unit)) resume.await()
        }
        keep(1, song)
        upkeep.start()
        withTimeout(WAIT) { recorded.await() }
        awaitStatus(1) { it is SetlistOfflineStatus.Kept && it.downloaded == 1 }
        val held = store.requests.single()

        records.markOutdated(listOf(song.id))
        awaitStatus(1) { it is SetlistOfflineStatus.Kept && it.updatePending == 1 }
        resume.complete(Unit)

        awaitStatus(1) {
            it is SetlistOfflineStatus.Kept && it.phase == Phase.DOWNLOADED && it.updatePending == 0
        }
        assertEquals(2, store.requests.count { it == held }, "the outdated Sheet was not fetched again")
        assertEquals(sheets.size + 1, store.requests.size, "only the outdated Sheet was fetched again")
        assertEquals(sheets.toSet(), store.present.toSet())
    }

    @Test
    fun aFetchWhoseRecordTurnsOutdatedBeforeItLandsIsFetchedAgain() = runBlocking<Unit> {
        val single = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        val scope = CoroutineScope(SupervisorJob() + single)
        val song = song(1)
        val sheets = song.offlineSheetFiles()
        val first = sheets.first()
        val held = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        val tripped = AtomicBoolean(false)
        records.onRecord = {
            if (tripped.compareAndSet(false, true)) {
                records.markOutdated(listOf(song.id))
                held.complete(Unit)
                resume.await()
            }
        }
        try {
            val testUpkeep = newUpkeep(
                scope = scope,
                dispatchers = SageDispatchers(single, single, single, single),
            )
            keep(1, song)
            testUpkeep.start()
            withTimeout(WAIT) { held.await() }
            withTimeout(WAIT) {
                testUpkeep.status(1).first { it is SetlistOfflineStatus.Kept && it.updatePending == 1 }
            }
            resume.complete(Unit)
            withTimeout(WAIT) {
                testUpkeep.status(1).first {
                    it is SetlistOfflineStatus.Kept && it.phase == Phase.DOWNLOADED && it.updatePending == 0
                }
            }
            assertEquals(2, store.requests.count { it == first }, "the outdated Sheet was not fetched again")
            assertEquals(sheets.size + 1, store.requests.size, "only the outdated Sheet was fetched again")
        } finally {
            resume.complete(Unit)
            scope.cancel()
            single.close()
        }
    }

    @Test
    fun aScanThatFindsASheetGoneDoesNotKeepItWhenAFetchAddsItMeanwhile() = runBlocking<Unit> {
        val song = song(1)
        val sheets = song.offlineSheetFiles()
        val first = sheets.first()
        val scanReading = CompletableDeferred<Unit>()
        val releaseScan = CountDownLatch(1)
        val resumeFetch = CompletableDeferred<Unit>()
        val staged = AtomicBoolean(false)
        val heldFetch = AtomicBoolean(false)
        val scanHeld = AtomicBoolean(false)
        records.onBeforeRecord = { sheet ->
            if (sheet.songId == song.id && staged.compareAndSet(false, true)) {
                store.present.clear()
                store.hold()
                store.onReadable = { file ->
                    if (file == first && scanHeld.compareAndSet(false, true)) {
                        scanReading.complete(Unit)
                        check(releaseScan.await(WAIT.inWholeMilliseconds, TimeUnit.MILLISECONDS)) {
                            "The scan was never released."
                        }
                    }
                }
            }
        }
        records.onRecord = {
            if (heldFetch.compareAndSet(false, true)) resumeFetch.await()
        }
        keep(1, song)
        val scanUpkeep = newUpkeep(
            dispatchers = Dispatchers.IO.let { SageDispatchers(it, it, it, it) },
        )
        scanUpkeep.start()
        try {
            withTimeout(WAIT) { scanReading.await() }
            resumeFetch.complete(Unit)
            withTimeout(WAIT) {
                scanUpkeep.status(1).first { it is SetlistOfflineStatus.Kept && it.downloaded == 1 }
            }
            releaseScan.countDown()
            withTimeout(WAIT) {
                scanUpkeep.status(1).first { it is SetlistOfflineStatus.Kept && it.downloaded == 0 }
            }
        } finally {
            resumeFetch.complete(Unit)
            releaseScan.countDown()
            store.releaseAll()
        }

        withTimeout(WAIT) {
            scanUpkeep.status(1).first { it is SetlistOfflineStatus.Kept && it.phase == Phase.DOWNLOADED }
        }
        assertEquals(sheets.toSet(), store.present.toSet(), "a Sheet the scan found gone stayed missing")
    }

    @Test
    fun aFetchThatFinishesAfterTheStoreLosesItsSheetDoesNotMarkItPresent() = runBlocking<Unit> {
        val song = song(1)
        val recorded = CompletableDeferred<Unit>()
        val resume = CompletableDeferred<Unit>()
        records.onRecord = {
            if (recorded.complete(Unit)) resume.await()
        }
        keep(1, song)
        upkeep.start()
        withTimeout(WAIT) { recorded.await() }
        awaitStatus(1) { it is SetlistOfflineStatus.Kept && it.downloaded == 1 }

        store.present.clear()
        refreshes.value++
        awaitStatus(1) { it is SetlistOfflineStatus.Kept && it.downloaded == 0 }
        resume.complete(Unit)

        awaitPhase(1, Phase.DOWNLOADED)
        assertEquals(song.offlineSheetFiles().toSet(), store.present.toSet())
    }

    @Test
    fun anOutdatedRecordShowsItsSheetsAsUpdatePendingWhileTheWorkerDownloadsTheirUpdate() = runBlocking<Unit> {
        val song = song(1)
        val sheets = song.offlineSheetFiles().size
        keep(1, song)
        upkeep.start()
        awaitPhase(1, Phase.DOWNLOADED)
        assertEquals(sheets, records.getAll().value.size)

        store.hold()
        records.markOutdated(listOf(song.id))

        // Only the records changed, but the Sheets stopped being current: the worker starts over.
        val pending = awaitStatus(1) { it is SetlistOfflineStatus.Kept && it.updatePending == sheets }
        pending as SetlistOfflineStatus.Kept
        assertEquals(Phase.DOWNLOADED, pending.phase)
        assertEquals(sheets, pending.downloaded)
        assertEquals(emptySet(), pending.missingSongIds)
        store.awaitRequests(sheets + 1)

        store.releaseAll()
        awaitStatus(1) { it is SetlistOfflineStatus.Kept && it.updatePending == 0 }
        assertEquals(2 * sheets, store.requests.size)
    }

    @Test
    fun anOrdinaryDownloadDoesNotStartAnotherPassOrFetchItsCurrentCopyAgain() = runBlocking<Unit> {
        val song = song(1)
        val sheets = song.offlineSheetFiles()
        keep(1, song)
        upkeep.start()
        awaitPhase(1, Phase.DOWNLOADED)
        withTimeout(WAIT) { upkeep.lastRun.first { it != null && it.wanted == sheets.size } }
        kotlinx.coroutines.delay(SETTLE_MS)

        assertEquals(1, upkeep.lastRun.value?.number, "an ordinary download started another pass")
        assertEquals(sheets.size, store.requests.size, "a current Sheet was fetched again")
    }

    @Test
    fun aRecordChangeThatLeavesItsSheetCurrentRechecksOnlyThatSheetAndStartsNoPass() = runBlocking<Unit> {
        val first = song(1)
        val second = song(2)
        keep(1, first, second)
        upkeep.start()
        awaitPhase(1, Phase.DOWNLOADED)
        val run = withTimeout(WAIT) { upkeep.lastRun.first { it != null && it.wanted > 0 } }
        kotlinx.coroutines.delay(SETTLE_MS)
        store.reads.set(0)

        records.record(records.getAll().value.first().copy(verifiedAt = 1))

        withTimeout(WAIT) { while (store.reads.get() == 0) kotlinx.coroutines.delay(5) }
        kotlinx.coroutines.delay(SETTLE_MS)
        assertEquals(1, store.reads.get())
        assertEquals(run, upkeep.lastRun.value)
    }

    @Test
    fun aPassReadsTheKeptSongsAndTheRecordsOnceNotOncePerSheet() = runBlocking<Unit> {
        val first = song(1)
        val second = song(2)
        val sheets = first.offlineSheetFiles().size + second.offlineSheetFiles().size
        keep(1, first, second)

        upkeep.start()
        awaitPhase(1, Phase.DOWNLOADED)

        assertEquals(sheets, records.getAll().value.size)
        assertTrue(protectedReads.get() < sheets, "kept Songs read ${protectedReads.get()} times for $sheets Sheets")
        val allReads = records.allReads.get()
        assertTrue(allReads < sheets, "all records read $allReads times for $sheets Sheets")
    }

    @Test
    fun nothingDownloadsWhileTheAppIsInTheBackground() = runBlocking<Unit> {
        foreground.value = false
        keep(1, song(1))
        upkeep.start()

        val run = withTimeout(WAIT) { upkeep.lastRun.first { it != null && !it.canDownload && it.wanted > 0 } }

        assertEquals(false, run?.canDownload)
        assertEquals(0, store.requests.size)
        foreground.value = true
        awaitPhase(1, Phase.DOWNLOADED)
    }

    @Test
    fun aPausedSetlistWithEverySheetPresentReadsDownloaded() = runBlocking<Unit> {
        val song = song(1)
        store.present += song.offlineSheetFiles()
        keep(1, song)
        kept.update { all -> all.map { it.copy(paused = true) } }
        upkeep.start()

        val status = awaitPhase(1, Phase.DOWNLOADED)

        assertTrue(status.paused)
    }

    @Test
    fun aFailedSongsDownloadIsNamedUntilItSucceeds() = runBlocking<Unit> {
        retryDelay = 1.hours
        val song = song(1)
        val sheets = song.offlineSheetFiles()
        store.failOnce += sheets
        keep(1, song)
        upkeep.start()

        val failed = awaitPhase(1, Phase.INCOMPLETE)
        assertEquals(setOf(song.id), failed.missingSongIds)
        assertEquals(0, failed.downloaded)
        kotlinx.coroutines.delay(SETTLE_MS)
        assertEquals(sheets.size, store.requests.size, "the long timer must not have retried it")

        refreshes.value++

        val ready = awaitPhase(1, Phase.DOWNLOADED)
        assertEquals(emptySet(), ready.missingSongIds)
        assertEquals(2 * sheets.size, store.requests.size)
    }

    @Test
    fun aFailedSheetIsRetriedOnATimerWithoutAnyOtherChange() = runBlocking<Unit> {
        val song = song(1)
        val sheets = song.offlineSheetFiles()
        store.failOnce += sheets
        keep(1, song)
        upkeep.start()

        val failed = awaitPhase(1, Phase.INCOMPLETE)
        assertEquals(setOf(song.id), failed.missingSongIds)
        assertNull(upkeep.lastRun.value)

        val ready = awaitPhase(1, Phase.DOWNLOADED)
        assertEquals(emptySet(), ready.missingSongIds)
        assertEquals(2 * sheets.size, store.requests.size)
        val settled = withTimeout(WAIT) { upkeep.lastRun.first { it != null && it.canDownload } }
        assertEquals(1, settled?.number)
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun aPassWhoseScanIsSupersededByItsLastFetchDoesNotPublishARun() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val sessionScope = CoroutineScope(SupervisorJob() + dispatcher)
        val resume = CompletableDeferred<Unit>()
        try {
            val song = song(1)
            val sheets = song.offlineSheetFiles()
            val recordsWritten = AtomicInteger()
            val lastRecorded = CompletableDeferred<Unit>()
            records.onRecord = {
                if (recordsWritten.incrementAndGet() == sheets.size) {
                    lastRecorded.complete(Unit)
                    resume.await()
                }
            }
            val virtualUpkeep = newUpkeep(
                scope = sessionScope,
                dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher),
            )
            keep(1, song)
            virtualUpkeep.start()
            testScheduler.runCurrent()
            withTimeout(WAIT) { lastRecorded.await() }
            resume.complete(Unit)
            refreshes.value++
            testScheduler.runCurrent()
            withTimeout(WAIT) {
                virtualUpkeep.status(1).first { it is SetlistOfflineStatus.Kept && it.phase == Phase.DOWNLOADED }
            }
            withTimeout(WAIT) { virtualUpkeep.lastRun.first { it != null && it.wanted == sheets.size } }
            testScheduler.advanceTimeBy(SETTLE_MS)
            testScheduler.runCurrent()
            assertEquals(1, virtualUpkeep.lastRun.value?.number, "a pass whose scan was superseded published a run")
        } finally {
            resume.complete(Unit)
            sessionScope.cancel()
        }
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun aPermanentlyFailingSheetStaysIncompleteWhileItIsRetried() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val sessionScope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            val virtualUpkeep = newUpkeep(
                scope = sessionScope,
                dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher),
                retryDelay = 1.seconds,
                maxRetryDelay = 4.seconds,
            )
            val song = song(1)
            val sheets = song.offlineSheetFiles()
            store.failAlways += sheets
            keep(1, song)
            virtualUpkeep.start()
            testScheduler.runCurrent()

            assertEquals(Phase.INCOMPLETE, currentPhase(virtualUpkeep))
            assertEquals(sheets.size, store.requests.size)
            store.holdFailures = true
            store.hold()
            testScheduler.advanceTimeBy(1_000)
            testScheduler.runCurrent()

            assertEquals(sheets.size + 1, store.requests.size, "the retry is waiting on the server")
            assertEquals(1, store.active.get())
            assertEquals(Phase.INCOMPLETE, currentPhase(virtualUpkeep), "the status must not flicker while retrying")

            store.releaseAll()
            testScheduler.runCurrent()
            assertEquals(2 * sheets.size, store.requests.size)
            assertEquals(Phase.INCOMPLETE, currentPhase(virtualUpkeep))
        } finally {
            store.releaseAll()
            sessionScope.cancel()
        }
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun aPermanentlyFailingSheetBacksOffExponentiallyUpToACap() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val sessionScope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            val virtualUpkeep = newUpkeep(
                scope = sessionScope,
                dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher),
                retryDelay = 1.seconds,
                maxRetryDelay = 4.seconds,
            )
            val song = song(1)
            val sheets = song.offlineSheetFiles()
            store.failAlways += sheets
            keep(1, song)
            virtualUpkeep.start()
            testScheduler.runCurrent()
            assertEquals(sheets.size, store.requests.size)
            assertEquals(Phase.INCOMPLETE, currentPhase(virtualUpkeep))
            assertNull(virtualUpkeep.lastRun.value)

            testScheduler.advanceTimeBy(999)
            testScheduler.runCurrent()
            assertEquals(sheets.size, store.requests.size, "not retried before the first delay")
            testScheduler.advanceTimeBy(1)
            testScheduler.runCurrent()
            assertEquals(2 * sheets.size, store.requests.size, "retried at the first delay")

            testScheduler.advanceTimeBy(1_999)
            testScheduler.runCurrent()
            assertEquals(2 * sheets.size, store.requests.size, "the second retry waits twice as long")
            testScheduler.advanceTimeBy(1)
            testScheduler.runCurrent()
            assertEquals(3 * sheets.size, store.requests.size)

            testScheduler.advanceTimeBy(3_999)
            testScheduler.runCurrent()
            assertEquals(3 * sheets.size, store.requests.size, "the third retry waits four times as long")
            testScheduler.advanceTimeBy(1)
            testScheduler.runCurrent()
            assertEquals(4 * sheets.size, store.requests.size)

            testScheduler.advanceTimeBy(4_000)
            testScheduler.runCurrent()
            assertEquals(5 * sheets.size, store.requests.size, "the backoff is capped")
            assertEquals(Phase.INCOMPLETE, currentPhase(virtualUpkeep))
            assertNull(virtualUpkeep.lastRun.value)
        } finally {
            sessionScope.cancel()
        }
    }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun aScaledTimerShortensTheRetryBackoffButKeepsItsShape() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val sessionScope = CoroutineScope(SupervisorJob() + dispatcher)
        try {
            val virtualUpkeep = newUpkeep(
                scope = sessionScope,
                dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher),
                retryDelay = 1.seconds,
                maxRetryDelay = 4.seconds,
                timerScale = TimerScale.of(0.1),
            )
            val song = song(1)
            val sheets = song.offlineSheetFiles()
            store.failAlways += sheets
            keep(1, song)
            virtualUpkeep.start()
            testScheduler.runCurrent()
            assertEquals(sheets.size, store.requests.size)

            testScheduler.advanceTimeBy(99)
            testScheduler.runCurrent()
            assertEquals(sheets.size, store.requests.size, "not retried before the scaled first delay")
            testScheduler.advanceTimeBy(1)
            testScheduler.runCurrent()
            assertEquals(2 * sheets.size, store.requests.size, "retried at a tenth of the first delay")

            testScheduler.advanceTimeBy(199)
            testScheduler.runCurrent()
            assertEquals(2 * sheets.size, store.requests.size, "the second retry still waits twice as long")
            testScheduler.advanceTimeBy(1)
            testScheduler.runCurrent()
            assertEquals(3 * sheets.size, store.requests.size)
        } finally {
            sessionScope.cancel()
        }
    }

    @Test
    fun anEmptySetlistOrOneOfUnknownSongsHasNothingToDownload() = runBlocking<Unit> {
        keep(1)
        kept.update { it + StoredUpkeep(setlistId = 2, paused = false, songIds = listOf(UNKNOWN_SONG)) }
        upkeep.start()

        awaitPhase(1, Phase.NOTHING_TO_DOWNLOAD)
        val unknown = awaitPhase(2, Phase.NOTHING_TO_DOWNLOAD)
        assertEquals(1, unknown.unknownSongs)
        assertEquals(emptySet(), unknown.missingSongIds)
    }

    @Test
    fun aRestartWithAFailedSheetEarlierInTheOrderWaitsForTheSheetInFlightAndPauseCutsItOff() =
        runBlocking<Unit> {
            val song = song(1)
            val (failing, inFlight) = song.offlineSheetFiles()
            store.failOnce += failing
            store.hold()
            keep(1, song)
            upkeep.start()
            store.awaitRequests(2)
            val waits = upkeep.downloadWaits.value

            refreshes.value++

            awaitWaitAfter(waits)
            assertEquals(1, store.active.get(), "Downloads in flight after the restart")
            kept.update { all -> all.map { it.copy(paused = true) } }
            awaitNoneActive()
            assertEquals(listOf(inFlight), store.cutOff.toList())
            assertEquals(1, store.mostActive.get(), "Most downloads in flight at once")
        }

    @Test
    fun aRestartThatReordersThePlanWaitsForTheSheetInFlightAndTheBackgroundCutsItOff() = runBlocking<Unit> {
        val first = song(1)
        val second = song(2)
        val other = song(3)
        store.hold()
        keep(1, first, second)
        keep(2, other)
        upkeep.start()
        store.awaitRequests(1)
        val inFlight = store.requests.single()
        setEntries(1, second, first)
        val waits = upkeep.downloadWaits.value

        kept.update { all -> all.map { if (it.setlistId == 2L) it.copy(paused = true) else it } }

        awaitWaitAfter(waits)
        assertEquals(1, store.active.get(), "Downloads in flight after the restart")
        foreground.value = false
        awaitNoneActive()
        assertEquals(listOf(inFlight), store.cutOff.toList())
        assertEquals(1, store.mostActive.get(), "Most downloads in flight at once")
    }

    @Test
    fun aStrayCancellationIsLoggedAndTheUpkeepCarriesOn() = runBlocking<Unit> {
        store.cancelNextRead = true
        keep(1, song(1))

        val job = upkeep.start()

        awaitPhase(1, Phase.DOWNLOADED)
        assertTrue(job.isActive)
    }

    private suspend fun currentPhase(upkeep: SetlistUpkeep): Phase =
        (upkeep.status(1).first() as SetlistOfflineStatus.Kept).phase

    private suspend fun awaitWaitAfter(waits: Int) = withTimeout(WAIT) { upkeep.downloadWaits.first { it > waits } }

    private suspend fun awaitNoneActive() = withTimeout(WAIT) {
        while (store.active.get() > 0) kotlinx.coroutines.delay(5)
    }

    /** No catalog change waiting to be applied. */
    // Also in RetainingSheetRetentionTest: the shared :vgls:common:testing doesn't depend on the database API, and this
    // three-line double doesn't warrant making it.
    private object NoPendingChanges : PendingSheetChangeDataSource {
        override suspend fun getAll(): List<PendingSheetChange> = emptyList()

        override suspend fun insert(changes: List<PendingSheetChange>) = Unit

        override suspend fun remove(ids: Collection<Long>) = Unit
    }

    private fun song(id: Long) = Song(
        id = id,
        name = "Song $id",
        filename = "Game - Song $id",
        gameId = 1,
        gameName = "Game",
        game = null,
        hasVocals = false,
        pageCount = 1,
        altPageCount = 0,
        lyricPageCount = 0,
        composers = null,
        playCount = 0,
        isFavorite = false,
        isAvailableOffline = false,
        isAltSelected = false,
        lastModifiedOnServer = 0,
        lastDownloaded = 0,
    ).also { catalog[id] = it }

    private fun keep(setlistId: Long, vararg songs: Song) = kept.update {
        it + StoredUpkeep(setlistId = setlistId, paused = false, songIds = songs.map(Song::id))
    }

    private fun setEntries(setlistId: Long, vararg songs: Song) = kept.update { all ->
        all.map { if (it.setlistId == setlistId) it.copy(songIds = songs.map(Song::id)) else it }
    }

    private suspend fun awaitStatus(setlistId: Long, predicate: (SetlistOfflineStatus) -> Boolean) =
        withTimeout(WAIT) { upkeep.status(setlistId).first(predicate) }

    private suspend fun awaitPhase(setlistId: Long, phase: Phase) =
        awaitStatus(setlistId) { it is SetlistOfflineStatus.Kept && it.phase == phase } as SetlistOfflineStatus.Kept

    /** A store of Sheet names that can be made to hold downloads, throw once, or fail its sweep. */
    private class InMemoryStore : SheetFileStore {
        val present: MutableSet<SheetFile> = ConcurrentHashMap.newKeySet()
        val requests = CopyOnWriteArrayList<SheetFile>()
        val cutOff = CopyOnWriteArrayList<SheetFile>()
        val failOnce: MutableSet<SheetFile> = ConcurrentHashMap.newKeySet()
        val failAlways: MutableSet<SheetFile> = ConcurrentHashMap.newKeySet()

        /** Lets a failing download wait on the gate before throwing, so a spec can observe it in flight. */
        @Volatile var holdFailures = false

        /** Downloads in flight now, and the most there have been at once. */
        val active = AtomicInteger()
        val mostActive = AtomicInteger()

        /** How many times the store has been asked whether a Sheet is readable. */
        val reads = AtomicInteger()

        /** Called at the start of [isReadable], so a spec can hold a check. */
        @Volatile var onReadable: ((SheetFile) -> Unit)? = null

        @Volatile var failNextRead = false

        @Volatile var cancelNextRead = false

        @Volatile var failSweep = false

        @Volatile private var gate: CompletableDeferred<Unit>? = null

        fun hold() {
            gate = CompletableDeferred()
        }

        fun releaseAll() {
            gate?.complete(Unit)
            gate = null
        }

        suspend fun awaitRequests(count: Int) = withTimeout(WAIT) {
            while (requests.size < count) kotlinx.coroutines.delay(5)
        }

        override fun pathOf(file: SheetFile): Path = "/store/${file.fileName}/${file.partApiId}.pdf".toPath()

        override fun fileAt(path: Path): SheetFile? = null

        override fun storedFiles(): List<SheetFile> = emptyList()

        override fun isReadable(file: SheetFile): Boolean {
            reads.incrementAndGet()
            onReadable?.invoke(file)
            check(!failNextRead.also { failNextRead = false }) { "The file went away while it was read." }
            if (cancelNextRead) {
                cancelNextRead = false
                throw CancellationException("A cancellation that is not the upkeep's own.")
            }
            return file in present
        }

        override suspend fun ensure(file: SheetFile): Boolean {
            if (file in present) return false
            download(file)
            return true
        }

        override suspend fun download(file: SheetFile) {
            requests += file
            val shouldFail = failOnce.remove(file) || file in failAlways
            if (shouldFail && !holdFailures) failed(file)
            mostActive.accumulateAndGet(active.incrementAndGet(), ::maxOf)
            try {
                gate?.await()
                if (shouldFail) failed(file)
            } catch (e: CancellationException) {
                cutOff += file
                throw e
            } finally {
                active.decrementAndGet()
            }
            present += file
        }

        private fun failed(file: SheetFile): Nothing = throw IOException("The server failed $file.")

        override fun clearInterruptedDownloads() = check(!failSweep) { "A folder went away during the sweep." }

        override suspend fun delete(file: SheetFile) {
            present -= file
        }

        override suspend fun deleteIf(file: SheetFile, unwanted: suspend () -> Boolean) =
            unwanted().also { if (it) present -= file }

        override suspend fun deleteIfIdle(file: SheetFile, unwanted: suspend () -> Boolean) = deleteIf(file, unwanted)

        override fun deleteAll(fileName: String) {
            present.removeAll { it.fileName == fileName }
        }
    }

    private class FakeUpkeepDataSource(
        private val kept: MutableStateFlow<List<StoredUpkeep>>,
    ) : com.vgleadsheets.database.source.SetlistUpkeepDataSource {
        override fun getKept() = kept

        override suspend fun keep(setlistId: Long, timeMs: Long) = Unit

        override suspend fun setPaused(setlistId: Long, paused: Boolean) = Unit

        override suspend fun release(setlistId: Long) = Unit
    }

    private object AlwaysOnline : NetworkStatusProvider {
        override val status = MutableStateFlow(NetworkStatus.ONLINE)

        override suspend fun checkApiAvailability() = Unit
    }

    private object FixedTime : TimeProvider {
        override fun now() = Instant.fromEpochMilliseconds(0)

        override fun localDateFromString(date: String) = null

        override fun longDateTextFromMillis(timestamp: Long) = null

        override fun longDateTimeText(instant: Instant) = ""
    }

    private companion object {
        val WAIT = 5.seconds
        const val UNKNOWN_SONG = 999L

        /** Long enough for a check the upkeep started to finish. */
        const val SETTLE_MS = 200L
    }
}

/** Retained-Sheet records in memory, keyed as the table is. */
private class InMemoryRecords : RetainedSheetDataSource {
    private val rows = MutableStateFlow<List<RetainedSheet>>(emptyList())

    /** Called after a record is stored, so a spec can hold the download that stored it. */
    @Volatile
    var onRecord: (suspend (RetainedSheet) -> Unit)? = null

    /** Called before a record is stored, so a spec can stage the store before the record's scan runs. */
    @Volatile
    var onBeforeRecord: (suspend (RetainedSheet) -> Unit)? = null

    /** How many times every record has been asked for. */
    val allReads = AtomicInteger()

    override fun getAll() = rows.also { allReads.incrementAndGet() }

    override suspend fun getOne(songId: Long, partApiId: String, isAlternate: Boolean) = rows.value.firstOrNull {
        it.songId == songId && it.partApiId == partApiId && it.isAlternate == isAlternate
    }

    override suspend fun songsNaming(fileName: String, partApiId: String, isAlternate: Boolean) = rows.value
        .filter { it.fileName == fileName && it.partApiId == partApiId && it.isAlternate == isAlternate }
        .mapTo(HashSet()) { it.songId }

    override suspend fun record(sheet: RetainedSheet) {
        onBeforeRecord?.invoke(sheet)
        rows.update { all ->
            all.filterNot {
                it.songId == sheet.songId && it.partApiId == sheet.partApiId && it.isAlternate == sheet.isAlternate
            } + sheet
        }
        onRecord?.invoke(sheet)
    }

    override suspend fun markOutdated(songIds: Collection<Long>, verifiedBefore: Long?) = rows.update { all ->
        all.map {
            if (it.songId in songIds && (verifiedBefore == null || it.verifiedAt < verifiedBefore)) {
                it.copy(outdated = true)
            } else {
                it
            }
        }
    }

    override suspend fun removeOne(songId: Long, partApiId: String, isAlternate: Boolean) = rows.update { all ->
        all.filterNot { it.songId == songId && it.partApiId == partApiId && it.isAlternate == isAlternate }
    }

    override suspend fun remove(songIds: Collection<Long>) = rows.update { all ->
        all.filterNot { it.songId in songIds }
    }
}

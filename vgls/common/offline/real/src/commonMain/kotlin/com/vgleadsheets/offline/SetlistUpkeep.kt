package com.vgleadsheets.offline

import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.SheetFileStore
import com.vgleadsheets.downloader.offlineSheetFiles
import com.vgleadsheets.model.RetainedSheet
import com.vgleadsheets.model.setlist.KeptSetlist
import com.vgleadsheets.offline.SetlistOfflineStatus.Phase
import com.vgleadsheets.repository.SetlistOfflineRepository
import com.vgleadsheets.timers.TimerScale
import com.vgleadsheets.downloader.SheetCopy
import com.vgleadsheets.downloader.SheetRetention
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.sigmabeta.sage.connectivity.NetworkStatusProvider
import net.sigmabeta.sage.connectivity.allowsApiRequests
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.logging.Hatchet
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps the kept Setlists' Sheets in the shared store while the app is open; each app [start]s it
 * once it shows its UI, and it downloads only while that UI is in the [foreground] and the network
 * allows requests.
 *
 * Two loops share one state:
 * - **The planner** turns the kept Setlists into a plan per Setlist (paused, its Sheets, its unknown
 *   Songs), compared by value, so a reorder, a repeat or a write to a Song row that changes no
 *   Sheet is not a change. When the plans change, a catalog refresh completes (it outdates kept
 *   Songs' Sheets) or the connection changes, it checks again which Sheets the store has, current
 *   or only as a retained older copy (see [SheetRetention]). When only the retained Sheets' records
 *   change, it checks again, and starts the worker over only when a Sheet stopped being current (a
 *   refresh outdated it), not when another downloader made one current.
 * - **The worker** downloads, one after another, the Sheets of the un-paused Setlists that are not
 *   current, each once however many Setlists share it; a retained copy stays readable until its
 *   replacement downloads whole. When its inputs change it starts over, but a Sheet already
 *   downloading carries on as long as it is still wanted and downloads are still allowed; otherwise
 *   it is cut off.
 *
 * A failed Sheet is logged and stays named while it is retried; while downloads are still allowed
 * its timer retries back off per Sheet from [retryDelay], doubling up to [maxRetryDelay], and reset
 * when it succeeds. A change in the plan, the connection or the foreground also tries it again at
 * once. Anything else that goes wrong is logged and the loop starts again after [retryDelay], so
 * the upkeep outlives it.
 */
@Suppress("TooManyFunctions")
class SetlistUpkeep(
    private val repository: SetlistOfflineRepository,
    private val store: SheetFileStore,
    private val retention: SheetRetention,
    private val networkStatusProvider: NetworkStatusProvider,
    private val foreground: Flow<Boolean>,
    private val scope: CoroutineScope,
    private val dispatchers: SageDispatchers,
    private val hatchet: Hatchet,
    private val retryDelay: Duration = DEFAULT_RETRY_DELAY,
    private val maxRetryDelay: Duration = DEFAULT_MAX_RETRY_DELAY,
    private val timerScale: TimerScale = TimerScale.Identity,
) : SetlistOfflineKeeper {
    private val state = MutableStateFlow<UpkeepState?>(null)

    private val runs = MutableStateFlow<UpkeepRun?>(null)

    /**
     * The last download pass that settled (finished with no retry pending), for anything waiting
     * for the upkeep to settle.
     */
    val lastRun: StateFlow<UpkeepRun?> = runs

    private val waits = MutableStateFlow(0)

    /**
     * Counts each time the worker starts waiting on a download, including a retry, so a caller can
     * tell that a restarted pass has got as far as its first wait.
     */
    val downloadWaits: StateFlow<Int> = waits

    private val upkeep: Job by lazy { scope.launch(dispatchers.disk) { upkeep() } }

    /** Starts keeping the kept Setlists' Sheets; once per process, later calls do nothing. */
    fun start(): Job = upkeep

    override fun status(setlistId: Long): Flow<SetlistOfflineStatus> = state
        .filterNotNull()
        .map { it.statusOf(setlistId) }
        .distinctUntilChanged()

    override suspend fun keep(setlistId: Long) = repository.keep(setlistId)

    override suspend fun cancel(setlistId: Long) = repository.setPaused(setlistId, paused = true)

    override suspend fun resume(setlistId: Long) = repository.setPaused(setlistId, paused = false)

    /** Stops keeping it offline; no file is deleted, and its Sheets' records stay for if it is kept again. */
    override suspend fun stopKeeping(setlistId: Long) = repository.release(setlistId)

    private suspend fun upkeep() = coroutineScope {
        guarded("clearing interrupted downloads", retry = false) { store.clearInterruptedDownloads() }
        launch { guarded("sweeping orphaned Sheets", retry = false) { retention.sweepOrphans() } }
        val online = networkStatusProvider.status
            .map { it.allowsApiRequests }
            .distinctUntilChanged()
        launch { guarded("checking kept Setlists") { plan(online) } }
        launch { guarded("downloading kept Setlists") { work(online) } }
    }

    private suspend fun plan(online: Flow<Boolean>) {
        val plans = repository.getKept()
            .map { kept -> kept.associate { it.setlistId to it.toPlan() } }
            .distinctUntilChanged()
        val checks = combine(plans, repository.catalogRefreshes, online) { p, refreshes, isOnline ->
            Triple(p, refreshes, isOnline)
        }
        var lastCheck: Triple<Map<Long, Plan>, Int, Boolean>? = null
        var lastRecords: Map<SheetKey, RetainedSheet>? = null
        checks.combine(retention.retained, ::Pair).collectLatest { (check, list) ->
            val (p, _, isOnline) = check
            val records = list.associateBy { SheetKey(it.songId, it.partApiId, it.isAlternate) }
            val counts = check != lastCheck
            // When only the records changed, only the Sheets whose record changed need checking.
            val only = lastRecords?.takeIf { !counts && state.value != null }?.let { previous ->
                (previous.keys + records.keys).filterTo(HashSet()) { previous[it] != records[it] }
            }
            if (only == null || only.isNotEmpty()) strayCancellationFails { scan(p, isOnline, records, counts, only) }
            lastCheck = check
            lastRecords = records
        }
    }

    /**
     * Checks which of the plans' Sheets the store has current and which only as a retained copy:
     * all of them, or [only] those whose Song, part and alternate are in it, keeping what the last
     * check found of the others. A Sheet the worker made current while its check was under way is
     * left for the next pass, which calls keepCurrent and downloads nothing when the copy is
     * current. Only a check that [counts], or that finds a Sheet no longer current, starts the
     * worker over.
     */
    private fun scan(
        plans: Map<Long, Plan>,
        online: Boolean,
        records: Map<SheetKey, RetainedSheet>,
        counts: Boolean,
        only: Set<SheetKey>?,
    ) {
        val required = plans.values.fold(LinkedHashMap<SheetFile, Long>()) { all, plan ->
            all.apply { putAll(plan.files) }
        }
        val checked = if (only == null) required else required.filter { (file, songId) -> file.key(songId) in only }
        val copies = checked.mapValues { (file, songId) -> retention.copyOf(file, records[file.key(songId)]) }
        val found = copies.filterValues { it == SheetCopy.CURRENT }.keys
        // A records-only check that finds a checked Sheet not current can be behind a download that
        // has not landed in the state yet; start the worker over so it checks again.
        val missed = !counts && checked.keys.any { it !in found }
        state.update { current ->
            val unchecked = required.keys - checked.keys
            val present = found + current?.present.orEmpty().intersect(unchecked)
            // A Sheet that stopped being current (its record turned outdated) is work for the worker.
            val lost = current?.present.orEmpty().intersect(required.keys) - present
            val retained = copies.filterValues { it == SheetCopy.RETAINED }.keys +
                current?.retained.orEmpty().intersect(unchecked)
            UpkeepState(
                plans = plans,
                present = present,
                retained = retained - present,
                failed = current?.failed.orEmpty().intersect(required.keys - present),
                online = online,
                scan = (current?.scan ?: 0) + if (counts || lost.isNotEmpty() || missed) 1 else 0,
            )
        }
    }

    private fun SheetFile.key(songId: Long) = SheetKey(songId, partApiId, isAlternate)

    private suspend fun work(online: Flow<Boolean>) = coroutineScope {
        val allowed = combine(online, foreground) { isOnline, shown -> isOnline && shown }.distinctUntilChanged()
        val orders = state.filterNotNull()
            .map { WorkOrder(wanted = it.wanted(), scan = it.scan) }
            .distinctUntilChanged()
        // The one download in flight. It outlives a pass that collectLatest cancels, so each pass
        // settles it before anything else (waits for it if it is still wanted and allowed, cuts it
        // off if not) and only then starts another: at most one runs, and it can always be cut off.
        var inFlight: Pair<SheetFile, Deferred<Boolean>>? = null
        orders.combine(allowed, ::Pair).collectLatest { (order, canDownload) ->
            strayCancellationFails {
                inFlight?.let { (file, job) ->
                    if (job.isActive && canDownload && file in order.wanted) awaitDownload(job) else job.cancelAndJoin()
                    inFlight = null
                }
                var elapsed = Duration.ZERO
                val retries = HashMap<SheetFile, Retry>()
                while (true) {
                    if (canDownload) {
                        // The kept Songs, read once per pass, when it first downloads.
                        var kept: Set<Long>? = null
                        for ((file, songId) in order.wanted) {
                            val dueAt = retries[file]?.dueAt
                            val ready = file !in state.value?.present.orEmpty() &&
                                (dueAt == null || dueAt <= elapsed)
                            if (ready) {
                                val keptNow = kept ?: retention.keptSongIds().also { kept = it }
                                val job = async(start = CoroutineStart.UNDISPATCHED) {
                                    fetch(file, songId, keptNow, order.scan)
                                }
                                inFlight = file to job
                                val fetched = awaitDownload(job)
                                inFlight = null
                                if (fetched) {
                                    retries.remove(file)
                                } else {
                                    val backoff = retries[file]
                                        ?.let { (it.backoff * 2).coerceAtMost(maxRetryDelay) }
                                        ?: retryDelay.coerceAtMost(maxRetryDelay)
                                    retries[file] = Retry(backoff, elapsed + backoff)
                                }
                            }
                        }
                    }
                    val current = state.value
                    val failed = current != null &&
                        order.wanted.keys.any { it in current.failed && it !in current.present }
                    if (!canDownload || !failed) {
                        if (current == null || current.scan <= order.scan) {
                            runs.update { UpkeepRun((it?.number ?: 0) + 1, canDownload, order.wanted.size) }
                        }
                        break
                    }
                    // The backoff counts in unscaled time; only the real wait is scaled.
                    val wait = nextRetryWait(order, current, retries, elapsed).takeIf { it.isPositive() } ?: retryDelay
                    delay(timerScale.scale(wait))
                    elapsed += wait
                }
            }
        }
    }

    /** How long until the soonest failed Sheet may be retried again, or zero if none is scheduled. */
    private fun nextRetryWait(
        order: WorkOrder,
        current: UpkeepState,
        retries: Map<SheetFile, Retry>,
        elapsed: Duration,
    ): Duration {
        val dueAt = order.wanted.keys
            .filter { it in current.failed && it !in current.present }
            .mapNotNull { retries[it]?.dueAt }
            .minOrNull() ?: return Duration.ZERO
        return (dueAt - elapsed).coerceAtLeast(Duration.ZERO)
    }

    private suspend fun awaitDownload(job: Deferred<Boolean>): Boolean {
        waits.update { it + 1 }
        return job.await()
    }

    /**
     * collectLatest takes any cancellation from its block for its own and quietly drops the pass, so
     * one not aimed at the upkeep is turned into a failure that [guarded] logs and retries.
     */
    private suspend fun strayCancellationFails(block: suspend () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
            throw IllegalStateException("Cancelled while still running: ${e.message}", e)
        }
    }

    /**
     * Downloads [songId]'s [file] if it is not current, recording it if [kept] names the Song. A
     * failure, even a cancellation not aimed at this download, is logged, and leaves any retained
     * copy as it was. If a newer scan ran while it finished, its decision is left alone: the next
     * pass calls keepCurrent, which downloads nothing when the copy is current.
     */
    @Suppress("TooGenericExceptionCaught") // a failed Sheet must not stop the others
    private suspend fun fetch(file: SheetFile, songId: Long, kept: Set<Long>, scan: Int): Boolean {
        val fetched = try {
            retention.keepCurrent(songId, file, kept)
            true
        } catch (e: Exception) {
            if (e is CancellationException) currentCoroutineContext().ensureActive()
            hatchet.w("Couldn't keep $file offline: ${e.message}")
            false
        }
        state.update { current ->
            current?.let {
                when {
                    !fetched -> it.copy(failed = it.failed + file)

                    it.scan == scan -> it.copy(
                        present = it.present + file,
                        retained = it.retained - file,
                        failed = it.failed - file,
                    )

                    else -> it
                }
            }
        }
        return fetched
    }

    /**
     * Runs [block], logging anything it throws; unless told not to, starts it again after a pause.
     * Only the upkeep's own cancellation ends it: a cancellation thrown while the upkeep is still
     * active is a failure like any other.
     */
    @Suppress("TooGenericExceptionCaught") // the upkeep must outlive any failure
    private suspend fun guarded(what: String, retry: Boolean = true, block: suspend () -> Unit) {
        while (true) {
            try {
                block()
                return
            } catch (e: Exception) {
                if (e is CancellationException) currentCoroutineContext().ensureActive()
                hatchet.e("Setlist upkeep failed while $what: ${e.message}")
                if (!retry) return
                delay(timerScale.scale(retryDelay))
            }
        }
    }

    private fun KeptSetlist.toPlan() = Plan(
        paused = paused,
        files = songs.fold(LinkedHashMap()) { all, song ->
            all.apply { song.offlineSheetFiles().forEach { put(it, song.id) } }
        },
        unknownSongs = unknownSongIds.size,
    )

    /** A Sheet as its record names it: its Song, part and alternate. */
    private data class SheetKey(val songId: Long, val partApiId: String, val isAlternate: Boolean)

    /** What a kept Setlist asks of the store, each Sheet with its Song's id; equal plans ask the same. */
    private data class Plan(
        val paused: Boolean,
        val files: Map<SheetFile, Long>,
        val unknownSongs: Int,
    )

    /** What the worker downloads: the [wanted] Sheets (with their Songs' ids), as found by the planner's [scan]. */
    private data class WorkOrder(val wanted: Map<SheetFile, Long>, val scan: Int)

    /** A failed Sheet's current retry [backoff], and when (on the worker's elapsed clock) it is due. */
    private data class Retry(val backoff: Duration, val dueAt: Duration)

    /**
     * What the store has of the plans' Sheets: [present] current, [retained] only as an older
     * readable copy, and the downloads that [failed] and have not succeeded since, so their Songs
     * are named until they recover.
     */
    private data class UpkeepState(
        val plans: Map<Long, Plan>,
        val present: Set<SheetFile>,
        val retained: Set<SheetFile>,
        val failed: Set<SheetFile>,
        val online: Boolean,
        val scan: Int,
    ) {
        fun wanted(): Map<SheetFile, Long> = plans.values
            .filterNot { it.paused }
            .fold(LinkedHashMap()) { all, plan -> all.apply { putAll(plan.files) } }

        fun statusOf(setlistId: Long): SetlistOfflineStatus {
            val plan = plans[setlistId] ?: return SetlistOfflineStatus.NotKept
            // A retained copy is readable, so the Sheet counts as there; its update is pending.
            val missing = plan.files.keys.filterNot { it in present || it in retained }
            val phase = when {
                plan.files.isEmpty() -> Phase.NOTHING_TO_DOWNLOAD
                missing.isEmpty() -> Phase.DOWNLOADED
                plan.paused -> Phase.PAUSED
                !online -> Phase.WAITING_FOR_CONNECTION
                missing.all { it in failed } -> Phase.INCOMPLETE
                else -> Phase.DOWNLOADING
            }
            return SetlistOfflineStatus.Kept(
                phase = phase,
                paused = plan.paused,
                downloaded = plan.files.size - missing.size,
                required = plan.files.size,
                unknownSongs = plan.unknownSongs,
                updatePending = plan.files.keys.count { it in retained },
                missingSongIds = missing.mapTo(LinkedHashSet()) { plan.files.getValue(it) },
            )
        }
    }

    private companion object {
        val DEFAULT_RETRY_DELAY = 5.seconds
        val DEFAULT_MAX_RETRY_DELAY = 60.seconds
    }
}

/**
 * A download pass that settled (no retry pending): its [number] (counting up from 1), whether it
 * [canDownload] (online and in the foreground), and how many Sheets the un-paused kept Setlists
 * [wanted].
 */
data class UpkeepRun(val number: Int, val canDownload: Boolean, val wanted: Int)

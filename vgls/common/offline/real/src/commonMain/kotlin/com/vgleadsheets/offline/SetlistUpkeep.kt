package com.vgleadsheets.offline

import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.SheetFileStore
import com.vgleadsheets.downloader.offlineSheetFiles
import com.vgleadsheets.model.setlist.KeptSetlist
import com.vgleadsheets.offline.SetlistOfflineStatus.Phase
import com.vgleadsheets.repository.SetlistOfflineRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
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
 *   Sheet is not a change. When the plans change, a catalog refresh completes (it deletes changed
 *   Songs' Sheets) or the connection changes, it checks again which Sheets the store has.
 * - **The worker** downloads, one after another, the missing Sheets of the un-paused Setlists, each
 *   once however many Setlists share it. When its inputs change it starts over, but a Sheet already
 *   downloading carries on as long as it is still wanted and downloads are still allowed; otherwise
 *   it is cut off.
 *
 * A failed Sheet is logged and tried again when something changes. Anything else that goes wrong is
 * logged and the loop starts again after [retryDelay], so the upkeep outlives it.
 */
@Suppress("TooManyFunctions")
class SetlistUpkeep(
    private val repository: SetlistOfflineRepository,
    private val store: SheetFileStore,
    private val networkStatusProvider: NetworkStatusProvider,
    private val foreground: Flow<Boolean>,
    private val scope: CoroutineScope,
    private val dispatchers: SageDispatchers,
    private val hatchet: Hatchet,
    private val retryDelay: Duration = DEFAULT_RETRY_DELAY,
) : SetlistOfflineKeeper {
    private val state = MutableStateFlow<UpkeepState?>(null)

    private val runs = MutableStateFlow<UpkeepRun?>(null)

    /** The last download pass that finished, for anything waiting for the upkeep to settle. */
    val lastRun: StateFlow<UpkeepRun?> = runs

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

    override suspend fun stopKeeping(setlistId: Long) = repository.release(setlistId)

    private suspend fun upkeep() = coroutineScope {
        guarded("clearing interrupted downloads", retry = false) { store.clearInterruptedDownloads() }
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
        combine(plans, repository.catalogRefreshes, online) { p, _, isOnline -> p to isOnline }
            .collectLatest { (p, isOnline) -> scan(p, isOnline) }
    }

    /** Checks which of the plans' Sheets the store has, keeping those the worker adds meanwhile. */
    private fun scan(plans: Map<Long, Plan>, online: Boolean) {
        val before = state.value?.present.orEmpty()
        val required = plans.values.flatMapTo(LinkedHashSet()) { it.files }
        val found = required.filterTo(HashSet(), store::isReadable)
        state.update { current ->
            val addedMeanwhile = current?.present.orEmpty() - before
            UpkeepState(
                plans = plans,
                present = found + addedMeanwhile.intersect(required),
                failed = current?.failed.orEmpty().intersect(required),
                online = online,
                scan = (current?.scan ?: 0) + 1,
            )
        }
    }

    private suspend fun work(online: Flow<Boolean>) = coroutineScope {
        val allowed = combine(online, foreground) { isOnline, shown -> isOnline && shown }.distinctUntilChanged()
        val orders = state.filterNotNull()
            .map { WorkOrder(wanted = it.wanted(), scan = it.scan) }
            .distinctUntilChanged()
        var inFlight: Pair<SheetFile, Deferred<Unit>>? = null
        orders.combine(allowed, ::Pair).collectLatest { (order, canDownload) ->
            inFlight?.let { (file, job) ->
                if (!canDownload || file !in order.wanted) job.cancelAndJoin()
            }
            if (canDownload) {
                state.update { it?.copy(failed = emptySet()) }
                for (file in order.wanted) {
                    if (file in state.value?.present.orEmpty()) continue
                    val carriedOn = inFlight?.takeIf { (inFlightFile, job) -> inFlightFile == file && job.isActive }
                    val job = carriedOn?.second ?: async { fetch(file) }.also { inFlight = file to it }
                    job.await()
                }
            }
            runs.update { UpkeepRun((it?.number ?: 0) + 1, canDownload, order.wanted.size) }
        }
    }

    @Suppress("TooGenericExceptionCaught") // a failed Sheet must not stop the others; cancellation is rethrown
    private suspend fun fetch(file: SheetFile) {
        val fetched = try {
            store.ensure(file)
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            hatchet.w("Couldn't keep $file offline: ${e.message}")
            false
        }
        state.update { current ->
            current?.let {
                if (fetched) it.copy(present = it.present + file) else it.copy(failed = it.failed + file)
            }
        }
    }

    /** Runs [block], logging anything it throws; unless told not to, starts it again after a pause. */
    @Suppress("TooGenericExceptionCaught") // the upkeep must outlive any failure; cancellation is rethrown
    private suspend fun guarded(what: String, retry: Boolean = true, block: suspend () -> Unit) {
        while (true) {
            try {
                block()
                return
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                hatchet.e("Setlist upkeep failed while $what: ${e.message}")
                if (!retry) return
                delay(retryDelay)
            }
        }
    }

    private fun KeptSetlist.toPlan() = Plan(
        paused = paused,
        files = songs.flatMapTo(LinkedHashSet()) { it.offlineSheetFiles() },
        unknownSongs = unknownSongIds.size,
    )

    /** What a kept Setlist asks of the store; equal plans ask the same. */
    private data class Plan(
        val paused: Boolean,
        val files: Set<SheetFile>,
        val unknownSongs: Int,
    )

    /** What the worker downloads: the [wanted] Sheets, as found by the planner's [scan]. */
    private data class WorkOrder(val wanted: Set<SheetFile>, val scan: Int)

    private data class UpkeepState(
        val plans: Map<Long, Plan>,
        val present: Set<SheetFile>,
        val failed: Set<SheetFile>,
        val online: Boolean,
        val scan: Int,
    ) {
        fun wanted(): Set<SheetFile> = plans.values
            .filterNot { it.paused }
            .flatMapTo(LinkedHashSet()) { it.files }

        fun statusOf(setlistId: Long): SetlistOfflineStatus {
            val plan = plans[setlistId] ?: return SetlistOfflineStatus.NotKept
            val missing = plan.files.filterNot { it in present }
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
            )
        }
    }

    private companion object {
        val DEFAULT_RETRY_DELAY = 5.seconds
    }
}

/**
 * A download pass that finished: its [number] (counting up from 1), whether it [canDownload] (online
 * and in the foreground), and how many Sheets the un-paused kept Setlists [wanted].
 */
data class UpkeepRun(val number: Int, val canDownload: Boolean, val wanted: Int)

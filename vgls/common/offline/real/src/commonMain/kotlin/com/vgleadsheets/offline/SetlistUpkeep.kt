package com.vgleadsheets.offline

import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.SheetFileStore
import com.vgleadsheets.downloader.offlineSheetFiles
import com.vgleadsheets.model.setlist.KeptSetlist
import com.vgleadsheets.offline.SetlistOfflineStatus.Phase
import com.vgleadsheets.repository.SetlistOfflineRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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

/**
 * Keeps the kept Setlists' Sheets in the shared store while the app process lives; both apps
 * [start] it with the process. Nothing runs while the app is closed.
 *
 * It follows the kept Setlists (with their Songs resolved, so a catalog refresh counts) and whether
 * the network allows requests. Each change that alters the required set, or the connection, starts a
 * new run and cancels the one before it (`collectLatest`), so only one run downloads at a time and a
 * cancelled download is cut off mid-file. A run checks which Sheets the store already has, then,
 * when online, downloads the missing ones that an un-paused Setlist needs, one after another. The
 * required set is the union over those Setlists of every part and alternate of every known Song, as
 * [SheetFile]s, so repeats and overlapping Setlists share files and nothing downloads twice.
 *
 * A failed download is logged and left for the next run: after an edit, a refresh or a reconnect.
 */
class SetlistUpkeep(
    private val repository: SetlistOfflineRepository,
    private val store: SheetFileStore,
    private val networkStatusProvider: NetworkStatusProvider,
    private val scope: CoroutineScope,
    private val dispatchers: SageDispatchers,
    private val hatchet: Hatchet,
) : SetlistOfflineKeeper {
    private val state = MutableStateFlow<UpkeepState?>(null)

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

    private suspend fun upkeep() {
        store.clearInterruptedDownloads()
        val online = networkStatusProvider.status
            .map { it.allowsApiRequests }
            .distinctUntilChanged()
        repository.getKept()
            .combine(online, ::Pair)
            .collectLatest { (kept, isOnline) -> run(kept, isOnline) }
    }

    private suspend fun run(kept: List<KeptSetlist>, online: Boolean) {
        val plans = kept.associate { it.setlistId to it.toPlan() }
        val required = plans.values.flatMapTo(LinkedHashSet()) { it.files }
        val present = required.filterTo(HashSet(), store::isReadable)
        state.value = UpkeepState(plans, present, failed = emptySet(), online = online)
        if (!online) return

        val wanted = plans.values
            .filterNot { it.paused }
            .flatMapTo(LinkedHashSet()) { it.files }
            .filterNot { it in present }
        wanted.forEach { file -> fetch(file) }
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

    private fun KeptSetlist.toPlan() = Plan(
        paused = paused,
        files = songs.flatMapTo(LinkedHashSet()) { it.offlineSheetFiles() },
        unknownSongs = unknownSongIds.size,
    )

    private class Plan(
        val paused: Boolean,
        val files: Set<SheetFile>,
        val unknownSongs: Int,
    )

    private data class UpkeepState(
        val plans: Map<Long, Plan>,
        val present: Set<SheetFile>,
        val failed: Set<SheetFile>,
        val online: Boolean,
    ) {
        fun statusOf(setlistId: Long): SetlistOfflineStatus {
            val plan = plans[setlistId] ?: return SetlistOfflineStatus.NotKept
            val missing = plan.files.filterNot { it in present }
            val phase = when {
                plan.paused -> Phase.PAUSED
                missing.isEmpty() -> Phase.DOWNLOADED
                !online -> Phase.WAITING_FOR_CONNECTION
                missing.all { it in failed } -> Phase.INCOMPLETE
                else -> Phase.DOWNLOADING
            }
            return SetlistOfflineStatus.Kept(
                phase = phase,
                downloaded = plan.files.size - missing.size,
                required = plan.files.size,
                unknownSongs = plan.unknownSongs,
            )
        }
    }
}

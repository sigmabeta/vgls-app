package com.vgleadsheets.offline.di

import com.vgleadsheets.downloader.SheetFetcher
import com.vgleadsheets.downloader.SheetFileStore
import com.vgleadsheets.downloader.SheetRetention
import com.vgleadsheets.downloader.StorageDirectoryProvider
import com.vgleadsheets.downloader.VerifiedSheetFileStore
import com.vgleadsheets.offline.AppForegroundSignal
import com.vgleadsheets.offline.OfflineDownloader
import com.vgleadsheets.offline.SetlistOfflineKeeper
import com.vgleadsheets.offline.SetlistUpkeep
import com.vgleadsheets.repository.OfflineRepository
import com.vgleadsheets.repository.SetlistOfflineRepository
import com.vgleadsheets.repository.UpdateManager
import com.vgleadsheets.timers.TimerScale
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import net.sigmabeta.sage.connectivity.NetworkStatusProvider
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.time.TimeProvider
import okio.FileSystem

/**
 * The offline wiring every app graph shares, and the UI specs' graph with it: the Offline marks'
 * downloader, the verified Sheet store, and the kept Setlists' upkeep. A graph supplies only its
 * platform's [AppForegroundSignal], a [StorageDirectoryProvider], and the [SheetFetcher] (see
 * [SheetFetcherBindings]).
 */
@BindingContainer
@ContributesTo(AppScope::class)
object OfflineBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun provideOfflineDownloader(
        offlineRepository: OfflineRepository,
        sheetRetention: SheetRetention,
        threeTenTime: TimeProvider,
        hatchet: Hatchet,
        updateManager: UpdateManager,
    ): OfflineDownloader = OfflineDownloader(
        offlineRepo = offlineRepository,
        sheetRetention = sheetRetention,
        threeTenTime = threeTenTime,
        hatchet = hatchet,
        refreshCatalog = updateManager::refreshAndAwait,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetFileStore(
        storageDirectoryProvider: StorageDirectoryProvider,
        fetcher: SheetFetcher,
        dispatchers: SageDispatchers,
    ): SheetFileStore = VerifiedSheetFileStore(
        FileSystem.SYSTEM,
        storageDirectoryProvider,
        fetcher,
        confined = dispatchers.disk.limitedParallelism(1),
    )

    @Provides
    @SingleIn(AppScope::class)
    @Suppress("LongParameterList")
    fun provideSetlistUpkeep(
        repository: SetlistOfflineRepository,
        store: SheetFileStore,
        retention: SheetRetention,
        networkStatusProvider: NetworkStatusProvider,
        coroutineScope: CoroutineScope,
        dispatchers: SageDispatchers,
        hatchet: Hatchet,
        foreground: AppForegroundSignal,
        timerScale: TimerScale,
    ): SetlistUpkeep = SetlistUpkeep(
        repository = repository,
        store = store,
        retention = retention,
        networkStatusProvider = networkStatusProvider,
        foreground = foreground.isForeground,
        scope = coroutineScope,
        dispatchers = dispatchers,
        hatchet = hatchet,
        timerScale = timerScale,
    )

    @Provides
    fun provideSetlistOfflineKeeper(upkeep: SetlistUpkeep): SetlistOfflineKeeper = upkeep
}

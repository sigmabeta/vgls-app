package com.vgleadsheets.jvm.di

import com.vgleadsheets.downloader.FakeSheetDownloader
import com.vgleadsheets.downloader.NetworkSheetFetcher
import com.vgleadsheets.downloader.RealSheetDownloader
import com.vgleadsheets.downloader.SheetDownloader
import com.vgleadsheets.downloader.SheetFetcher
import com.vgleadsheets.downloader.SheetFileStore
import com.vgleadsheets.downloader.StorageDirectoryProvider
import com.vgleadsheets.downloader.VerifiedSheetFileStore
import com.vgleadsheets.jvm.JvmOfflineWorkScheduler
import com.vgleadsheets.network.SheetDownloadApi
import com.vgleadsheets.offline.OfflineDownloader
import com.vgleadsheets.offline.OfflineWorkScheduler
import com.vgleadsheets.offline.SetlistOfflineKeeper
import com.vgleadsheets.offline.SetlistUpkeep
import com.vgleadsheets.repository.OfflineRepository
import com.vgleadsheets.repository.SetlistOfflineRepository
import com.vgleadsheets.repository.SheetRetention
import com.vgleadsheets.repository.UpdateManager
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.flowOf
import net.sigmabeta.sage.connectivity.NetworkStatusProvider
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.perf.NoopBackend
import net.sigmabeta.sage.perf.PerfBackend
import net.sigmabeta.sage.perf.PerfMeasurer
import net.sigmabeta.sage.perf.PerfMeasurerImpl
import net.sigmabeta.sage.time.TimeProvider
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.File

/**
 * Desktop mirror of the android app's data/offline/perf bindings — everything that's
 * platform-agnostic (or has a trivial desktop analog). The android app spreads these across
 * OfflineModule / DownloaderModule / PerfModule / ActivityScopedBindingsModule; they're gathered
 * here. The Home sections come from the home feature's own container. Image/Coil bindings are
 * intentionally omitted (see JvmNetworkModule).
 */
@BindingContainer
@ContributesTo(AppScope::class)
object JvmDataModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetDownloader(
        @Named("VglsPdfUrl") baseUrl: String?,
        fakeSheetDownloader: FakeSheetDownloader,
        realSheetDownloader: RealSheetDownloader,
    ): SheetDownloader = if (baseUrl != null) {
        realSheetDownloader
    } else {
        fakeSheetDownloader
    }

    @Provides
    @SingleIn(AppScope::class)
    fun provideStorageDirProvider(
        @Named("workDir") workDir: File,
    ): StorageDirectoryProvider = object : StorageDirectoryProvider {
        override fun getStorageDirectory() = File(workDir, "files").apply { mkdirs() }.toOkioPath()
    }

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
    fun provideSheetFetcher(sheetDownloadApi: SheetDownloadApi): SheetFetcher = NetworkSheetFetcher(sheetDownloadApi)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetFileStore(
        storageDirectoryProvider: StorageDirectoryProvider,
        fetcher: SheetFetcher,
    ): SheetFileStore = VerifiedSheetFileStore(FileSystem.SYSTEM, storageDirectoryProvider, fetcher)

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
    ): SetlistUpkeep = SetlistUpkeep(
        repository = repository,
        store = store,
        retention = retention,
        networkStatusProvider = networkStatusProvider,
        foreground = flowOf(true),
        scope = coroutineScope,
        dispatchers = dispatchers,
        hatchet = hatchet,
    )

    @Provides
    fun provideSetlistOfflineKeeper(upkeep: SetlistUpkeep): SetlistOfflineKeeper = upkeep

    @Provides
    @SingleIn(AppScope::class)
    fun providePerfBackend(): PerfBackend = NoopBackend()

    @Provides
    @SingleIn(AppScope::class)
    fun providePerfMeasurer(
        backend: PerfBackend,
        dispatchers: SageDispatchers,
    ): PerfMeasurer = PerfMeasurerImpl(backend, dispatchers)

    @Provides
    @SingleIn(AppScope::class)
    fun provideOfflineWorkScheduler(): OfflineWorkScheduler = JvmOfflineWorkScheduler()
}

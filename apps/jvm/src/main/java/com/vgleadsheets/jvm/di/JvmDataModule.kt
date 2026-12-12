package com.vgleadsheets.jvm.di

import com.vgleadsheets.downloader.FakeSheetDownloader
import com.vgleadsheets.downloader.RealSheetDownloader
import com.vgleadsheets.downloader.SheetDownloader
import com.vgleadsheets.downloader.StorageDirectoryProvider
import com.vgleadsheets.jvm.JvmOfflineWorkScheduler
import com.vgleadsheets.offline.AlwaysInForeground
import com.vgleadsheets.offline.AppForegroundSignal
import com.vgleadsheets.offline.OfflineWorkScheduler
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.perf.NoopBackend
import net.sigmabeta.sage.perf.PerfBackend
import net.sigmabeta.sage.perf.PerfMeasurer
import net.sigmabeta.sage.perf.PerfMeasurerImpl
import okio.Path.Companion.toOkioPath
import java.io.File

/**
 * Desktop mirror of the android app's data/offline/perf bindings — everything that's
 * platform-agnostic (or has a trivial desktop analog). The android app spreads these across
 * DownloaderModule / PerfModule / ActivityScopedBindingsModule; they're gathered here. The offline
 * wiring both apps share (the Sheet store, the Offline downloader, the Setlist upkeep) is
 * `:vgls:common:offline:di`'s, and the Home sections come from the home feature's own container.
 * Image/Coil bindings are intentionally omitted (see JvmNetworkModule).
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

    /** The desktop app is on screen whenever it runs, so the Setlist upkeep may always download. */
    @Provides
    fun provideAppForegroundSignal(): AppForegroundSignal = AlwaysInForeground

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

package com.vgleadsheets.uitest.harness

import coil3.ImageLoader
import coil3.PlatformContext
import com.vgleadsheets.appcomm.ActionDeserializer
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.downloader.FakeSheetDownloader
import com.vgleadsheets.downloader.SheetDownloader
import com.vgleadsheets.downloader.SheetFileStore
import com.vgleadsheets.downloader.StorageDirectoryProvider
import com.vgleadsheets.environment.Environment
import com.vgleadsheets.network.DisabledVgmMetadataApi
import com.vgleadsheets.network.FakeModelGenerator
import com.vgleadsheets.network.FakeSheetDownloadApi
import com.vgleadsheets.network.FakeVglsApi
import com.vgleadsheets.network.SheetDownloadApi
import com.vgleadsheets.network.VglsApi
import com.vgleadsheets.network.VgmMetadataApi
import com.vgleadsheets.notif.NotifManager
import com.vgleadsheets.notif.createNotifManager
import com.vgleadsheets.offline.AlwaysInForeground
import com.vgleadsheets.offline.AppForegroundSignal
import com.vgleadsheets.offline.OfflineWorkScheduler
import com.vgleadsheets.offline.SetlistUpkeep
import com.vgleadsheets.remaster.home.ArrivalHomeSectionOrder
import com.vgleadsheets.remaster.home.HomeModuleBindings
import com.vgleadsheets.remaster.home.HomeModuleProvider
import com.vgleadsheets.remaster.home.HomeSectionOrder
import com.vgleadsheets.remaster.home.modules.MostPlaysComposerModule
import com.vgleadsheets.remaster.home.modules.MostPlaysGamesModule
import com.vgleadsheets.remaster.home.modules.MostPlaysSongsModule
import com.vgleadsheets.remaster.home.modules.MostPlaysTagValuesModule
import com.vgleadsheets.remaster.home.modules.MostSongsComposersModule
import com.vgleadsheets.remaster.home.modules.MostSongsGamesModule
import com.vgleadsheets.remaster.home.modules.NeverPlayedSongModule
import com.vgleadsheets.remaster.home.modules.NotifModule
import com.vgleadsheets.remaster.home.modules.RecentSongsModule
import com.vgleadsheets.remaster.home.modules.RngModule
import com.vgleadsheets.remaster.home.RandomProvider
import com.vgleadsheets.remaster.home.SystemRandomProvider
import com.vgleadsheets.remaster.home.startedIn
import com.vgleadsheets.downloader.SheetRetention
import com.vgleadsheets.repository.ComposerRepository
import com.vgleadsheets.repository.SetlistRepository
import com.vgleadsheets.repository.SongRepository
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.repository.UpdateManager
import com.vgleadsheets.repository.DbUpdater
import com.vgleadsheets.settings.display.SheetColorManager
import com.vgleadsheets.settings.display.SheetScrollManager
import com.vgleadsheets.settings.display.vglsGeneralSettingsManager
import com.vgleadsheets.settings.part.SelectedPartManager
import com.vgleadsheets.strings.loadVglsStrings
import com.vgleadsheets.telemetry.di.VglsTelemetryPlatform
import com.vgleadsheets.timers.TimerScale
import com.vgleadsheets.urlinfo.UrlInfoProvider
import com.vgleadsheets.versions.AppVersionManager
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.createGraphFactory
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import net.sigmabeta.sage.analytics.Analytics
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.connectivity.NetworkStatusProvider
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.coroutines.appCoroutineScope
import net.sigmabeta.sage.coroutines.bindings.JvmDispatcherBindings
import net.sigmabeta.sage.debug.ListItemOverlayProvider
import net.sigmabeta.sage.debug.RenderOverlayProvider
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.events.EventDispatcherReal
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.logging.BasicHatchet
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.perf.NoopBackend
import net.sigmabeta.sage.perf.PerfBackend
import net.sigmabeta.sage.perf.PerfMeasurer
import net.sigmabeta.sage.perf.PerfMeasurerImpl
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.settings.environment.EnvironmentManager
import net.sigmabeta.sage.storage.common.Storage
import net.sigmabeta.sage.telemetry.ScreenViewRecorder
import net.sigmabeta.sage.telemetry.StoredTelemetryConsentBindings
import net.sigmabeta.sage.telemetry.TelemetryBindings
import net.sigmabeta.sage.telemetry.TelemetryConsent
import net.sigmabeta.sage.telemetry.TelemetryDevice
import net.sigmabeta.sage.telemetry.TelemetryEndpoint
import net.sigmabeta.sage.telemetry.TelemetryPlatform
import net.sigmabeta.sage.telemetry.TelemetryReporter
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.time.JavaTimeProvider
import net.sigmabeta.sage.time.TimeProvider
import net.sigmabeta.sage.ui.MapStringProvider
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.viewmodel.factory.ViewModelFactoryBindings
import okio.Path.Companion.toOkioPath
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import java.io.File
import java.nio.file.Files
import java.util.Random

/**
 * The Metro graph the UI specs host the real shell over. It holds what the apps' own graphs hold, with
 * fakes where those would reach outside the test: [FakeVglsApi] over the seeded [FakeModelGenerator] for
 * the catalogue, fake sheet downloads, an in-memory [Storage], a network the specs can switch off
 * ([ControllableNetworkStatusProvider]), a PDF server they can hold and fail ([ControllableSheetFetcher]), and an
 * [ImageLoader] that draws a flat colour for every request, and a [FlatColourSheetDecoderSource] that opens every
 * Sheet as flat-colour Pages. The databases are the platform's own
 * (`TestDatabases`, one per test tree), in memory.
 *
 * Telemetry runs over an in-memory queue and sends nothing, unless a spec asks for a mock collector.
 *
 * Every `@ContributesIntoMap` ViewModel and `@ContributesTo` module on the test classpath aggregates
 * into it, as into the apps' graphs. One graph per test, so nothing a test does reaches the next.
 */
@SingleIn(AppScope::class)
@DependencyGraph(
    AppScope::class,
    bindingContainers = [
        JvmDispatcherBindings::class,
        ViewModelFactoryBindings::class,
        TelemetryBindings::class,
        StoredTelemetryConsentBindings::class,
    ],
    // Replaced by provideHomeModuleProvider below, which adds a section the specs can hold back.
    excludes = [HomeModuleBindings::class],
)
@Suppress("TooManyFunctions", "LongParameterList")
interface TestAppGraph : ViewModelGraph {
    val hatchet: Hatchet
    val stringProvider: StringProvider
    val listItemOverlayProvider: ListItemOverlayProvider
    val imageLoader: ImageLoader
    val sheetDecoderSource: FlatColourSheetDecoderSource

    // What the viewer spec reads and sets directly: the catalogue, the selected part and the event bus.
    val songRepository: SongRepository
    val composerRepository: ComposerRepository
    val setlistRepository: SetlistRepository
    val songHistoryRepository: SongHistoryRepository
    val songDataSource: SongDataSource
    val vglsApi: VglsApi
    val selectedPartManager: SelectedPartManager
    val urlInfoProvider: UrlInfoProvider
    val sheetColorManager: SheetColorManager
    val eventDispatcher: EventDispatcher

    /** The same bus, which can hold off hiding the app bars while a spec reads them. */
    val chromeHold: ChromeHoldingEventDispatcher

    // What the Download Setlist specs also control (Setlists come from `setlistRepository` above):
    // the network, the PDF server, and the store a spec can fill without keeping a Setlist.
    val network: ControllableNetworkStatusProvider
    val sheetServer: ControllableSheetFetcher
    val sheetFileStore: SheetFileStore

    /** The kept Sheets' records, which say whether a Song's Sheets are outdated. */
    val sheetRetention: SheetRetention

    /** Keeps the kept Setlists offline; `runVglsUiTest` starts it, as each app does once its UI is up. */
    val setlistUpkeep: SetlistUpkeep

    /** The catalog refresh, which outdates kept Songs' Sheets and deletes the others' when it changes them. */
    val dbUpdater: DbUpdater

    /** The notifications Home shows above its sections. */
    val notifManager: NotifManager

    /** Home's sections: the apps' own, and a section a spec can hold back. */
    val homeModuleProvider: HomeModuleProvider
    val heldHomeSection: HeldHomeSection

    /** What the shell and the Telemetry spec read; nothing starts the reporter unless a spec does. */
    val screenViewRecorder: ScreenViewRecorder
    val telemetryReporter: TelemetryReporter
    val telemetryConsent: TelemetryConsent

    /** The app-lifetime scope; cancelled when the test ends, so no work outlives its test. */
    val coroutineScope: CoroutineScope

    /** Scales the app's real-time UI timers from the harness switch; 1.0 unless a run sets one. */
    val timerScale: TimerScale

    @Provides
    @SingleIn(AppScope::class)
    fun provideCoroutineScope(dispatchers: SageDispatchers): CoroutineScope = appCoroutineScope(dispatchers)

    @Provides
    @SingleIn(AppScope::class)
    fun provideHatchet(): Hatchet = BasicHatchet()

    @Provides
    @SingleIn(AppScope::class)
    fun provideStorage(): Storage = FakeStorage()

    @Provides
    @SingleIn(AppScope::class)
    fun provideStringProvider(): StringProvider = runBlocking { MapStringProvider(loadVglsStrings()) }

    @Provides
    @SingleIn(AppScope::class)
    fun provideAppInfo(): AppInfo = AppInfo(
        isDebug = true,
        versionName = "1.2.3",
        versionCode = 1,
        buildTimeMs = 0L,
        buildBranch = "uitest",
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideTime(): TimeProvider = JavaTimeProvider()

    @Provides
    @SingleIn(AppScope::class)
    fun provideHomeRandomProvider(): RandomProvider = SystemRandomProvider()

    @Provides
    @SingleIn(AppScope::class)
    fun provideHomeSectionOrder(): HomeSectionOrder = ArrivalHomeSectionOrder

    @Provides
    @SingleIn(AppScope::class)
    fun provideHeldHomeSection(): HeldHomeSection = HeldHomeSection()

    /** The apps' Home sections, and then [HeldHomeSection], started as the apps start theirs. */
    @Provides
    @SingleIn(AppScope::class)
    fun provideHomeModuleProvider(
        notifModule: NotifModule,
        mostSongsGamesModule: MostSongsGamesModule,
        mostSongsComposersModule: MostSongsComposersModule,
        neverPlayedSongModule: NeverPlayedSongModule,
        mostPlaysTagValuesModule: MostPlaysTagValuesModule,
        mostPlaysGamesModule: MostPlaysGamesModule,
        mostPlaysComposerModule: MostPlaysComposerModule,
        mostPlaysSongsModule: MostPlaysSongsModule,
        recentSongsModule: RecentSongsModule,
        rngModule: RngModule,
        heldHomeSection: HeldHomeSection,
        dispatchers: SageDispatchers,
        coroutineScope: CoroutineScope,
        delayManager: DelayManager,
    ): HomeModuleProvider {
        val apps = HomeModuleBindings.provideHomeModuleProvider(
            notifModule,
            mostSongsGamesModule,
            mostSongsComposersModule,
            neverPlayedSongModule,
            mostPlaysTagValuesModule,
            mostPlaysGamesModule,
            mostPlaysComposerModule,
            mostPlaysSongsModule,
            recentSongsModule,
            rngModule,
            dispatchers,
            coroutineScope,
            delayManager,
        )
        return object : HomeModuleProvider {
            override val modules by lazy {
                apps.modules + heldHomeSection.startedIn(coroutineScope, dispatchers, delayManager)
            }
        }
    }

    // --- Files: a fresh directory per test ---

    @Provides
    @SingleIn(AppScope::class)
    @Named("workDir")
    fun provideWorkDir(): File = Files.createTempDirectory("vgls-uitest").toFile()

    @Provides
    @SingleIn(AppScope::class)
    @Named("CachePath")
    fun provideCachePath(@Named("workDir") workDir: File): String =
        File(workDir, "pdfs").apply { mkdirs() }.absolutePath

    @Provides
    @SingleIn(AppScope::class)
    fun provideStorageDirProvider(@Named("workDir") workDir: File): StorageDirectoryProvider =
        object : StorageDirectoryProvider {
            override fun getStorageDirectory() = File(workDir, "files").apply { mkdirs() }.toOkioPath()
        }

    // --- The fake API: the catalogue the seed generates, and no network ---

    @Provides
    @SingleIn(AppScope::class)
    @Named("RngSeed")
    fun provideSeed(): Long = SEED_RANDOM_NUMBER_GENERATOR

    @Provides
    @SingleIn(AppScope::class)
    fun provideRandom(@Named("RngSeed") seed: Long): Random = Random(seed)

    @Provides
    @SingleIn(AppScope::class)
    fun provideVglsApi(fakeModelGenerator: FakeModelGenerator): VglsApi = FakeVglsApi(fakeModelGenerator)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetDownloadApi(): SheetDownloadApi = FakeSheetDownloadApi()

    @Provides
    @SingleIn(AppScope::class)
    fun provideVgmMetadataApi(): VgmMetadataApi = DisabledVgmMetadataApi

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetDownloader(fake: FakeSheetDownloader): SheetDownloader = fake

    @Provides
    @SingleIn(AppScope::class)
    fun provideControllableNetwork(): ControllableNetworkStatusProvider = ControllableNetworkStatusProvider()

    @Provides
    @SingleIn(AppScope::class)
    fun provideNetworkStatusProvider(network: ControllableNetworkStatusProvider): NetworkStatusProvider = network

    // --- Download Setlist: the apps' shared offline wiring (`:vgls:common:offline:di`), over a fake
    // PDF server (`TestSheetFetcherBindings`) ---

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetServer(): ControllableSheetFetcher = ControllableSheetFetcher()

    /** The test app always counts as on screen, so the Setlist upkeep may always download. */
    @Provides
    fun provideAppForegroundSignal(): AppForegroundSignal = AlwaysInForeground

    // --- Images: a flat colour for every request, from neither the network nor a PDF ---

    @Provides
    @SingleIn(AppScope::class)
    fun provideImageLoader(context: PlatformContext): ImageLoader = fakeImageLoader(context)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetDecoderSource(
        songRepository: SongRepository,
        urlInfoProvider: UrlInfoProvider,
        retention: SheetRetention,
        network: NetworkStatusProvider,
    ): FlatColourSheetDecoderSource = FlatColourSheetDecoderSource(songRepository, urlInfoProvider, retention, network)

    // --- What the apps' AppModules bind ---

    @Provides
    @SingleIn(AppScope::class)
    fun provideShowDebugProvider(
        debugSettingsManager: DebugSettingsManager,
        coroutineScope: CoroutineScope,
        dispatchers: SageDispatchers,
    ): ShowDebugProvider = ShowDebugProvider(debugSettingsManager, coroutineScope, dispatchers)

    @Provides
    @SingleIn(AppScope::class)
    fun provideRenderOverlayProvider(
        debugSettingsManager: DebugSettingsManager,
        coroutineScope: CoroutineScope,
        dispatchers: SageDispatchers,
    ): RenderOverlayProvider = RenderOverlayProvider(debugSettingsManager, coroutineScope, dispatchers)

    @Provides
    @SingleIn(AppScope::class)
    fun provideListItemOverlayProvider(
        debugSettingsManager: DebugSettingsManager,
        coroutineScope: CoroutineScope,
        dispatchers: SageDispatchers,
    ): ListItemOverlayProvider = ListItemOverlayProvider(debugSettingsManager, coroutineScope, dispatchers)

    @Provides
    @SingleIn(AppScope::class)
    fun provideNotifManager(storage: Storage, coroutineScope: CoroutineScope, hatchet: Hatchet): NotifManager =
        createNotifManager(storage, coroutineScope, hatchet)

    @Provides
    @SingleIn(AppScope::class)
    fun provideAppVersionManager(
        storage: Storage,
        updateManager: UpdateManager,
        notifManager: NotifManager,
        actionDeserializer: ActionDeserializer,
        coroutineScope: CoroutineScope,
        dispatchers: SageDispatchers,
        hatchet: Hatchet,
    ): AppVersionManager = AppVersionManager(
        storage,
        updateManager,
        notifManager,
        actionDeserializer,
        coroutineScope,
        dispatchers,
        hatchet,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideEnvironmentManager(storage: Storage): EnvironmentManager = EnvironmentManager(
        storage = storage,
        environments = Environment.entries,
        default = Environment.PROD,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideGeneralSettingsManager(storage: Storage): GeneralSettingsManager =
        vglsGeneralSettingsManager(storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideDebugSettingsManager(storage: Storage): DebugSettingsManager = DebugSettingsManager(storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSelectedPartManager(storage: Storage): SelectedPartManager = SelectedPartManager(storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetColorManager(storage: Storage): SheetColorManager = SheetColorManager(storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetScrollManager(storage: Storage): SheetScrollManager = SheetScrollManager(storage)

    @Provides
    @SingleIn(AppScope::class)
    fun provideUrlInfoProvider(
        environmentManager: EnvironmentManager,
        partManager: SelectedPartManager,
        debugSettingsManager: DebugSettingsManager,
        coroutineScope: CoroutineScope,
        dispatchers: SageDispatchers,
    ): UrlInfoProvider = UrlInfoProvider(
        environmentManager,
        partManager,
        debugSettingsManager,
        coroutineScope,
        dispatchers,
    )

    // The apps' manager reads the debug "artificial delay" setting, which a fresh test never turns on.
    @Provides
    @SingleIn(AppScope::class)
    fun provideDelayManager(): DelayManager = NoDelayManager

    @Provides
    @SingleIn(AppScope::class)
    fun provideChromeHoldingEventDispatcher(analytics: Analytics): ChromeHoldingEventDispatcher =
        ChromeHoldingEventDispatcher(EventDispatcherReal(analytics = analytics))

    @Provides
    fun provideEventDispatcher(bus: ChromeHoldingEventDispatcher): EventDispatcher = bus

    // --- What the apps' perf modules bind, and no background work (Home's sections come from its own container) ---

    @Provides
    @SingleIn(AppScope::class)
    fun provideOfflineWorkScheduler(): OfflineWorkScheduler = NoOfflineWorkScheduler

    @Provides
    @SingleIn(AppScope::class)
    fun providePerfBackend(): PerfBackend = NoopBackend()

    @Provides
    @SingleIn(AppScope::class)
    fun providePerfMeasurer(backend: PerfBackend, dispatchers: SageDispatchers): PerfMeasurer =
        PerfMeasurerImpl(backend, dispatchers)

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(
            @Provides telemetryPlatform: VglsTelemetryPlatform,
            @Provides timerScale: TimerScale,
        ): TestAppGraph
    }

    companion object {
        /** The apps' seed, so the fake catalogue holds the games, songs and composers the specs name. */
        const val SEED_RANDOM_NUMBER_GENERATOR = 12345L
    }
}

/**
 * Builds a fresh [TestAppGraph]: one per test, so seeded state never leaks between cases. It sends no Telemetry unless
 * given an [endpoint], and then through [httpClient] once the spec starts the graph's reporter.
 */
fun createTestAppGraph(
    endpoint: TelemetryEndpoint = TelemetryEndpoint(url = "", token = ""),
    httpClient: () -> HttpClient = { error("A silent graph makes no client") },
    timerScale: TimerScale = harnessTimerScale(),
): TestAppGraph = createGraphFactory<TestAppGraph.Factory>().create(
    VglsTelemetryPlatform(
        endpoint = endpoint,
        device = TelemetryDevice(TelemetryPlatform.DESKTOP, osVersion = "", modelIdentifier = "", abi = ""),
        httpClient = httpClient,
        fileSystem = FakeFileSystem(),
        queuePath = "/telemetry/queue.jsonl".toPath(),
    ),
    timerScale,
)

private object NoDelayManager : DelayManager {
    override fun shouldDelay() = false
}

private object NoOfflineWorkScheduler : OfflineWorkScheduler {
    override fun scheduleDownload() = Unit
    override fun schedulePeriodicDownload() = Unit
}

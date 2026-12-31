package com.vgleadsheets

import android.app.Activity
import android.app.Application
import android.content.Context
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import com.vgleadsheets.di.VglsAppGraph
import com.vgleadsheets.offline.OfflineDownloadWorker
import com.vgleadsheets.offline.WorkManagerOfflineWorkScheduler
import com.vgleadsheets.remaster.ActivityDependencyInitializer
import com.vgleadsheets.remaster.ActivityGraph
import com.vgleadsheets.telemetry.di.startTelemetry
import dev.zacsweers.metro.createGraphFactory
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory
import net.sigmabeta.sage.appinfo.readAppInfo
import net.sigmabeta.sage.debug.ListItemOverlayProvider
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.pdf.DocumentRegionDecoderSource
import net.sigmabeta.sage.telemetry.ScreenViewRecorder
import net.sigmabeta.sage.telemetry.androidTelemetryEndpoint
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.ui.perf.isPerfMeasurementEnabled

/**
 * Owns the application-wide Metro [VglsAppGraph] (the replacement for Hilt's `@HiltAndroidApp`).
 * Implements [ActivityGraph] so [com.vgleadsheets.remaster.RemasteredActivity] — which lives in a
 * downstream library module and can't see this class — can read what it needs via
 * `application as ActivityGraph`.
 */
class VglsApplication :
    Application(),
    Configuration.Provider,
    ActivityGraph {

    /**
     * Whether the UI is on screen; also starts the Setlist upkeep when the first Activity is created,
     * so a process that WorkManager or a broadcast starts never opens the user's Setlists or
     * downloads for them.
     */
    private val appForeground = AppForeground(onFirstActivityCreated = { appGraph.setlistUpkeep.start() })

    /**
     * Made first thing in [onCreate], so only a `ContentProvider`, which Android creates earlier, can't
     * use it. Building it opens nothing; Metro creates each scoped binding (the databases, the upkeep)
     * when it is first used. The factory binds this Application into the graph, and Context flows from
     * `provideAppContext`.
     */
    lateinit var appGraph: VglsAppGraph
        private set

    // --- ActivityGraph: read by RemasteredActivity via (application as ActivityGraph) ---
    override val hatchet: Hatchet get() = appGraph.hatchet
    override val activityDependencyInitializer: ActivityDependencyInitializer
        get() = appGraph.activityDependencyInitializer
    override val sheetDecoderSource: DocumentRegionDecoderSource
        get() = appGraph.sheetDecoderSource
    override val metroViewModelFactory: MetroViewModelFactory get() = appGraph.metroViewModelFactory
    override val stringProvider: StringProvider get() = appGraph.stringProvider
    override val listItemOverlayProvider: ListItemOverlayProvider get() = appGraph.listItemOverlayProvider
    override val screenViewRecorder: ScreenViewRecorder get() = appGraph.screenViewRecorder
    override val firstContentEnabled: Boolean get() = BuildConfig.BENCHMARK

    override fun bindActivity(activity: Activity) = appGraph.screenOnSwitch.bindActivity(activity)
    override fun unbindActivity(activity: Activity) = appGraph.screenOnSwitch.unbindActivity(activity)

    override fun onCreate() {
        super.onCreate()
        appGraph = createGraphFactory<VglsAppGraph.Factory>().create(
            application = this,
            appForeground = appForeground,
            appInfo = readAppInfo(this, isDebug = BuildConfig.DEBUG),
            telemetryEndpoint = androidTelemetryEndpoint(this),
        )
        // Before anything else, so that a failing start is reported too.
        appGraph.startTelemetry()

        // Shared components and screens wrap their work in SAGE's perf measurement; keep that
        // visibility in debug builds and skip the timing overhead in release.
        isPerfMeasurementEnabled = BuildConfig.DEBUG
        WorkManagerOfflineWorkScheduler(this).schedulePeriodicDownload()
        registerActivityLifecycleCallbacks(appForeground)
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(VglsWorkerFactory(appGraph))
            .build()
}

/**
 * Metro replacement for Hilt's `HiltWorkerFactory`: instantiates the app's [ListenableWorker]s with
 * dependencies pulled off the [VglsAppGraph]. Add a branch per worker as they're introduced.
 */
private class VglsWorkerFactory(private val graph: VglsAppGraph) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? = when (workerClassName) {
        OfflineDownloadWorker::class.java.name ->
            OfflineDownloadWorker(appContext, workerParameters, graph.offlineDownloader)

        else -> null
    }
}

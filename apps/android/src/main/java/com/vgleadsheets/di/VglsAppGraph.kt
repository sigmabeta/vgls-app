package com.vgleadsheets.di

import android.app.Application
import android.content.Context
import com.vgleadsheets.offline.AppForegroundSignal
import com.vgleadsheets.offline.OfflineDownloader
import com.vgleadsheets.offline.SetlistUpkeep
import com.vgleadsheets.remaster.ActivityDependencyInitializer
import com.vgleadsheets.telemetry.di.TelemetryWithoutAnalyticsBindings
import com.vgleadsheets.telemetry.di.VglsTelemetryLaunch
import com.vgleadsheets.wakelocks.WakeLockManagerImpl
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metrox.viewmodel.ViewModelGraph
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.crash.CrashBindings
import net.sigmabeta.sage.crash.ExitInfoCrashBindings
import net.sigmabeta.sage.debug.ListItemOverlayProvider
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.pdf.DocumentRegionDecoderSource
import net.sigmabeta.sage.telemetry.ScreenViewRecorder
import net.sigmabeta.sage.telemetry.StoredTelemetryConsentBindings
import net.sigmabeta.sage.telemetry.TelemetryEndpoint
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.viewmodel.factory.ViewModelFactoryBindings

/**
 * Application-wide Metro dependency graph. Owns every `AppScope`-scoped binding — both for
 * `metroViewModel<T>()` resolution (via the inherited [ViewModelGraph] multibindings) and for the
 * hand-rolled reads the `Application` / `Activity` entry points make. Replaces Hilt's
 * `@HiltAndroidApp` component (see [VglsApplication]).
 *
 * The accessors below are the ones pulled at entry points; everything else is resolved through
 * constructor injection / the VM multibinding maps and never needs to be named here.
 *
 * [VglsTelemetryLaunch] adds what [com.vgleadsheets.VglsApplication] starts Telemetry and crash reporting with.
 */
@SingleIn(AppScope::class)
@DependencyGraph(
    AppScope::class,
    bindingContainers = [
        ViewModelFactoryBindings::class,
        TelemetryWithoutAnalyticsBindings::class,
        StoredTelemetryConsentBindings::class,
        CrashBindings::class,
        ExitInfoCrashBindings::class,
    ],
)
interface VglsAppGraph :
    ViewModelGraph,
    VglsTelemetryLaunch {
    // Read by RemasteredActivity (via the ActivityGraph interface VglsApplication implements).
    val hatchet: Hatchet
    val activityDependencyInitializer: ActivityDependencyInitializer
    val sheetDecoderSource: DocumentRegionDecoderSource

    // Handed to ProvideVglsRenderers at the Compose root (Android + Desktop mirror).
    val stringProvider: StringProvider
    val listItemOverlayProvider: ListItemOverlayProvider

    // Records which screens are shown; the shell feeds it.
    val screenViewRecorder: ScreenViewRecorder

    // Concrete impl so VglsApplication can bind/unbind the current Activity for window flags.
    val wakeLockManager: WakeLockManagerImpl

    // Pulled by the WorkManager WorkerFactory in VglsApplication.
    val offlineDownloader: OfflineDownloader

    // Started by VglsApplication when the first Activity is created: keeps the kept Setlists
    // offline while the app is open.
    val setlistUpkeep: SetlistUpkeep

    // Bind the Application's Context unqualified — the single-scope graph has no @ApplicationContext
    // qualifier (dropped in the Hilt→Metro migration); contributed modules that take a Context get it here.
    @Provides
    @SingleIn(AppScope::class)
    fun provideAppContext(application: Application): Context = application

    @DependencyGraph.Factory
    fun interface Factory {
        /**
         * [appInfo] and [telemetryEndpoint] are read from the installed package and its assets. A blank endpoint
         * sends nothing.
         */
        fun create(
            @Provides application: Application,
            @Provides appForeground: AppForegroundSignal,
            @Provides appInfo: AppInfo,
            @Provides telemetryEndpoint: TelemetryEndpoint,
        ): VglsAppGraph
    }
}

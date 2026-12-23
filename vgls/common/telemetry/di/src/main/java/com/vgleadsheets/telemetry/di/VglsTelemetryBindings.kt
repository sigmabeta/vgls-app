package com.vgleadsheets.telemetry.di

import com.vgleadsheets.telemetry.CatalogTelemetry
import com.vgleadsheets.telemetry.RealCatalogTelemetry
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.telemetry.InstallIdStore
import net.sigmabeta.sage.telemetry.Telemetry
import net.sigmabeta.sage.telemetry.TelemetryConsent
import net.sigmabeta.sage.telemetry.TelemetryErrorForwarder
import net.sigmabeta.sage.telemetry.TelemetryReporter
import net.sigmabeta.sage.telemetry.TelemetrySession

/**
 * The reporter every app graph shares, over the [VglsTelemetryPlatform] the app provides. A graph also lists
 * [TelemetryWithoutAnalyticsBindings] and SAGE's `StoredTelemetryConsentBindings`.
 */
@BindingContainer
@ContributesTo(AppScope::class)
object VglsTelemetryBindings {
    @Provides
    @SingleIn(AppScope::class)
    @Suppress("LongParameterList")
    fun provideTelemetryReporter(
        platform: VglsTelemetryPlatform,
        session: TelemetrySession,
        installIdStore: InstallIdStore,
        consent: TelemetryConsent,
        appInfo: AppInfo,
        scope: CoroutineScope,
        dispatchers: SageDispatchers,
        hatchet: Hatchet,
    ): TelemetryReporter = TelemetryReporter(
        serviceName = "vgls-app",
        endpoint = platform.endpoint,
        device = platform.device,
        session = session,
        installIdStore = installIdStore,
        consent = consent,
        appInfo = appInfo,
        httpClient = platform.httpClient,
        fileSystem = platform.fileSystem,
        queuePath = platform.queuePath,
        scope = scope,
        dispatchers = dispatchers,
        hatchet = hatchet,
    )

    /** The one forwarder the logger and the launch code share: it counts what it has sent. */
    @Provides
    @SingleIn(AppScope::class)
    fun provideErrorForwarder(): TelemetryErrorForwarder = TelemetryErrorForwarder()

    @Provides
    fun provideCatalogTelemetry(telemetry: Telemetry): CatalogTelemetry = RealCatalogTelemetry(telemetry)
}

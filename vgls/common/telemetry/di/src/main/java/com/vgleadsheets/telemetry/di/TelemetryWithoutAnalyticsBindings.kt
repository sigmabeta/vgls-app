package com.vgleadsheets.telemetry.di

import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.storage.common.Storage
import net.sigmabeta.sage.telemetry.InstallIdStore
import net.sigmabeta.sage.telemetry.ScreenViewRecorder
import net.sigmabeta.sage.telemetry.Telemetry
import net.sigmabeta.sage.telemetry.TelemetryConsent
import net.sigmabeta.sage.telemetry.TelemetryReporter
import net.sigmabeta.sage.telemetry.TelemetrySession

/**
 * SAGE's `TelemetryBindings` without its `Analytics`, which Firebase's binding (or the no-op one) still provides here.
 *
 * Temporary: once Firebase is gone, delete this and list `TelemetryBindings` in the graphs instead.
 */
@BindingContainer
object TelemetryWithoutAnalyticsBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun provideTelemetrySession(): TelemetrySession = TelemetrySession()

    @Provides
    @SingleIn(AppScope::class)
    fun provideInstallIdStore(storage: Storage): InstallIdStore = InstallIdStore(storage)

    @Provides
    fun provideTelemetry(reporter: TelemetryReporter): Telemetry = reporter.telemetry

    @Provides
    fun provideScreenViewRecorder(telemetry: Telemetry, consent: TelemetryConsent): ScreenViewRecorder =
        ScreenViewRecorder(telemetry, consent)
}

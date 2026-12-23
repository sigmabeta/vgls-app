package com.vgleadsheets.di

import com.vgleadsheets.BuildConfig
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.telemetry.TelemetryAndroidHatchet
import net.sigmabeta.sage.telemetry.TelemetryErrorForwarder

@BindingContainer
@ContributesTo(AppScope::class)
object LoggingModule {
    /** Writes to logcat in debug builds only; [errorForwarder] counts errors in Telemetry in every build. */
    @Provides
    @SingleIn(AppScope::class)
    fun provideHatchet(errorForwarder: TelemetryErrorForwarder): Hatchet =
        TelemetryAndroidHatchet(enabled = BuildConfig.DEBUG, fallbackTag = "VGLS", forwarder = errorForwarder)
}

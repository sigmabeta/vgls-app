package com.vgleadsheets.jvm.di

import com.vgleadsheets.telemetry.di.VglsTelemetryPlatform
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import net.sigmabeta.sage.crash.CrashDirectory
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.telemetry.TelemetryEndpoint
import net.sigmabeta.sage.telemetry.TelemetryPlatform
import net.sigmabeta.sage.telemetry.jvmTelemetryDevice
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.io.File

/**
 * The desktop's own parts of Telemetry; `:vgls:common:telemetry:di` has the rest. Both write beside the app's settings.
 */
@BindingContainer
@ContributesTo(AppScope::class)
object JvmTelemetryBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun provideTelemetryPlatform(
        endpoint: TelemetryEndpoint,
        @Named("workDir") workDir: File,
    ): VglsTelemetryPlatform = VglsTelemetryPlatform(
        endpoint = endpoint,
        device = jvmTelemetryDevice(TelemetryPlatform.DESKTOP),
        httpClient = { HttpClient(OkHttp) },
        fileSystem = FileSystem.SYSTEM,
        queuePath = File(workDir, "telemetry/queue.jsonl").toOkioPath(),
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideCrashDirectory(@Named("workDir") workDir: File): CrashDirectory =
        CrashDirectory(File(workDir, "crashes"))
}

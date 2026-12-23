package com.vgleadsheets.di

import android.content.Context
import com.vgleadsheets.telemetry.di.VglsTelemetryPlatform
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import net.sigmabeta.sage.crash.CrashDirectory
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.telemetry.TelemetryEndpoint
import net.sigmabeta.sage.telemetry.androidTelemetryDevice
import okio.FileSystem
import okio.Path.Companion.toOkioPath

/**
 * Android's own parts of Telemetry; `:vgls:common:telemetry:di` has the rest.
 *
 * Both write to `noBackupFilesDir`. The app has no cloud backup, but setting up a new device copies `filesDir` to it, which would send the
 * queued Events again, and crash files have whole error messages, which must not leave the device.
 */
@BindingContainer
@ContributesTo(AppScope::class)
object AndroidTelemetryBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun provideTelemetryPlatform(context: Context, endpoint: TelemetryEndpoint): VglsTelemetryPlatform =
        VglsTelemetryPlatform(
            endpoint = endpoint,
            device = androidTelemetryDevice(),
            httpClient = { HttpClient(OkHttp) },
            fileSystem = FileSystem.SYSTEM,
            queuePath = context.noBackupFilesDir.resolve("telemetry/queue.jsonl").toOkioPath(),
        )

    @Provides
    @SingleIn(AppScope::class)
    fun provideCrashDirectory(context: Context): CrashDirectory =
        CrashDirectory(context.noBackupFilesDir.resolve("crashes"))
}

package com.vgleadsheets.telemetry.di

import io.ktor.client.HttpClient
import net.sigmabeta.sage.telemetry.TelemetryDevice
import net.sigmabeta.sage.telemetry.TelemetryEndpoint
import okio.FileSystem
import okio.Path

/**
 * What differs between the apps' **Telemetry**. Each app provides one; [VglsTelemetryBindings] does the rest.
 *
 * @property httpClient called once, and only in a build with an [endpoint].
 * @property queuePath the file unsent **Events** wait in, on [fileSystem].
 */
class VglsTelemetryPlatform(
    val endpoint: TelemetryEndpoint,
    val device: TelemetryDevice,
    val httpClient: () -> HttpClient,
    val fileSystem: FileSystem,
    val queuePath: Path,
)

package com.vgleadsheets.jvm

import com.vgleadsheets.jvm.di.JvmPlatformModule
import com.vgleadsheets.jvm.di.JvmVglsGraph
import com.vgleadsheets.telemetry.di.startTelemetry
import dev.zacsweers.metro.createGraphFactory
import net.sigmabeta.sage.telemetry.TelemetryEndpoint
import net.sigmabeta.sage.ui.perf.isPerfMeasurementEnabled

/** Desktop entry point — builds the JVM Metro graph, starts Telemetry and hands the graph to the Compose window. */
fun main(args: Array<String>) {
    // PDFBox rasterises sheet glyphs on background (Coil) threads while Compose/AWT paints on the
    // event queue; on Linux they collide in the shared X11 XRender glyph cache, throwing
    // "Unknown glyph format: 0" (a known JBR/OpenJDK bug). Disabling the XRender text pipeline forces
    // the stable X11/software path. Must be set before AWT initialises, so it's the first thing here.
    System.setProperty("sun.java2d.xrender", "false")

    val graph = createGraphFactory<JvmVglsGraph.Factory>()
        .create(
            JvmPlatformModule.desktopAppInfo(),
            TelemetryEndpoint(TelemetryBuildConfig.URL, TelemetryBuildConfig.TOKEN),
        )
    // Before anything else, so that a failing start is reported too.
    graph.startTelemetry()

    // As on Android, only a development build times its composables: a slow one is logged as an error, which Telemetry
    // would count.
    isPerfMeasurementEnabled = graph.appInfo.isDebug

    graph.setlistUpkeep.start()
    runDesktop(graph, args)
}

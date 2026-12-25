package com.vgleadsheets.telemetry.fake

import com.vgleadsheets.telemetry.di.VglsTelemetryLaunch
import com.vgleadsheets.telemetry.di.startTelemetry
import kotlinx.coroutines.cancel
import net.sigmabeta.sage.testing.TestCollector
import java.io.File

/** How long a launch that must send nothing gets to do it anyway. */
internal const val SILENCE_MS = 1_000L

/**
 * Starts [first], lets [use] record Events in it, ends it once [queue] holds all of [expected], then starts
 * [next] over the same files, as the user's next launch would. Returns every body once the collector has all
 * of [expected].
 */
fun <G : VglsTelemetryLaunch> TestCollector.bodiesOfTwoLaunches(
    first: G,
    next: () -> G,
    queue: File,
    expected: List<String>,
    use: G.() -> Unit,
): String {
    val texts = expected.toTypedArray()
    first.launched {
        await("app_open")
        awaitQueueEmpty(queue)
        use()
        await(*texts, queue = queue)
    }
    return next().launched { await(*texts) }
}

/** Starts [launch], lets [use] record Events in it and gives it time to send them. Returns what arrived. */
fun <G : VglsTelemetryLaunch> TestCollector.bodiesOfOneLaunch(launch: G, use: G.() -> Unit): List<String> =
    launch.launched {
        use()
        Thread.sleep(SILENCE_MS)
        bodies
    }

/** Runs [block] in a started launch, then ends it and takes its crash handler down again. */
internal fun <G : VglsTelemetryLaunch, R> G.launched(block: G.() -> R): R {
    val handler = Thread.getDefaultUncaughtExceptionHandler()
    startTelemetry()
    try {
        return block()
    } finally {
        appScope.cancel()
        Thread.setDefaultUncaughtExceptionHandler(handler)
    }
}

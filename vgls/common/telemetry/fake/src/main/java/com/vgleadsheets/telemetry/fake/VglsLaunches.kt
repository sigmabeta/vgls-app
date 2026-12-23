package com.vgleadsheets.telemetry.fake

import com.vgleadsheets.telemetry.di.VglsTelemetryLaunch
import com.vgleadsheets.telemetry.di.startTelemetry
import kotlinx.coroutines.cancel
import net.sigmabeta.sage.testing.TestCollector
import java.io.File

/** How long a launch that must send nothing gets to do it anyway. */
private const val SILENCE_MS = 1_000L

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
private fun <G : VglsTelemetryLaunch, R> G.launched(block: G.() -> R): R {
    val handler = Thread.getDefaultUncaughtExceptionHandler()
    startTelemetry()
    try {
        return block()
    } finally {
        appScope.cancel()
        Thread.setDefaultUncaughtExceptionHandler(handler)
    }
}

/**
 * Has [crash] go uncaught in a started launch. [previous] is the crash handler that was there before the launch, as
 * Crashlytics' is.
 */
fun <G : VglsTelemetryLaunch> G.crashOver(previous: Thread.UncaughtExceptionHandler, crash: Throwable) {
    val handler = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler(previous)
    try {
        launched {
            // This launch looks for the crashes of earlier ones as it starts; it must not find its own.
            Thread.sleep(SILENCE_MS)
            Thread.getDefaultUncaughtExceptionHandler()?.uncaughtException(Thread.currentThread(), crash)
        }
    } finally {
        Thread.setDefaultUncaughtExceptionHandler(handler)
    }
}

/**
 * Starts three launches from [next] over the same files, as after a crash, and returns every body. The crash is read
 * in the first, and has been sent by the second at the latest; the third would send it again if anything did.
 */
fun <G : VglsTelemetryLaunch> TestCollector.bodiesAfterACrash(next: () -> G, queue: File): String {
    next().launched {
        await(CRASH, queue = queue)
        // Long enough for a request under way to be answered, so that it leaves the queue.
        Thread.sleep(SILENCE_MS)
    }
    next().launched {
        await(CRASH)
        Thread.sleep(SILENCE_MS)
    }
    return bodiesOfOneLaunch(next()) {}.joinToString("\n")
}

/** How many `crash` Events [bodies] hold. */
fun crashesIn(bodies: String): Int = bodies.split(CRASH).size - 1

/** Only the Event's own name: an attribute repeats it. */
private const val CRASH = "\"eventName\":\"crash\""

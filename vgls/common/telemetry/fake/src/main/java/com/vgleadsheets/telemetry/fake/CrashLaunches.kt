package com.vgleadsheets.telemetry.fake

import com.vgleadsheets.telemetry.di.VglsTelemetryLaunch
import net.sigmabeta.sage.telemetry.TelemetryEndpoint
import net.sigmabeta.sage.testing.TestCollector
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket

/** The endpoint of a build that was given none. */
val NO_ENDPOINT = TelemetryEndpoint(url = "", token = "")

/**
 * One app's launches over the same files, before and after a crash. Each function is a launch, or several, that has
 * ended when it returns. Every wait is for something the app has done, except the silence in which nothing may happen.
 *
 * @param queue the app's queue file.
 * @param graph makes the graph of a launch, with the consent it is to have.
 * @param marker reads the time up to which the app has dealt with crashes, as its settings hold it now.
 */
class CrashLaunches<G : VglsTelemetryLaunch>(
    private val collector: TestCollector,
    private val queue: File,
    private val graph: (endpoint: TelemetryEndpoint, consent: Boolean) -> G,
    private val marker: () -> String?,
) {
    /**
     * Has [crash] go uncaught in a launch. [previous] is the crash handler that was there before it, as Crashlytics'
     * is.
     */
    fun crash(
        crash: Throwable,
        endpoint: TelemetryEndpoint = collector.endpoint,
        previous: Thread.UncaughtExceptionHandler = Thread.UncaughtExceptionHandler { _, _ -> },
    ) {
        val handler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler(previous)
        try {
            graph(endpoint, true).launched {
                awaitMarker(endpoint)
                checkNotNull(Thread.getDefaultUncaughtExceptionHandler())
                    .uncaughtException(Thread.currentThread(), crash)
            }
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(handler)
        }
    }

    /**
     * Has the crash of an earlier launch read and queued by one that can't reach the collector, then sent by another.
     * That one ends only after its request was answered, or a later launch would rightly send the Event again.
     */
    fun deliver() {
        graph(unreachableEndpoint(), true).launched {
            awaitUntil("a crash in the queue") { CRASH in queuedText() }
        }
        graph(collector.endpoint, true).launched {
            collector.await(CRASH)
            awaitUntil("a queue without the crash") { CRASH !in queuedText() }
        }
    }

    /** A launch that has started, has looked for crashes and then gets some time to send one. */
    fun launchInSilence(endpoint: TelemetryEndpoint = collector.endpoint, consent: Boolean = true) {
        val before = collector.bodies.size
        graph(endpoint, consent).launched {
            if (endpoint == collector.endpoint && consent) {
                awaitUntil("app_open") { collector.bodies.drop(before).any { "app_open" in it } }
            }
            awaitMarker(endpoint)
            Thread.sleep(SILENCE_MS)
        }
    }

    /** How many `crash` Events the collector has received or the app still means to send. */
    fun sentOrQueued(): Int = (collector.bodies + queuedText()).sumOf { it.split(CRASH).size - 1 }

    /**
     * Waits until this launch has looked for the crashes of earlier ones: only what comes after the time it then stores
     * is a new crash. A build without an endpoint leaves no time instead.
     */
    private fun awaitMarker(endpoint: TelemetryEndpoint) {
        if (endpoint == NO_ENDPOINT) {
            awaitUntil("a cleared crash marker") { marker().isNullOrEmpty() }
        } else {
            awaitUntil("a crash marker in the past") {
                marker()?.toLongOrNull()?.let { it < System.currentTimeMillis() } == true
            }
        }
    }

    /** Empty when there is no file, or when it is replaced while being read. */
    private fun queuedText(): String = try {
        queue.readText()
    } catch (_: IOException) {
        ""
    }
}

/** An address on this machine where nothing listens. */
private fun unreachableEndpoint(): TelemetryEndpoint {
    val port = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
    return TelemetryEndpoint("http://127.0.0.1:$port/v1/logs", "test-token")
}

private fun awaitUntil(what: String, isSo: () -> Boolean) {
    val deadline = System.nanoTime() + TIMEOUT_NS
    while (!isSo()) {
        check(System.nanoTime() < deadline) { "Waited too long for $what" }
        Thread.sleep(POLL_MS)
    }
}

/** Only the Event's own name: an attribute repeats it. */
private const val CRASH = """"eventName":"crash""""
private const val TIMEOUT_NS = 30_000_000_000L
private const val POLL_MS = 20L

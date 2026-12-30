package com.vgleadsheets.jvm.di

import com.vgleadsheets.telemetry.VglsTelemetryScreen
import com.vgleadsheets.telemetry.fake.CrashLaunches
import com.vgleadsheets.telemetry.fake.NO_ENDPOINT
import com.vgleadsheets.telemetry.fake.bodiesOfOneLaunch
import com.vgleadsheets.telemetry.fake.bodiesOfTwoLaunches
import dev.zacsweers.metro.createGraphFactory
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.crash.StoredCrashes
import net.sigmabeta.sage.telemetry.TelemetryEndpoint
import net.sigmabeta.sage.testing.TestCollector
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Properties

/** What the desktop graph, started as `main` starts it, sends to a collector. */
class JvmTelemetryLaunchTest {
    private val directory = Files.createTempDirectory("vgls-telemetry").toFile()
    private val collector = TestCollector()
    private val crashDirectory = File(directory, "crashes")
    private val settings = File(directory, "settings.properties")
    private val launches = CrashLaunches(
        collector = collector,
        queue = File(directory, "telemetry/queue.jsonl"),
        graph = { endpoint, consent -> graph(endpoint).apply { telemetryConsent.setEnabled(consent) } },
        marker = ::crashMarker,
    )

    @Before
    fun setUp() {
        System.setProperty(DATA_DIR_PROPERTY, directory.path)
    }

    @After
    fun tearDown() {
        System.clearProperty(DATA_DIR_PROPERTY)
        collector.close()
    }

    @Test
    fun `a build with an endpoint sends app_open, a screen_view and an error`() {
        val sent = collector.bodiesOfTwoLaunches(
            first = graph(collector.endpoint),
            next = { graph(collector.endpoint) },
            queue = File(directory, "telemetry/queue.jsonl"),
            expected = listOf("screen_view", "\"Browse\"", "\"error\""),
        ) {
            telemetryReporter.telemetry.recordScreenView(VglsTelemetryScreen.Browse)
            hatchet.e("$PRIVATE_TEXT is never sent")
        }

        assertFalse(sent, PRIVATE_TEXT in sent)
    }

    @Test
    fun `a build without an endpoint sends nothing and keeps no queue`() {
        val sent = collector.bodiesOfOneLaunch(graph(NO_ENDPOINT)) { recordSomething() }

        assertEquals(emptyList<String>(), sent)
        assertFalse(File(directory, "telemetry").exists())
    }

    @Test
    fun `nothing is sent once the user has turned Telemetry off`() {
        settings.writeText("string.setting.telemetry.enabled=false\n")

        val sent = collector.bodiesOfOneLaunch(graph(collector.endpoint)) { recordSomething() }

        assertEquals(emptyList<String>(), sent)
    }

    @Test
    fun `a crash is kept before the handler that was there first runs, and sent once by the next launch`() {
        val filesSeenByPrevious = mutableListOf<Int>()
        val seenByPrevious = mutableListOf<Throwable>()
        val crash = IllegalStateException(PRIVATE_TEXT)

        launches.crash(crash) { _, throwable ->
            seenByPrevious += throwable
            filesSeenByPrevious += crashDirectory.list().orEmpty().size
        }
        launches.deliver()
        launches.launchInSilence()

        val sent = collector.bodies.joinToString("\n")
        assertEquals("the handler that was there first still gets the crash", listOf<Throwable>(crash), seenByPrevious)
        assertEquals("ours has written its file by then", listOf(1), filesSeenByPrevious)
        assertEquals(sent, 1, launches.sentOrQueued())
        assertTrue(sent, "IllegalStateException" in sent)
        assertFalse(sent, PRIVATE_TEXT in sent)
    }

    @Test
    fun `a crash is not sent once the user has turned Telemetry off`() {
        launches.crash(IllegalStateException(PRIVATE_TEXT))
        launches.launchInSilence(consent = false)

        assertEquals(1, crashDirectory.list().orEmpty().size)
        assertEquals(0, launches.sentOrQueued())
    }

    @Test
    fun `a crash of a build without an endpoint is not sent, by a later build with one either`() {
        // So that there is a marker, which a crash after it would be sent for.
        launches.launchInSilence()
        launches.crash(IllegalStateException(PRIVATE_TEXT), endpoint = NO_ENDPOINT)
        launches.launchInSilence(endpoint = NO_ENDPOINT)
        assertEquals(1, crashDirectory.list().orEmpty().size)
        assertEquals(0, launches.sentOrQueued())

        launches.launchInSilence()
        launches.launchInSilence()

        assertEquals(0, launches.sentOrQueued())
    }

    private fun JvmVglsGraph.recordSomething() {
        telemetryReporter.telemetry.recordScreenView(VglsTelemetryScreen.Browse)
        hatchet.e(PRIVATE_TEXT)
    }

    /** As the file has it: the app replaces that whole, so it is never half written. */
    private fun crashMarker(): String? {
        val saved = Properties()
        if (settings.exists()) settings.inputStream().use(saved::load)
        return saved.getProperty("string.${StoredCrashes.MARKER_KEY}")
    }

    private fun graph(endpoint: TelemetryEndpoint) =
        createGraphFactory<JvmVglsGraph.Factory>().create(APP_INFO, endpoint)

    private companion object {
        const val PRIVATE_TEXT = "Private text"
        val APP_INFO = AppInfo(
            isDebug = false,
            versionName = "1.2.3",
            versionCode = 1,
            buildTimeMs = null,
            buildBranch = "test",
        )
    }
}

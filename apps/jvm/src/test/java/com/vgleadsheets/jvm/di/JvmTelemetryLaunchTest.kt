package com.vgleadsheets.jvm.di

import com.vgleadsheets.telemetry.VglsTelemetryScreen
import com.vgleadsheets.telemetry.fake.bodiesAfterACrash
import com.vgleadsheets.telemetry.fake.bodiesOfOneLaunch
import com.vgleadsheets.telemetry.fake.bodiesOfTwoLaunches
import com.vgleadsheets.telemetry.fake.crashOver
import com.vgleadsheets.telemetry.fake.crashesIn
import dev.zacsweers.metro.createGraphFactory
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

/** What the desktop graph, started as `main` starts it, sends to a collector. */
class JvmTelemetryLaunchTest {
    private val directory = Files.createTempDirectory("vgls-telemetry").toFile()
    private val collector = TestCollector()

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
        val sent = collector.bodiesOfOneLaunch(graph(TelemetryEndpoint(url = "", token = ""))) { recordSomething() }

        assertEquals(emptyList<String>(), sent)
        assertFalse(File(directory, "telemetry").exists())
    }

    @Test
    fun `nothing is sent once the user has turned Telemetry off`() {
        File(directory, "settings.properties").writeText("string.setting.telemetry.enabled=false\n")

        val sent = collector.bodiesOfOneLaunch(graph(collector.endpoint)) { recordSomething() }

        assertEquals(emptyList<String>(), sent)
    }

    @Test
    fun `a crash is kept before the handler that was there first runs, and sent once by the next launch`() {
        val crashDirectory = File(directory, "crashes")
        val filesSeenByPrevious = mutableListOf<Int>()
        val seenByPrevious = mutableListOf<Throwable>()
        val crash = IllegalStateException(PRIVATE_TEXT)

        graph(collector.endpoint).crashOver(
            previous = { _, throwable ->
                seenByPrevious += throwable
                filesSeenByPrevious += crashDirectory.list().orEmpty().size
            },
            crash = crash,
        )
        val sent = collector.bodiesAfterACrash(
            next = { graph(collector.endpoint) },
            queue = File(directory, "telemetry/queue.jsonl"),
        )

        assertEquals("Crashlytics' handler still gets the crash", listOf<Throwable>(crash), seenByPrevious)
        assertEquals("ours has written its file by then", listOf(1), filesSeenByPrevious)
        assertEquals(sent, 1, crashesIn(sent))
        assertTrue(sent, "IllegalStateException" in sent)
        assertFalse(sent, PRIVATE_TEXT in sent)
    }

    private fun JvmVglsGraph.recordSomething() {
        telemetryReporter.telemetry.recordScreenView(VglsTelemetryScreen.Browse)
        hatchet.e(PRIVATE_TEXT)
    }

    private fun graph(endpoint: TelemetryEndpoint) = createGraphFactory<JvmVglsGraph.Factory>().create(endpoint)

    private companion object {
        const val PRIVATE_TEXT = "Private text"
    }
}

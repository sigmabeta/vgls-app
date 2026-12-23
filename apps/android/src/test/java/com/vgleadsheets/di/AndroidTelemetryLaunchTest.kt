package com.vgleadsheets.di

import android.app.Application
import android.content.Context
import com.vgleadsheets.offline.AlwaysInForeground
import com.vgleadsheets.telemetry.VglsTelemetryScreen
import com.vgleadsheets.telemetry.fake.bodiesAfterACrash
import com.vgleadsheets.telemetry.fake.bodiesOfOneLaunch
import com.vgleadsheets.telemetry.fake.bodiesOfTwoLaunches
import com.vgleadsheets.telemetry.fake.crashOver
import com.vgleadsheets.telemetry.fake.crashesIn
import dev.zacsweers.metro.createGraphFactory
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.telemetry.TelemetryEndpoint
import net.sigmabeta.sage.testing.TestCollector
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** What the Android graph, started as `VglsApplication` starts it, sends to a collector. */
class AndroidTelemetryLaunchTest {
    private val directory = Files.createTempDirectory("vgls-telemetry").toFile()
    private val filesDir = File(directory, "files").apply { mkdir() }
    private val noBackupFilesDir = File(directory, "no_backup").apply { mkdir() }
    private val collector = TestCollector()

    @After
    fun tearDown() = collector.close()

    @Test
    fun `a build with an endpoint sends app_open, a screen_view and an error`() {
        val sent = collector.bodiesOfTwoLaunches(
            first = graph(collector.endpoint, consent = true),
            next = { graph(collector.endpoint, consent = true) },
            queue = File(noBackupFilesDir, "telemetry/queue.jsonl"),
            expected = listOf("screen_view", "\"Browse\"", "\"error\""),
        ) {
            telemetryReporter.telemetry.recordScreenView(VglsTelemetryScreen.Browse)
            hatchet.e("$PRIVATE_TEXT is never sent")
        }

        assertFalse(sent, PRIVATE_TEXT in sent)
    }

    @Test
    fun `a build without an endpoint sends nothing and keeps no queue`() {
        val silent = graph(TelemetryEndpoint(url = "", token = ""), consent = true)
        val sent = collector.bodiesOfOneLaunch(silent) { recordSomething() }

        assertEquals(emptyList<String>(), sent)
        assertFalse(File(noBackupFilesDir, "telemetry").exists())
    }

    @Test
    fun `unsent Events and crash files are kept out of backups`() {
        val application = FakeApplication(filesDir, noBackupFilesDir)

        val queue = AndroidTelemetryBindings.provideTelemetryPlatform(application, collector.endpoint).queuePath
        val crashes = AndroidTelemetryBindings.provideCrashDirectory(application).file

        assertEquals(File(noBackupFilesDir, "telemetry/queue.jsonl"), queue.toFile())
        assertEquals(File(noBackupFilesDir, "crashes"), crashes)
    }

    @Test
    fun `nothing is sent once the user has turned Telemetry off`() {
        val sent = collector.bodiesOfOneLaunch(graph(collector.endpoint, consent = false)) { recordSomething() }

        assertEquals(emptyList<String>(), sent)
    }

    @Test
    fun `a crash is kept before the handler that was there first runs, and sent once by the next launch`() {
        val crashDirectory = File(noBackupFilesDir, "crashes")
        val filesSeenByPrevious = mutableListOf<Int>()
        val seenByPrevious = mutableListOf<Throwable>()
        val crash = IllegalStateException(PRIVATE_TEXT)

        graph(collector.endpoint, consent = true).crashOver(
            previous = { _, throwable ->
                seenByPrevious += throwable
                filesSeenByPrevious += crashDirectory.list().orEmpty().size
            },
            crash = crash,
        )
        val sent = collector.bodiesAfterACrash(
            next = { graph(collector.endpoint, consent = true) },
            queue = File(noBackupFilesDir, "telemetry/queue.jsonl"),
        )

        assertEquals("Crashlytics' handler still gets the crash", listOf<Throwable>(crash), seenByPrevious)
        assertEquals("ours has written its file by then", listOf(1), filesSeenByPrevious)
        assertEquals(sent, 1, crashesIn(sent))
        assertTrue(sent, "IllegalStateException" in sent)
        assertFalse(sent, PRIVATE_TEXT in sent)
    }

    private fun VglsAppGraph.recordSomething() {
        telemetryReporter.telemetry.recordScreenView(VglsTelemetryScreen.Browse)
        hatchet.e(PRIVATE_TEXT)
    }

    /** The settings store is one per process, so each test sets the [consent] it needs. */
    private fun graph(endpoint: TelemetryEndpoint, consent: Boolean) = createGraphFactory<VglsAppGraph.Factory>()
        .create(FakeApplication(filesDir, noBackupFilesDir), AlwaysInForeground, APP_INFO, endpoint)
        .apply { telemetryConsent.setEnabled(consent) }

    private class FakeApplication(private val files: File, private val noBackupFiles: File) : Application() {
        override fun getApplicationContext(): Context = this

        /** The crash drain asks Android for this package's exits. */
        override fun getPackageName(): String = "com.vgleadsheets"

        override fun getFilesDir(): File = files

        override fun getNoBackupFilesDir(): File = noBackupFiles
    }

    private companion object {
        const val PRIVATE_TEXT = "Private text"
        val APP_INFO = AppInfo(
            isDebug = false,
            versionName = "test",
            versionCode = 1,
            buildTimeMs = null,
            buildBranch = "test",
        )
    }
}

package com.vgleadsheets.di

import android.app.Application
import android.content.Context
import coil3.util.Logger
import com.vgleadsheets.di.images.ImagesModule
import com.vgleadsheets.offline.AlwaysInForeground
import com.vgleadsheets.storage.common.di.StorageModule
import com.vgleadsheets.telemetry.VglsTelemetryScreen
import com.vgleadsheets.telemetry.fake.CrashLaunches
import com.vgleadsheets.telemetry.fake.NO_ENDPOINT
import com.vgleadsheets.telemetry.fake.bodiesOfOneLaunch
import com.vgleadsheets.telemetry.fake.bodiesOfTwoLaunches
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.crash.StoredCrashes
import net.sigmabeta.sage.telemetry.TelemetryEndpoint
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.testing.TestCollector
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.time.Duration.Companion.seconds

/** What the Android graph, started as `VglsApplication` starts it, sends to a collector. */
class AndroidTelemetryLaunchTest {
    private val directory = Files.createTempDirectory("vgls-telemetry").toFile()
    private val filesDir = File(directory, "files").apply { mkdir() }
    private val noBackupFilesDir = File(directory, "no_backup").apply { mkdir() }
    private val crashDirectory = File(noBackupFilesDir, "crashes")
    private val collector = TestCollector()
    private val storageScope = CoroutineScope(SupervisorJob())

    /** The apps' settings store. It is one per process, so it outlives a test. */
    private val storage = StorageModule.provideStorage(
        context = FakeApplication(filesDir, noBackupFilesDir),
        coroutineScope = storageScope,
        dispatchers = SageDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO, Dispatchers.IO),
        hatchet = RecordingHatchet(),
    )
    private val launches = CrashLaunches(
        collector = collector,
        queue = File(noBackupFilesDir, "telemetry/queue.jsonl"),
        graph = ::graph,
        marker = { runBlocking { storage.savedStringFlow(StoredCrashes.MARKER_KEY).first() } },
    )

    /** Each test starts as a new install does, without another test's crash marker. */
    @Before
    fun setUp() {
        storage.saveString(StoredCrashes.MARKER_KEY, "")
        runBlocking {
            withTimeout(10.seconds) { storage.savedStringFlow(StoredCrashes.MARKER_KEY).first { it == "" } }
        }
    }

    @After
    fun tearDown() {
        storageScope.cancel()
        collector.close()
    }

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
    fun `an image that fails to load is an error without its address or message`() {
        val sent = collector.bodiesOfTwoLaunches(
            first = graph(collector.endpoint, consent = true),
            next = { graph(collector.endpoint, consent = true) },
            queue = File(noBackupFilesDir, "telemetry/queue.jsonl"),
            expected = listOf("\"ImageLoading\""),
        ) {
            ImagesModule.provideCoilLogger(hatchet, telemetryReporter.analytics).log(
                tag = "RealImageLoader",
                level = Logger.Level.Error,
                message = "Failed - https://example.com/$PRIVATE_TEXT",
                throwable = IOException(PRIVATE_TEXT),
            )
        }

        assertFalse(sent, PRIVATE_TEXT in sent)
        assertFalse(sent, "example.com" in sent)
    }

    @Test
    fun `a build without an endpoint sends nothing and keeps no queue`() {
        val silent = graph(NO_ENDPOINT, consent = true)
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
            versionName = "1.2.3",
            versionCode = 1,
            buildTimeMs = null,
            buildBranch = "test",
        )
    }
}

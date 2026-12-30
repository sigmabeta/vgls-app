@file:OptIn(ExperimentalCoroutinesApi::class)

package com.vgleadsheets.telemetry.di

import com.vgleadsheets.telemetry.CatalogKind
import com.vgleadsheets.telemetry.VglsSetting
import com.vgleadsheets.telemetry.VglsTelemetryAction
import com.vgleadsheets.telemetry.VglsTelemetryScreen
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.engine.mock.toByteArray
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.logging.BluntHatchet
import net.sigmabeta.sage.telemetry.InstallIdStore
import net.sigmabeta.sage.telemetry.TelemetryDetail
import net.sigmabeta.sage.telemetry.TelemetryDevice
import net.sigmabeta.sage.telemetry.TelemetryEndpoint
import net.sigmabeta.sage.telemetry.TelemetryPlatform
import net.sigmabeta.sage.telemetry.TelemetryReporter
import net.sigmabeta.sage.telemetry.TelemetrySession
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeTelemetryConsent
import net.sigmabeta.sage.testing.single
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

/** What the app's Events look like in the request a collector receives. */
class VglsEventsTest {
    private val bodies = mutableListOf<String>()
    private var clientsMade = 0

    @Test
    fun aReportingBuildSendsTheAppsNameScreensAndActions() = runTest {
        val reporter = reporter(endpointUrl = "https://collector.example.com/v1/logs")
        VglsTelemetryScreen.SetlistDetail.let(reporter.telemetry::recordScreenView)
        reporter.telemetry.recordSearch(resultCount = 7, destination = VglsTelemetryScreen.Search)
        reporter.telemetry.recordAction(
            VglsTelemetryAction.FAVORITE_TOGGLED,
            TelemetryDetail.of(CatalogKind.SONG, true),
        )
        reporter.telemetry.recordAction(
            VglsTelemetryAction.SETTING_CHANGED,
            TelemetryDetail.of(VglsSetting.KEEP_SCREEN_ON, false),
        )

        reporter.start()
        advanceTimeBy(5.minutes)

        val sent = bodies.joinToString("\n")
        listOf(
            "\"vgls-app\"",
            "app_open",
            "screen_view",
            "\"SetlistDetail\"",
            "search_performed",
            "\"Search\"",
            "favorite_toggled",
            "\"song=on\"",
            "setting_changed",
            "\"keep_screen_on=off\"",
        ).forEach { assertContains(sent, it) }
    }

    @Test
    fun aBuildWithoutAnEndpointMakesNoClient() = runTest {
        val reporter = reporter(endpointUrl = "")
        reporter.start()
        reporter.telemetry.recordScreenView(VglsTelemetryScreen.Home)
        advanceTimeBy(5.minutes)

        assertEquals(0, clientsMade)
        assertEquals(emptyList(), bodies)
    }

    @Test
    fun nothingIsSentWithConsentOff() = runTest {
        val reporter = reporter(
            endpointUrl = "https://collector.example.com/v1/logs",
            consent = FakeTelemetryConsent(initial = false),
        )
        reporter.start()
        reporter.telemetry.recordScreenView(VglsTelemetryScreen.Home)
        advanceTimeBy(5.minutes)

        assertEquals(emptyList(), bodies)
    }

    private fun TestScope.reporter(
        endpointUrl: String,
        consent: FakeTelemetryConsent = FakeTelemetryConsent(),
    ): TelemetryReporter = VglsTelemetryBindings.provideTelemetryReporter(
        platform = VglsTelemetryPlatform(
            endpoint = TelemetryEndpoint(endpointUrl, "test-token"),
            device = TelemetryDevice(TelemetryPlatform.DESKTOP, osVersion = "", modelIdentifier = "", abi = ""),
            httpClient = {
                clientsMade++
                HttpClient(MockEngine) {
                    engine {
                        // Requests run on the test's virtual time too.
                        dispatcher = StandardTestDispatcher(testScheduler)
                        addHandler { request ->
                            bodies += request.body.toByteArray().decodeToString()
                            respondOk()
                        }
                    }
                }
            },
            fileSystem = FakeFileSystem(),
            queuePath = "/telemetry/queue.jsonl".toPath(),
        ),
        session = TelemetrySession(),
        installIdStore = InstallIdStore(FakeStorage()),
        consent = consent,
        appInfo = AppInfo(
            isDebug = false,
            versionName = "1.2.3",
            versionCode = 1,
            buildTimeMs = null,
            buildBranch = "main",
        ),
        scope = backgroundScope,
        dispatchers = SageDispatchers.single(StandardTestDispatcher(testScheduler)),
        hatchet = BluntHatchet(),
    )
}

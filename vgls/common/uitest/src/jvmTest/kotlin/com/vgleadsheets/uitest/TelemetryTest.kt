package com.vgleadsheets.uitest

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import com.vgleadsheets.uitest.harness.createTestAppGraph
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.engine.mock.toByteArray
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import net.sigmabeta.sage.telemetry.ScreenViewRecorder
import net.sigmabeta.sage.telemetry.TelemetryEndpoint
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

/**
 * What the real shell and features send to a collector. Each spec uses the app first and starts the reporter
 * last: its first request then carries everything recorded so far.
 */
class TelemetryTest {
    private val received = Channel<String>(Channel.UNLIMITED)

    private val graph = createTestAppGraph(
        endpoint = TelemetryEndpoint("https://collector.example.com/v1/logs", "test-token"),
        httpClient = {
            HttpClient(
                MockEngine { request ->
                    received.send(request.body.toByteArray().decodeToString())
                    respondOk()
                },
            )
        },
    )

    @Test
    fun sendsEachScreenOnceAndNothingOfTheUsersOwn() = runVglsUiTest(graph = graph) {
        waitForContent("Home")
        stay()
        val song = songWith { it.id > 0 }
        openSongDetail(song)
        stay()
        clickCta("Add to Favorites")
        waitForContent("Remove from Favorites")
        val (setlistId, entries) = saveSetlistWithEntries(song)
        runBlocking { graph.setlistRepository.rename(setlistId, SETLIST_NAME) }
        openSetlist(setlistId)
        waitForContent(SETLIST_NAME)
        stay()
        readEntry(song)
        awaitRoute("songs/viewer/setlist/$setlistId/${entries.single().id}")
        stay()
        goBack()
        waitForContent(SETLIST_NAME)
        stay()

        val body = requireNotNull(bodyOfFirstRequest())
        val expected = listOf("Home", "SongDetail", "SetlistDetail", "SetlistReader", "SetlistDetail")
        assertEquals(expected, screenViews(body), body)
        listOf("song_view", "favorite_toggled", "setlist_read").forEach { name ->
            assertEquals(1, body.countOf(name), "$name in $body")
        }
        assertContains(body, song.name)
        assertFalse(SETLIST_NAME in body, body)
        assertFalse("setlists/" in body || "viewer/setlist" in body, body)
    }

    @Test
    fun sendsHowManyResultsASearchHadAndNotWhatWasTyped() = runVglsUiTest(graph = graph) {
        clickWhenShown("Search")
        type(QUERY)
        waitForContent("Nothing found. Try a broader search?")
        stay()

        val body = requireNotNull(bodyOfFirstRequest())
        assertEquals(1, body.countOf("search_performed"), body)
        assertFalse(QUERY in body, body)
    }

    @Test
    fun aComposerIsOneViewHoweverOftenItsRowChanges() = runVglsUiTest(graph = graph) {
        val composer = runBlocking { graph.composerRepository.getAllComposers().first { it.isNotEmpty() } }.first()
        openLink("vgleadsheets://composers/${composer.id}")
        waitForContent("Add to Favorites")
        clickCta("Add to Favorites")
        waitForContent("Remove from Favorites")
        stay()

        val body = requireNotNull(bodyOfFirstRequest())
        assertEquals(1, body.countOf("composer_view"), body)
        assertContains(body, composer.name)
    }

    @Test
    fun aDeepLinkSendsOnlyTheScreenItOpens() = runVglsUiTest(graph = graph) {
        openLink("vgleadsheets://setlists")
        waitForContent("New Setlist")
        stay()

        assertEquals(listOf("Setlists"), screenViews(requireNotNull(bodyOfFirstRequest())))
    }

    @Test
    fun sendsNothingWithTelemetryOff() {
        graph.telemetryConsent.setEnabled(false)
        runVglsUiTest(graph = graph) {
            waitForContent("Home")
            stay()
            openSongDetail(songWith { it.id > 0 })
            stay()

            assertNull(bodyOfFirstRequest(timeoutSeconds = 2))
        }
    }

    /** Stays on the current screen for long enough that it counts as shown. */
    @OptIn(ExperimentalTestApi::class)
    private fun VglsUiTest.stay() {
        ui.mainClock.advanceTimeBy(ScreenViewRecorder.SETTLE_TIME.inWholeMilliseconds * 2)
        ui.waitForIdle()
    }

    @OptIn(ExperimentalTestApi::class)
    private fun VglsUiTest.type(text: String) {
        ui.onNode(hasSetTextAction()).performTextInput(text)
        ui.waitForIdle()
    }

    /** How many Events or actions are called [name]; an Event has its name in it three times. */
    private fun String.countOf(name: String): Int {
        val events = split(""""eventName":"$name"""").size - 1
        val actions = split("""{"key":"action","value":{"stringValue":"$name"}""").size - 1
        return events + actions
    }

    private fun bodyOfFirstRequest(timeoutSeconds: Int = 30): String? = runBlocking {
        withTimeout(30.seconds) { graph.telemetryConsent.enabled.first() }
        graph.telemetryReporter.start()
        withTimeoutOrNull(timeoutSeconds.seconds) { received.receive() }
    }

    /** The screens of the body's `screen_view` Events, in order. */
    private fun screenViews(body: String): List<String> = SCREEN_VIEW.findAll(body).map { it.groupValues[1] }.toList()

    private companion object {
        const val SETLIST_NAME = "Private Setlist name"
        const val QUERY = "private query"

        /** An `attributes` list has the Event's name and then its screen. */
        val SCREEN_VIEW = Regex(
            """"stringValue":"screen_view"\}\},\{"key":"screen","value":\{"stringValue":"(\w+)"""",
        )
    }
}

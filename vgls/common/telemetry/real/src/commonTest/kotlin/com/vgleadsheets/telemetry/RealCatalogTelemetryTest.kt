package com.vgleadsheets.telemetry

import net.sigmabeta.sage.analytics.http.TelemetryEvent
import net.sigmabeta.sage.analytics.http.TelemetryValue.Integer
import net.sigmabeta.sage.analytics.http.TelemetryValue.Text
import net.sigmabeta.sage.testing.FakeTelemetry
import kotlin.test.Test
import kotlin.test.assertEquals

/** The catalogue Events' names and attributes. Changing one splits its history. */
class RealCatalogTelemetryTest {
    private val telemetry = FakeTelemetry()
    private val catalog = RealCatalogTelemetry(telemetry)

    @Test
    fun eachViewIsOneEventWithItsPublicIdAndName() {
        catalog.recordSongView(id = 7L, name = "Theme", gameName = "Quest", part = "Bb")
        catalog.recordGameView(id = 8L, name = "Quest")
        catalog.recordComposerView(id = 9L, name = "Composer")

        assertEquals(
            listOf(
                TelemetryEvent(
                    "song_view",
                    attributes = mapOf(
                        "song_id" to Integer(7L),
                        "song_name" to Text("Theme"),
                        "game_name" to Text("Quest"),
                        "part" to Text("Bb"),
                    ),
                ),
                TelemetryEvent("game_view", attributes = mapOf("game_id" to Integer(8L), "game_name" to Text("Quest"))),
                TelemetryEvent(
                    "composer_view",
                    attributes = mapOf("composer_id" to Integer(9L), "composer_name" to Text("Composer")),
                ),
            ),
            recorded(),
        )
    }

    @Test
    fun aSongViewWithoutAPartSaysNothingAboutIt() {
        catalog.recordSongView(id = 7L, name = "Theme", gameName = "Quest", part = null)

        assertEquals(setOf("song_id", "song_name", "game_name"), recorded().single().attributes.keys)
    }

    private fun recorded() = telemetry.calls.map { (it as FakeTelemetry.Call.Recorded).event }
}

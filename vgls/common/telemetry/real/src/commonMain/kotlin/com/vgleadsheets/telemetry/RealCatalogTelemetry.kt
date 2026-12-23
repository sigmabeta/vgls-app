package com.vgleadsheets.telemetry

import net.sigmabeta.sage.analytics.http.TelemetryEvent
import net.sigmabeta.sage.analytics.http.TelemetryValue
import net.sigmabeta.sage.analytics.http.TelemetryValue.Integer
import net.sigmabeta.sage.analytics.http.TelemetryValue.Text
import net.sigmabeta.sage.telemetry.Telemetry

/** [CatalogTelemetry] over SAGE's [Telemetry], which checks consent. */
class RealCatalogTelemetry(private val telemetry: Telemetry) : CatalogTelemetry {
    override fun recordSongView(id: Long, name: String, gameName: String, part: String?) = record(
        "song_view",
        "song_id" to Integer(id),
        "song_name" to Text(name),
        "game_name" to Text(gameName),
        "part" to part?.let(::Text),
    )

    override fun recordGameView(id: Long, name: String) =
        record("game_view", "game_id" to Integer(id), "game_name" to Text(name))

    override fun recordComposerView(id: Long, name: String) =
        record("composer_view", "composer_id" to Integer(id), "composer_name" to Text(name))

    private fun record(eventName: String, vararg attributes: Pair<String, TelemetryValue?>) {
        val known = attributes.mapNotNull { (key, value) -> value?.let { key to it } }.toMap()
        telemetry.record(TelemetryEvent(eventName, attributes = known))
    }
}

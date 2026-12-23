package com.vgleadsheets.telemetry

/**
 * Records in **Telemetry** which entries of the public catalogue are opened: the only Events that carry names or ids.
 *
 * Pass only what the catalogue publishes. A Setlist's name or id, search text and anything else the user made or typed
 * must never go through here.
 */
interface CatalogTelemetry {
    /** `song_view`. [part] is the selected part's id in the catalogue, or null when it isn't known. */
    fun recordSongView(id: Long, name: String, gameName: String, part: String?)

    /** `game_view`. */
    fun recordGameView(id: Long, name: String)

    /** `composer_view`. */
    fun recordComposerView(id: Long, name: String)
}

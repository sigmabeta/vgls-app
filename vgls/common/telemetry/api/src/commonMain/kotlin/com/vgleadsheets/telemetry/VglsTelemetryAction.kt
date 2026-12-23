package com.vgleadsheets.telemetry

import net.sigmabeta.sage.telemetry.TelemetryAction

/**
 * The only actions the app reports. An action that is not an entry cannot be sent, and none says which **Song**, game,
 * composer or **Setlist** it was about.
 */
enum class VglsTelemetryAction(override val wireName: String) : TelemetryAction {
    /** The detail is `<kind>=on` or `<kind>=off`, with a [CatalogKind]. */
    FAVORITE_TOGGLED("favorite_toggled"),

    /** The detail is `<kind>=on` or `<kind>=off`, with a [CatalogKind]. */
    OFFLINE_TOGGLED("offline_toggled"),

    /** The detail is `with_song=on` when the Setlist was made for a Song, or `with_song=off`. */
    SETLIST_CREATED("setlist_created"),
    SETLIST_SONG_ADDED("setlist_song_added"),
    SETLIST_REORDERED("setlist_reordered"),
    SETLIST_ENTRY_REMOVED("setlist_entry_removed"),
    SETLIST_READ("setlist_read"),
    SETLIST_SHEET_SKIPPED("setlist_sheet_skipped"),
    SETLIST_DOWNLOAD_STARTED("setlist_download_started"),
    SETLIST_DOWNLOAD_CANCELLED("setlist_download_cancelled"),
    SETLIST_DOWNLOAD_RESUMED("setlist_download_resumed"),
    SETLIST_DOWNLOAD_STOPPED("setlist_download_stopped"),

    /** The detail is `<setting>=<value>`, with a [VglsSetting] and one of its closed set of values. */
    SETTING_CHANGED("setting_changed"),
}

/** What a favorite or offline mark is on. */
enum class CatalogKind { SONG, GAME, COMPOSER }

/** The name in a [VglsTelemetryAction.SETLIST_CREATED] detail. */
enum class SetlistDetail { WITH_SONG }

/** The settings a [VglsTelemetryAction.SETTING_CHANGED] can name, sent in lower case (`keep_screen_on`). */
enum class VglsSetting { THEME, SHEET_COLORS, KEEP_SCREEN_ON, SCROLL_FREELY, PART }

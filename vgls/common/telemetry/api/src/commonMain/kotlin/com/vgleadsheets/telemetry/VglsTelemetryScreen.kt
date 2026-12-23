package com.vgleadsheets.telemetry

/**
 * Every screen a `screen_view` or `search_performed` **Event** can name. SAGE sends an entry's simple class name, so
 * these names are the wire names: renaming one splits its history.
 *
 * They are separate from the app's routes so that nothing passed to Telemetry carries an argument: Setlist detail is
 * one entry, whichever **Setlist** it shows.
 */
sealed interface VglsTelemetryScreen {
    data object Home : VglsTelemetryScreen
    data object Browse : VglsTelemetryScreen
    data object Search : VglsTelemetryScreen
    data object Settings : VglsTelemetryScreen
    data object PartPicker : VglsTelemetryScreen
    data object GameDetail : VglsTelemetryScreen
    data object GameList : VglsTelemetryScreen
    data object ComposerDetail : VglsTelemetryScreen
    data object ComposerList : VglsTelemetryScreen
    data object SongViewer : VglsTelemetryScreen
    data object SetlistReader : VglsTelemetryScreen
    data object SongDetail : VglsTelemetryScreen
    data object SongList : VglsTelemetryScreen
    data object DifficultyList : VglsTelemetryScreen
    data object DifficultyValues : VglsTelemetryScreen
    data object TagList : VglsTelemetryScreen
    data object TagValues : VglsTelemetryScreen
    data object TagValueSongs : VglsTelemetryScreen
    data object Favorites : VglsTelemetryScreen
    data object Setlists : VglsTelemetryScreen
    data object SetlistDetail : VglsTelemetryScreen
    data object SetlistPicker : VglsTelemetryScreen
    data object Licenses : VglsTelemetryScreen
    data object Updates : VglsTelemetryScreen
    data object Offline : VglsTelemetryScreen
    data object OfflineUpdates : VglsTelemetryScreen
}

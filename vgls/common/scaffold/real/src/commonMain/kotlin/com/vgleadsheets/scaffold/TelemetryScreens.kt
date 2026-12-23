package com.vgleadsheets.scaffold

import com.vgleadsheets.nav.Destination
import com.vgleadsheets.telemetry.VglsTelemetryScreen

/** The name a `screen_view` gives this destination, or null for no screen. It has no argument, so no id can be sent. */
internal val Destination.telemetryScreen: VglsTelemetryScreen?
    get() = when (this) {
        Destination.HOME -> VglsTelemetryScreen.Home
        Destination.BROWSE -> VglsTelemetryScreen.Browse
        Destination.SEARCH -> VglsTelemetryScreen.Search
        Destination.MENU -> VglsTelemetryScreen.Settings
        Destination.PART_PICKER -> VglsTelemetryScreen.PartPicker
        Destination.GAME_DETAIL -> VglsTelemetryScreen.GameDetail
        Destination.GAMES_LIST -> VglsTelemetryScreen.GameList
        Destination.COMPOSER_DETAIL -> VglsTelemetryScreen.ComposerDetail
        Destination.COMPOSERS_LIST -> VglsTelemetryScreen.ComposerList
        Destination.SONG_VIEWER -> VglsTelemetryScreen.SongViewer
        Destination.SETLIST_READER -> VglsTelemetryScreen.SetlistReader
        Destination.SONG_DETAIL -> VglsTelemetryScreen.SongDetail
        Destination.SONGS_LIST -> VglsTelemetryScreen.SongList
        Destination.DIFFICULTY_LIST -> VglsTelemetryScreen.DifficultyList
        Destination.DIFFICULTY_VALUES_LIST -> VglsTelemetryScreen.DifficultyValues
        Destination.TAGS_LIST -> VglsTelemetryScreen.TagList
        Destination.TAGS_VALUES_LIST -> VglsTelemetryScreen.TagValues
        Destination.TAGS_VALUES_SONG_LIST -> VglsTelemetryScreen.TagValueSongs
        Destination.FAVORITES -> VglsTelemetryScreen.Favorites
        Destination.SETLISTS -> VglsTelemetryScreen.Setlists
        Destination.SETLIST_DETAIL -> VglsTelemetryScreen.SetlistDetail
        Destination.SETLIST_PICKER -> VglsTelemetryScreen.SetlistPicker
        Destination.LICENSES -> VglsTelemetryScreen.Licenses
        Destination.UPDATES -> VglsTelemetryScreen.Updates
        Destination.OFFLINE -> VglsTelemetryScreen.Offline
        Destination.OFFLINE_UPDATES -> VglsTelemetryScreen.OfflineUpdates
        Destination.NONE -> null
    }

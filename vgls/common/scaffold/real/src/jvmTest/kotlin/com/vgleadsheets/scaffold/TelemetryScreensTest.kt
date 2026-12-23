package com.vgleadsheets.scaffold

import com.vgleadsheets.nav.Destination
import org.junit.Assert.assertEquals
import org.junit.Test

/** The names Telemetry sends for the app's screens. Renaming one splits its history. */
class TelemetryScreensTest {
    @Test
    fun `every destination has its own pinned name`() {
        assertEquals(
            mapOf(
                Destination.HOME to "Home",
                Destination.BROWSE to "Browse",
                Destination.SEARCH to "Search",
                Destination.MENU to "Settings",
                Destination.PART_PICKER to "PartPicker",
                Destination.GAME_DETAIL to "GameDetail",
                Destination.GAMES_LIST to "GameList",
                Destination.COMPOSER_DETAIL to "ComposerDetail",
                Destination.COMPOSERS_LIST to "ComposerList",
                Destination.SONG_VIEWER to "SongViewer",
                Destination.SETLIST_READER to "SetlistReader",
                Destination.SONG_DETAIL to "SongDetail",
                Destination.SONGS_LIST to "SongList",
                Destination.DIFFICULTY_LIST to "DifficultyList",
                Destination.DIFFICULTY_VALUES_LIST to "DifficultyValues",
                Destination.TAGS_LIST to "TagList",
                Destination.TAGS_VALUES_LIST to "TagValues",
                Destination.TAGS_VALUES_SONG_LIST to "TagValueSongs",
                Destination.FAVORITES to "Favorites",
                Destination.SETLISTS to "Setlists",
                Destination.SETLIST_DETAIL to "SetlistDetail",
                Destination.SETLIST_PICKER to "SetlistPicker",
                Destination.LICENSES to "Licenses",
                Destination.UPDATES to "Updates",
                Destination.OFFLINE to "Offline",
                Destination.OFFLINE_UPDATES to "OfflineUpdates",
                Destination.NONE to null,
            ),
            Destination.entries.associateWith { destination -> destination.telemetryScreen?.let { it::class.simpleName } },
        )
    }
}

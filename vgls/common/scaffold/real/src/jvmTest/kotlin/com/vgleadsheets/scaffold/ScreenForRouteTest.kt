package com.vgleadsheets.scaffold

import com.vgleadsheets.nav.Destination
import com.vgleadsheets.nav.VglsRouteCodec
import net.sigmabeta.sage.nav.ArgType
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenForRouteTest {
    /**
     * Expected screen for every destination's route builder. Closed set: [everyDestinationIsCovered]
     * fails when a destination is added without an entry here.
     */
    private val expected: Map<Destination, VglsScreen> = mapOf(
        Destination.HOME to HomeScreen,
        Destination.BROWSE to BrowseScreen,
        Destination.SEARCH to SearchNavScreen,
        Destination.MENU to MenuScreen,
        Destination.PART_PICKER to PartsScreen,
        Destination.GAME_DETAIL to GameDetailScreen(7),
        Destination.GAMES_LIST to GamesListScreen,
        Destination.COMPOSER_DETAIL to ComposerDetailScreen(7),
        Destination.COMPOSERS_LIST to ComposersListScreen,
        Destination.SONG_VIEWER to ViewerNavScreen(7, 9),
        Destination.SETLIST_READER to SetlistReaderNavScreen(7, 9),
        Destination.SONG_DETAIL to SongDetailScreen(7),
        Destination.SONGS_LIST to SongsListScreen,
        Destination.DIFFICULTY_LIST to DifficultyListScreen,
        Destination.DIFFICULTY_VALUES_LIST to DifficultyValuesScreen(7),
        Destination.TAGS_LIST to TagsListScreen,
        Destination.TAGS_VALUES_LIST to TagValuesScreen(7),
        Destination.TAGS_VALUES_SONG_LIST to TagValueSongsScreen(7),
        Destination.FAVORITES to FavoritesScreen,
        Destination.SETLISTS to SetlistsScreen(),
        Destination.SETLIST_DETAIL to SetlistScreen(7),
        Destination.SETLIST_PICKER to SetlistsScreen(7),
        Destination.LICENSES to LicensesNavScreen,
        Destination.UPDATES to UpdatesScreen,
        Destination.OFFLINE to OfflineScreen,
        Destination.OFFLINE_UPDATES to OfflineUpdatesScreen,
    )

    @Test
    fun everyDestinationIsCovered() {
        assertEquals(Destination.entries.toSet() - Destination.NONE, expected.keys)
    }

    @Test
    fun everyDestinationRouteBuildsItsScreen() {
        expected.forEach { (destination, screen) ->
            val route = routeFor(destination)
            assertEquals("screen for $destination via $route", screen, screenForDecoded(route))
        }
    }

    @Test
    fun decodedArgsKeepTheirValues() {
        assertEquals(ViewerNavScreen(7, 0), screenForDecoded("songs/viewer/007/0"))
        assertEquals(SetlistReaderNavScreen(7, 9), screenForDecoded("songs/viewer/setlist/007/009"))
        assertEquals(GameDetailScreen(7), screenForDecoded("games/007"))
    }

    @Test
    fun routesWithNoScreenThrow() {
        val route = "none"
        try {
            screenForDecoded(route)
            throw AssertionError("Expected $route to have no screen")
        } catch (expected: IllegalStateException) {
            assertEquals("No Voyager screen for route: $route", expected.message)
        }
    }

    private fun screenForDecoded(route: String): VglsScreen {
        val decoded = VglsRouteCodec.decode(route) ?: error("Route does not decode: $route")
        return screenForRoute(decoded)
    }

    private fun routeFor(destination: Destination): String = when (destination) {
        Destination.NONE -> Destination.NONE.noArgs()

        else -> when (destination.argType) {
            ArgType.NONE -> destination.noArgs()
            ArgType.LONG -> destination.forId(7)
            else -> destination.forTwoArgs(7, 9)
        }
    }
}

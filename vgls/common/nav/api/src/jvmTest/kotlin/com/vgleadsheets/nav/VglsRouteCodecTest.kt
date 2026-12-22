package com.vgleadsheets.nav

import net.sigmabeta.sage.nav.ArgType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VglsRouteCodecTest {
    /**
     * Canonical route string and typed route for every destination. Closed set: [everyDestinationIsCovered]
     * fails when a destination is added without an entry here.
     */
    private val routes: Map<Destination, Pair<String, VglsRoute>> = mapOf(
        Destination.HOME to ("home" to VglsRoute.NoArgs(Destination.HOME)),
        Destination.BROWSE to ("browse" to VglsRoute.NoArgs(Destination.BROWSE)),
        Destination.SEARCH to ("search" to VglsRoute.NoArgs(Destination.SEARCH)),
        Destination.MENU to ("menu" to VglsRoute.NoArgs(Destination.MENU)),
        Destination.PART_PICKER to ("parts" to VglsRoute.NoArgs(Destination.PART_PICKER)),
        Destination.GAME_DETAIL to ("games/7" to VglsRoute.WithId(Destination.GAME_DETAIL, 7)),
        Destination.GAMES_LIST to ("games" to VglsRoute.NoArgs(Destination.GAMES_LIST)),
        Destination.COMPOSER_DETAIL to ("composers/7" to VglsRoute.WithId(Destination.COMPOSER_DETAIL, 7)),
        Destination.COMPOSERS_LIST to ("composers" to VglsRoute.NoArgs(Destination.COMPOSERS_LIST)),
        Destination.SONG_VIEWER to
            ("songs/viewer/7/9" to VglsRoute.WithTwoArgs(Destination.SONG_VIEWER, 7, 9)),
        Destination.SETLIST_READER to
            ("songs/viewer/setlist/7/9" to VglsRoute.WithTwoArgs(Destination.SETLIST_READER, 7, 9)),
        Destination.SONG_DETAIL to ("songs/7" to VglsRoute.WithId(Destination.SONG_DETAIL, 7)),
        Destination.SONGS_LIST to ("songs" to VglsRoute.NoArgs(Destination.SONGS_LIST)),
        Destination.DIFFICULTY_LIST to ("difficulties" to VglsRoute.NoArgs(Destination.DIFFICULTY_LIST)),
        Destination.DIFFICULTY_VALUES_LIST to
            ("difficulties/7" to VglsRoute.WithId(Destination.DIFFICULTY_VALUES_LIST, 7)),
        Destination.TAGS_LIST to ("tags" to VglsRoute.NoArgs(Destination.TAGS_LIST)),
        Destination.TAGS_VALUES_LIST to ("tags/7" to VglsRoute.WithId(Destination.TAGS_VALUES_LIST, 7)),
        Destination.TAGS_VALUES_SONG_LIST to
            ("tags/value/7" to VglsRoute.WithId(Destination.TAGS_VALUES_SONG_LIST, 7)),
        Destination.FAVORITES to ("favorites" to VglsRoute.NoArgs(Destination.FAVORITES)),
        Destination.SETLISTS to ("setlists" to VglsRoute.NoArgs(Destination.SETLISTS)),
        Destination.SETLIST_DETAIL to ("setlists/7" to VglsRoute.WithId(Destination.SETLIST_DETAIL, 7)),
        Destination.SETLIST_PICKER to ("setlists/pick/7" to VglsRoute.WithId(Destination.SETLIST_PICKER, 7)),
        Destination.LICENSES to ("licenses" to VglsRoute.NoArgs(Destination.LICENSES)),
        Destination.UPDATES to ("updates" to VglsRoute.NoArgs(Destination.UPDATES)),
        Destination.OFFLINE to ("offline" to VglsRoute.NoArgs(Destination.OFFLINE)),
        Destination.OFFLINE_UPDATES to ("offline/updates" to VglsRoute.NoArgs(Destination.OFFLINE_UPDATES)),
        Destination.NONE to ("none" to VglsRoute.NoArgs(Destination.NONE)),
    )

    @Test
    fun everyDestinationIsCovered() {
        assertEquals(Destination.entries.toSet(), routes.keys)
    }

    @Test
    fun routeBuildersDecodeAndReencodeCanonically() {
        routes.forEach { (destination, expected) ->
            val (route, typed) = expected
            assertEquals("decode $route", typed, VglsRouteCodec.decode(route))
            assertEquals("encode $route", route, VglsRouteCodec.encode(typed))
            assertEquals("render $route", route, typed.render())
        }
    }

    @Test
    fun builderHelpersRoundTripEveryRoute() {
        Destination.entries.forEach { destination ->
            val built = when (destination.argType) {
                ArgType.NONE -> destination.noArgs()
                ArgType.LONG -> destination.forId(7)
                ArgType.TWO -> destination.forTwoArgs(7, 9)
                else -> error("Unhandled arg type ${destination.argType} for $destination")
            }
            val expected = routes.getValue(destination)
            assertEquals("builder route for $destination", expected.first, built)
            assertEquals("decode builder route for $destination", expected.second, VglsRouteCodec.decode(built))
            assertEquals("encode builder route for $destination", built, VglsRouteCodec.encode(expected.second))
            assertEquals("render builder route for $destination", built, expected.second.render())
        }
    }

    @Test
    fun builderHelpersRejectRoutesWithNoUrl() {
        listOf(
            { Destination.GAME_DETAIL.forId(0) },
            { Destination.SONG_VIEWER.forTwoArgs(7, -1) },
            { Destination.HOME.forId(1) },
        ).forEach { build ->
            try {
                val built = build()
                throw AssertionError("Expected a route with no URL, but built $built")
            } catch (expected: IllegalStateException) {
                assertEquals("Route has no URL", expected.message?.substringBefore(':'))
            }
        }
    }

    @Test
    fun leadingZerosDecodeAndReencodeCanonically() {
        assertEquals(VglsRoute.WithId(Destination.GAME_DETAIL, 7), VglsRouteCodec.decode("games/007"))
        assertEquals("games/7", VglsRouteCodec.encode(VglsRoute.WithId(Destination.GAME_DETAIL, 7)))
        assertEquals(
            VglsRoute.WithTwoArgs(Destination.SONG_VIEWER, 7, 9),
            VglsRouteCodec.decode("songs/viewer/007/009"),
        )
        assertEquals(
            "songs/viewer/7/9",
            VglsRouteCodec.encode(VglsRoute.WithTwoArgs(Destination.SONG_VIEWER, 7, 9)),
        )
        assertEquals(
            VglsRoute.WithTwoArgs(Destination.SETLIST_READER, 7, 9),
            VglsRouteCodec.decode("songs/viewer/setlist/007/009"),
        )
        assertEquals(
            "songs/viewer/setlist/7/9",
            VglsRouteCodec.encode(VglsRoute.WithTwoArgs(Destination.SETLIST_READER, 7, 9)),
        )
    }

    @Test
    fun boundsAreEnforced() {
        assertEquals(
            VglsRoute.WithId(Destination.GAME_DETAIL, Long.MAX_VALUE),
            VglsRouteCodec.decode("games/9223372036854775807"),
        )
        assertNull(VglsRouteCodec.decode("games/9223372036854775808"))
        assertEquals(
            VglsRoute.WithTwoArgs(Destination.SONG_VIEWER, 7, Int.MAX_VALUE.toLong()),
            VglsRouteCodec.decode("songs/viewer/7/2147483647"),
        )
        assertNull(VglsRouteCodec.decode("songs/viewer/7/2147483648"))
        assertEquals(
            VglsRoute.WithTwoArgs(Destination.SETLIST_READER, 7, Long.MAX_VALUE),
            VglsRouteCodec.decode("songs/viewer/setlist/7/9223372036854775807"),
        )
    }

    @Test
    fun encodingRefusesOutOfRangeOrMismatchedRoutes() {
        assertNull(VglsRouteCodec.encode(VglsRoute.WithId(Destination.GAME_DETAIL, 0)))
        assertNull(VglsRouteCodec.encode(VglsRoute.WithId(Destination.GAME_DETAIL, -1)))
        assertNull(VglsRouteCodec.encode(VglsRoute.WithTwoArgs(Destination.SONG_VIEWER, 7, -1)))
        assertNull(VglsRouteCodec.encode(VglsRoute.WithTwoArgs(Destination.SONG_VIEWER, 7, Int.MAX_VALUE + 1L)))
        assertNull(VglsRouteCodec.encode(VglsRoute.WithTwoArgs(Destination.SETLIST_READER, 0, 9)))
        assertNull(VglsRouteCodec.encode(VglsRoute.WithId(Destination.HOME, 7)))
        assertNull(VglsRouteCodec.encode(VglsRoute.NoArgs(Destination.GAME_DETAIL)))
    }

    @Test
    fun malformedRouteStringsYieldNothing() {
        listOf(
            "",
            "/home",
            "/games/7",
            "home/",
            "home/1",
            "games/abc",
            "games/0",
            "games/-1",
            "games/+1",
            "games/1.5",
            "games/ 7",
            "games/7 ",
            "games/7?x=1",
            "games/7#top",
            "games//7",
            "games/7/extra",
            "nowhere",
            "songs/viewer",
            "songs/viewer/7",
            "songs/viewer/7/9/1",
            "songs/viewer/setlist",
            "songs/viewer/setlist/7",
            "songs/viewer/0/1",
            "songs/viewer/7/-1",
        ).forEach { assertNull(it, VglsRouteCodec.decode(it)) }
    }
}

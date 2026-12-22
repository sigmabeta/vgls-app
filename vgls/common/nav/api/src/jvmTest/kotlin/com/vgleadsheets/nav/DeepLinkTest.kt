package com.vgleadsheets.nav

import net.sigmabeta.sage.nav.ArgType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DeepLinkTest {
    /**
     * Link text for every destination, or null for those a link cannot open. Closed set:
     * [everyDestinationIsLinkableOrJustified] fails when a destination is added without an entry.
     */
    private val linkTextFor: Map<Destination, String?> = mapOf(
        Destination.HOME to "home",
        Destination.BROWSE to "browse",
        Destination.SEARCH to "search",
        Destination.MENU to "menu",
        Destination.PART_PICKER to "parts",
        Destination.GAME_DETAIL to "games/7",
        Destination.GAMES_LIST to "games",
        Destination.COMPOSER_DETAIL to "composers/7",
        Destination.COMPOSERS_LIST to "composers",
        Destination.SONG_VIEWER to "songs/viewer/7/9",
        // Its Setlist and entry ids exist only on this device.
        Destination.SETLIST_READER to null,
        Destination.SONG_DETAIL to "songs/7",
        Destination.SONGS_LIST to "songs",
        Destination.DIFFICULTY_LIST to "difficulties",
        Destination.DIFFICULTY_VALUES_LIST to "difficulties/7",
        Destination.TAGS_LIST to "tags",
        Destination.TAGS_VALUES_LIST to "tags/7",
        Destination.TAGS_VALUES_SONG_LIST to "tags/value/7",
        Destination.FAVORITES to "favorites",
        Destination.SETLISTS to "setlists",
        Destination.SETLIST_DETAIL to "setlists/7",
        Destination.SETLIST_PICKER to "setlists/pick/7",
        Destination.LICENSES to "licenses",
        Destination.UPDATES to "updates",
        Destination.OFFLINE to "offline",
        Destination.OFFLINE_UPDATES to "offline/updates",
        // A "nowhere" marker, not a screen: there is nothing to open.
        Destination.NONE to null,
    )

    private fun renderedLink(text: String): String? = DeepLink.parse(text)?.render()

    @Test
    fun everyDestinationIsLinkableOrJustified() {
        assertEquals(Destination.entries.toSet(), linkTextFor.keys)
        assertEquals(linkTextFor.filterValues { it != null }.keys, DeepLink.linkable)
    }

    @Test
    fun everyLinkableDestinationParsesToItsRoute() {
        linkTextFor.forEach { (dest, route) ->
            if (route != null) {
                val parsed = DeepLink.parse("vgleadsheets://$route")
                assertEquals("destination for $dest", dest, parsed?.destination)
                assertEquals("link for $dest", route, parsed?.render())
            }
        }
    }

    @Test
    fun routeBuildersRoundTrip() {
        DeepLink.linkable.forEach { dest ->
            val route = when (dest.argType) {
                ArgType.NONE -> dest.noArgs()
                ArgType.LONG -> dest.forId(42)
                else -> dest.forTwoArgs(42, 0)
            }
            val parsed = DeepLink.parse("vgleadsheets://$route")
            assertEquals("destination for $dest", dest, parsed?.destination)
            assertEquals("round trip for $dest", route, parsed?.render())
        }
    }

    @Test
    fun routeBuildersKeepTheCurrentLinkStrings() {
        linkTextFor.forEach { (dest, current) ->
            if (current != null) {
                val built = when (dest.argType) {
                    ArgType.NONE -> dest.noArgs()
                    ArgType.LONG -> dest.forId(7)
                    ArgType.TWO -> dest.forTwoArgs(7, 9)
                    else -> error("Unhandled arg type ${dest.argType} for $dest")
                }
                assertEquals("route for $dest", current, built)
            }
        }
    }

    @Test
    fun parseReturnsTypedRoutes() {
        assertEquals(VglsRoute.NoArgs(Destination.HOME), DeepLink.parse("vgleadsheets://home"))
        assertEquals(VglsRoute.WithId(Destination.GAME_DETAIL, 7), DeepLink.parse("vgleadsheets://games/7"))
        assertEquals(
            VglsRoute.WithTwoArgs(Destination.SONG_VIEWER, 7, 0),
            DeepLink.parse("vgleadsheets://songs/viewer/7/0"),
        )
    }

    @Test
    fun noneIsNotATarget() {
        assertNull(DeepLink.parse("vgleadsheets://none"))
    }

    @Test
    fun schemeIsCaseInsensitiveButRouteIsNot() {
        assertEquals("games/7", renderedLink("VGLeadSheets://games/7"))
        assertEquals("home", renderedLink("VGLEADSHEETS://home"))
        assertNull(DeepLink.parse("vgleadsheets://Games/7"))
    }

    @Test
    fun otherSchemesYieldNothing() {
        listOf(
            "https://games/7",
            "http://www.vgleadsheets.com/games/7",
            "vgleadsheets:games/7",
            "vgleadsheets:/games/7",
            "xvgleadsheets://games/7",
            "games/7",
            "",
            "vgleadsheets",
        ).forEach { assertNull(it, DeepLink.parse(it)) }
    }

    @Test
    fun unknownOrIncompleteRoutesYieldNothing() {
        listOf(
            "vgleadsheets://",
            "vgleadsheets://nowhere",
            "vgleadsheets://games/7/extra",
            "vgleadsheets://home/1",
            "vgleadsheets://songs/viewer",
            "vgleadsheets://songs/viewer/7",
            "vgleadsheets://songs/viewer/7/9/1",
            "vgleadsheets://tags/value",
            "vgleadsheets://tags/value/7/1",
            "vgleadsheets://offline/updates/1",
        ).forEach { assertNull(it, DeepLink.parse(it)) }
    }

    @Test
    fun malformedIdsYieldNothing() {
        listOf(
            "vgleadsheets://games/abc",
            "vgleadsheets://games/0",
            "vgleadsheets://games/-1",
            "vgleadsheets://games/+1",
            "vgleadsheets://games/1.5",
            "vgleadsheets://games/ 7",
            "vgleadsheets://games/7 ",
            "vgleadsheets://games/9223372036854775808",
            "vgleadsheets://games/99999999999999999999",
            "vgleadsheets://games/٧",
            "vgleadsheets://songs/viewer/abc/1",
            "vgleadsheets://songs/viewer/7/abc",
            "vgleadsheets://songs/viewer/7/-1",
            "vgleadsheets://songs/viewer/7/2147483648",
            "vgleadsheets://songs/viewer/0/1",
        ).forEach { assertNull(it, DeepLink.parse(it)) }
    }

    @Test
    fun largestLongIdIsAccepted() {
        assertEquals(
            VglsRoute.WithId(Destination.GAME_DETAIL, Long.MAX_VALUE),
            DeepLink.parse("vgleadsheets://games/9223372036854775807"),
        )
        assertEquals("games/9223372036854775807", renderedLink("vgleadsheets://games/9223372036854775807"))
    }

    @Test
    fun idsAreRenderedCanonically() {
        assertEquals(VglsRoute.WithId(Destination.GAME_DETAIL, 7), DeepLink.parse("vgleadsheets://games/007"))
        assertEquals("games/7", renderedLink("vgleadsheets://games/007"))
    }

    @Test
    fun viewerPageMayBeZero() {
        assertEquals(
            VglsRoute.WithTwoArgs(Destination.SONG_VIEWER, 7, 0),
            DeepLink.parse("vgleadsheets://songs/viewer/7/0"),
        )
        assertEquals("songs/viewer/7/0", renderedLink("vgleadsheets://songs/viewer/7/0"))
    }

    @Test
    fun theSetlistReaderCannotBeLinkedOrMistakenForTheViewer() {
        listOf(
            "vgleadsheets://songs/viewer/setlist/7/9",
            "vgleadsheets://songs/viewer/setlist/7",
            "vgleadsheets://songs/viewer/setlist",
        ).forEach { assertNull(it, DeepLink.parse(it)) }
    }

    @Test
    fun queryFragmentEmptySegmentsAndWhitespaceYieldNothing() {
        listOf(
            "vgleadsheets://games/7?x=1",
            "vgleadsheets://games?x=1",
            "vgleadsheets://games/7#top",
            "vgleadsheets://games/",
            "vgleadsheets://games//7",
            "vgleadsheets:///games/7",
            "vgleadsheets://games /7",
            "vgleadsheets://home\n",
            " vgleadsheets://home",
        ).forEach { assertNull(it, DeepLink.parse(it)) }
    }
}

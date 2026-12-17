package com.vgleadsheets.nav

import net.sigmabeta.sage.common.routeurl.DeepLinkParser
import net.sigmabeta.sage.common.routeurl.DeepLinkPolicy
import net.sigmabeta.sage.common.routeurl.EmptySegmentPolicy
import net.sigmabeta.sage.common.routeurl.FragmentPolicy
import net.sigmabeta.sage.common.routeurl.QueryPolicy
import net.sigmabeta.sage.common.routeurl.TrailingSlashPolicy
import net.sigmabeta.sage.common.routeurl.WhitespacePolicy

/**
 * Turns link text (`vgleadsheets://<route>`) into the app's typed [VglsRoute], or nothing, using
 * SAGE's shared [DeepLinkParser] over [VglsRouteCodec].
 *
 * The text after the scheme is a [Destination] route, so a link can open exactly the screens an
 * in-app route string can. The parser takes the raw string rather than a platform URI: in
 * `vgleadsheets://games/7` "games" is the URI authority, which platform parsers treat differently.
 *
 * Policy:
 * - The scheme matches case-insensitively; the route is case-sensitive, like route strings elsewhere.
 * - Query strings, fragments, empty segments (including a trailing slash), whitespace and extra
 *   segments are rejected rather than ignored.
 * - A first id must be a positive decimal number that fits in a Long; a viewer page is a decimal
 *   number from 0 that fits in an Int (it is a page index). No signs, no overflow.
 * - Ids are re-rendered from their parsed value, so `games/007` yields `games/7`.
 */
object DeepLink {
    const val SCHEME = "vgleadsheets"

    /**
     * Destinations a link cannot open. [Destination.NONE] is a "nowhere" marker, not a screen; the
     * viewer needs both of its arguments, which its own entry in [linkable] covers. The Setlist
     * reader names a Setlist and an entry by ids that exist only on this device.
     */
    private val notLinkable = setOf(Destination.NONE, Destination.SETLIST_READER)

    /** Every destination that can be the target of a link. */
    val linkable: Set<Destination> = Destination.entries.filterNot { it in notLinkable }.toSet()

    private val parser = DeepLinkParser(
        codec = VglsRouteCodec.routeUrlCodec,
        policy = DeepLinkPolicy(
            scheme = SCHEME,
            allowBarePath = false,
            query = QueryPolicy.Reject,
            fragment = FragmentPolicy.Reject,
            trailingSlash = TrailingSlashPolicy.Reject,
            emptySegments = EmptySegmentPolicy.Reject,
            whitespace = WhitespacePolicy.Reject,
            linkable = { it.destination in linkable },
        ),
    )

    /** The typed route for [text], or null when [text] is not a link to a known screen. */
    fun parse(text: String): VglsRoute? = parser.parse(text)
}

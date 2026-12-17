package com.vgleadsheets.nav

import net.sigmabeta.sage.common.routeurl.AbsoluteUrlPolicy
import net.sigmabeta.sage.common.routeurl.EmptySegmentPolicy
import net.sigmabeta.sage.common.routeurl.FragmentPolicy
import net.sigmabeta.sage.common.routeurl.NonNegativeIntArg
import net.sigmabeta.sage.common.routeurl.PositiveLongArg
import net.sigmabeta.sage.common.routeurl.QueryPolicy
import net.sigmabeta.sage.common.routeurl.RouteRule
import net.sigmabeta.sage.common.routeurl.RouteUrlCodec
import net.sigmabeta.sage.common.routeurl.RouteUrlOptions
import net.sigmabeta.sage.common.routeurl.TrailingSlashPolicy
import net.sigmabeta.sage.common.routeurl.WhitespacePolicy
import net.sigmabeta.sage.common.routeurl.routePattern
import net.sigmabeta.sage.nav.ArgType

/** A typed route: a [Destination] plus the arguments its [ArgType] requires. */
sealed interface VglsRoute {
    val destination: Destination

    /** The app route string for this route, or null when the route cannot be rendered. */
    fun render(): String? = VglsRouteCodec.encode(this)

    /** A destination with no arguments ([ArgType.NONE]). */
    data class NoArgs(override val destination: Destination) : VglsRoute

    /** A destination with one positive Long id ([ArgType.LONG]). */
    data class WithId(override val destination: Destination, val id: Long) : VglsRoute

    /**
     * A destination with two arguments ([ArgType.TWO]): for [Destination.SONG_VIEWER] a song id and
     * a zero-based page, for [Destination.SETLIST_READER] a Setlist id and an entry id.
     */
    data class WithTwoArgs(
        override val destination: Destination,
        val firstArg: Long,
        val secondArg: Long,
    ) : VglsRoute
}

/**
 * The app's route table on SAGE's shared [RouteUrlCodec]: rules are generated from
 * [Destination.destName] and [Destination.argType], so the destination enum stays the single route
 * definition and one pure codec parses both in-app route strings and deep links.
 *
 * Route strings are unrooted (`games/7`), while SAGE's codec works on rooted paths (`/games/7`), so
 * [decode] adds and [encode] removes the leading slash. The URL policies are strict: absolute URLs,
 * queries, fragments, trailing slashes, empty segments and whitespace are rejected. `STRING`
 * arguments have no URL rule.
 */
object VglsRouteCodec {
    private const val FIRST_ARG = "first"
    private const val SECOND_ARG = "second"

    private val codec = RouteUrlCodec<VglsRoute>(
        rules = Destination.entries.mapNotNull(::ruleFor),
        options = RouteUrlOptions(
            absoluteUrls = AbsoluteUrlPolicy.Reject,
            query = QueryPolicy.Reject,
            fragment = FragmentPolicy.Reject,
            trailingSlash = TrailingSlashPolicy.Reject,
            emptySegments = EmptySegmentPolicy.Reject,
            whitespace = WhitespacePolicy.Reject,
        ),
    )

    internal val routeUrlCodec: RouteUrlCodec<VglsRoute> get() = codec

    /** The canonical app route string for [route], or null when it has no URL form. */
    fun encode(route: VglsRoute): String? = codec.encode(route)?.removePrefix("/")

    /** The typed route for an app route string such as `games/7`, or null when it is not one. */
    fun decode(route: String): VglsRoute? = if (route.startsWith("/")) {
        null
    } else {
        codec.decodeRoute("/$route")
    }

    private fun ruleFor(destination: Destination): RouteRule<VglsRoute>? {
        val literals = destination.destName.split('/')
        return when (destination.argType) {
            ArgType.NONE -> noArgsRule(destination, literals)
            ArgType.LONG -> longRule(destination, literals)
            ArgType.TWO -> twoArgsRule(destination, literals)
            ArgType.STRING -> null
        }
    }

    private fun noArgsRule(destination: Destination, literals: List<String>): RouteRule<VglsRoute> =
        RouteRule(
            pattern = routePattern { literals.forEach { literal(it) } },
            encode = { route ->
                if (route is VglsRoute.NoArgs && route.destination == destination) {
                    emptyMap<String, Any?>()
                } else {
                    null
                }
            },
            decode = { VglsRoute.NoArgs(destination) },
        )

    private fun longRule(destination: Destination, literals: List<String>): RouteRule<VglsRoute> =
        RouteRule(
            pattern = routePattern {
                literals.forEach { literal(it) }
                arg(FIRST_ARG, PositiveLongArg)
            },
            encode = { route ->
                if (route is VglsRoute.WithId && route.destination == destination) {
                    mapOf(FIRST_ARG to route.id)
                } else {
                    null
                }
            },
            decode = { values ->
                values.long(FIRST_ARG)?.let { VglsRoute.WithId(destination, it) }
            },
        )

    private fun twoArgsRule(destination: Destination, literals: List<String>): RouteRule<VglsRoute> =
        if (destination == Destination.SONG_VIEWER) {
            viewerRule(destination, literals)
        } else {
            idArgsRule(destination, literals)
        }

    private fun viewerRule(destination: Destination, literals: List<String>): RouteRule<VglsRoute> =
        RouteRule(
            pattern = routePattern {
                literals.forEach { literal(it) }
                arg(FIRST_ARG, PositiveLongArg)
                arg(SECOND_ARG, NonNegativeIntArg)
            },
            encode = { route ->
                if (route is VglsRoute.WithTwoArgs &&
                    route.destination == destination &&
                    route.secondArg in 0..Int.MAX_VALUE
                ) {
                    mapOf(FIRST_ARG to route.firstArg, SECOND_ARG to route.secondArg.toInt())
                } else {
                    null
                }
            },
            decode = { values ->
                val id = values.long(FIRST_ARG)
                val page = values.int(SECOND_ARG)
                if (id != null && page != null) {
                    VglsRoute.WithTwoArgs(destination, id, page.toLong())
                } else {
                    null
                }
            },
        )

    private fun idArgsRule(destination: Destination, literals: List<String>): RouteRule<VglsRoute> =
        RouteRule(
            pattern = routePattern {
                literals.forEach { literal(it) }
                arg(FIRST_ARG, PositiveLongArg)
                arg(SECOND_ARG, PositiveLongArg)
            },
            encode = { route ->
                if (route is VglsRoute.WithTwoArgs && route.destination == destination) {
                    mapOf(FIRST_ARG to route.firstArg, SECOND_ARG to route.secondArg)
                } else {
                    null
                }
            },
            decode = { values ->
                val first = values.long(FIRST_ARG)
                val second = values.long(SECOND_ARG)
                if (first != null && second != null) {
                    VglsRoute.WithTwoArgs(destination, first, second)
                } else {
                    null
                }
            },
        )
}

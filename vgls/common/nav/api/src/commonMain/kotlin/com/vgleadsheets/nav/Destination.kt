package com.vgleadsheets.nav

import net.sigmabeta.sage.nav.ARG_TEMPLATE_ONE
import net.sigmabeta.sage.nav.ARG_TEMPLATE_TWO
import net.sigmabeta.sage.nav.ArgType
import net.sigmabeta.sage.nav.RouteDescriptor

enum class Destination(
    override val destName: String,
    override val argType: ArgType,
    val isImplemented: Boolean = true,
) : RouteDescriptor {
    HOME("home", ArgType.NONE),
    BROWSE("browse", ArgType.NONE),
    SEARCH("search", ArgType.NONE),
    MENU("menu", ArgType.NONE),
    PART_PICKER("parts", ArgType.NONE),
    GAME_DETAIL("games", ArgType.LONG),
    GAMES_LIST("games", ArgType.NONE),
    COMPOSER_DETAIL("composers", ArgType.LONG),
    COMPOSERS_LIST("composers", ArgType.NONE),
    SONG_VIEWER("songs/viewer", ArgType.TWO),

    /**
     * The reader on one Setlist entry: Setlist id, then entry id. Under `songs/viewer` so the viewer's
     * chrome hiding applies to it too.
     */
    SETLIST_READER("songs/viewer/setlist", ArgType.TWO),
    SONG_DETAIL("songs", ArgType.LONG),
    SONGS_LIST("songs", ArgType.NONE),
    DIFFICULTY_LIST("difficulties", ArgType.NONE),
    DIFFICULTY_VALUES_LIST("difficulties", ArgType.LONG),
    TAGS_LIST("tags", ArgType.NONE),
    TAGS_VALUES_LIST("tags", ArgType.LONG),
    TAGS_VALUES_SONG_LIST("tags/value", ArgType.LONG),
    FAVORITES("favorites", ArgType.NONE),
    SETLISTS("setlists", ArgType.NONE),
    SETLIST_DETAIL("setlists", ArgType.LONG),
    SETLIST_PICKER("setlists/pick", ArgType.LONG),
    LICENSES("licenses", ArgType.NONE),
    UPDATES("updates", ArgType.NONE),
    OFFLINE("offline", ArgType.NONE),
    OFFLINE_UPDATES("offline/updates", ArgType.NONE),
    NONE("none", ArgType.NONE)
    ;

    fun noArgs(): String = encode(VglsRoute.NoArgs(this))
    fun forId(id: Long): String = encode(VglsRoute.WithId(this, id))
    fun forTwoArgs(id: Long, second: Long): String = encode(VglsRoute.WithTwoArgs(this, id, second))
    fun template(): String = when (argType) {
        ArgType.NONE -> destName
        ArgType.TWO -> "$destName/{$ARG_TEMPLATE_ONE}/{$ARG_TEMPLATE_TWO}"
        else -> "$destName/{$ARG_TEMPLATE_ONE}"
    }

    /**
     * The route string for [route]. A route with no URL falls back to the typed route's `toString()`,
     * which never decodes, so navigating to it ends in the unimplemented-screen snackbar instead of
     * a crash.
     */
    private fun encode(route: VglsRoute): String = VglsRouteCodec.encode(route) ?: route.toString()
}

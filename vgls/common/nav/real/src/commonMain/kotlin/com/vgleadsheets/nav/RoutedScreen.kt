package com.vgleadsheets.nav

import cafe.adriel.voyager.core.screen.Screen
import net.sigmabeta.sage.ui.tabshell.ShellTarget

/**
 * A Voyager [Screen] that knows its VGLS route string, the form view models navigate by through
 * `SageEvent.NavigateTo`. The concrete `VglsScreen` hierarchy in the scaffold module implements it.
 */
interface RoutedScreen : Screen {
    val route: String
}

/**
 * How VGLS routes map onto the tab shell, for [NavViewModel], which lives below the scaffold module
 * that defines the concrete screens and tabs.
 */
interface ShellRoutes {
    /** The screen [route] opens; throws [IllegalStateException] for a route with no screen. */
    fun screenFor(route: VglsRoute): Screen

    /** The key of the tab whose root [route] is, or null when it is no tab's root. */
    fun tabKeyFor(route: VglsRoute): String?

    /** The route the shell shows at [target]: its top screen's, or its tab root's. */
    fun routeOf(target: ShellTarget): String?
}

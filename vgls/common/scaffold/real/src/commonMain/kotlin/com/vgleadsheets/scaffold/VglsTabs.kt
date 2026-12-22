package com.vgleadsheets.scaffold

import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import cafe.adriel.voyager.core.screen.Screen
import com.vgleadsheets.nav.NavViewModel
import com.vgleadsheets.nav.RoutedScreen
import com.vgleadsheets.nav.ShellRoutes
import com.vgleadsheets.nav.VglsRoute
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.ui.vector
import net.sigmabeta.sage.ui.composables.text
import net.sigmabeta.sage.ui.Icon as SageIcon
import net.sigmabeta.sage.ui.navscaffold.ShellNavItem
import net.sigmabeta.sage.ui.navscaffold.ShellNavPlacement
import net.sigmabeta.sage.ui.tabshell.LocalShellNavigator
import net.sigmabeta.sage.ui.tabshell.ShellTab
import net.sigmabeta.sage.ui.tabshell.ShellTarget

/**
 * The app's top-level destinations, in rail order. Favorites and Setlists are rail-only: on a
 * compact window Browse links to them instead.
 */
enum class VglsTabSpec(
    val root: TabRootScreen,
    val icon: SageIcon,
    val labelId: VglsStringId,
    val placement: ShellNavPlacement = ShellNavPlacement.Both,
) {
    HOME(TabRootScreen(HomeScreen), SageIcon.Home, VglsStringId.NAV_LABEL_HOME),
    BROWSE(TabRootScreen(BrowseScreen), SageIcon.Browse, VglsStringId.NAV_LABEL_BROWSE),
    FAVORITES(
        TabRootScreen(FavoritesScreen),
        SageIcon.FavoriteFilled,
        VglsStringId.NAV_LABEL_FAVORITE,
        ShellNavPlacement.RailOnly,
    ),
    SETLISTS(
        TabRootScreen(SetlistsScreen()),
        SageIcon.QueueMusic,
        VglsStringId.NAV_LABEL_SETLISTS,
        ShellNavPlacement.RailOnly,
    ),
    SEARCH(TabRootScreen(SearchNavScreen), SageIcon.Search, VglsStringId.NAV_LABEL_SEARCH),
    ;

    /** The tab's key: its root's route. */
    val key: String get() = root.route
}

/** The rail and bottom-bar entries for [VglsTabSpec], with their localized labels. */
@Composable
fun rememberVglsNavItems(): List<ShellNavItem> {
    val labels = VglsTabSpec.entries.map { it.labelId.text() }
    return remember(labels) {
        VglsTabSpec.entries.mapIndexed { index, spec ->
            ShellNavItem(
                key = spec.key,
                label = labels[index],
                icon = { Icon(spec.icon.vector(), contentDescription = null) },
                placement = spec.placement,
            )
        }
    }
}

/** One of the app's tabs: [VglsTabSpec.root] at the bottom of its own stack. */
private class VglsTab(navItem: ShellNavItem, root: Screen) : ShellTab(navItem, root)

/** The shell's tabs, one per [VglsTabSpec]. */
@Composable
internal fun rememberVglsTabs(): List<ShellTab> {
    val navItems = rememberVglsNavItems()
    return remember(navItems) {
        navItems.zip(VglsTabSpec.entries) { navItem, spec -> VglsTab(navItem, spec.root) }
    }
}

/** VGLS's routes on the tab shell: [screenForRoute] for screens, [VglsTabSpec] for tab roots. */
internal object VglsShellRoutes : ShellRoutes {
    override fun screenFor(route: VglsRoute): Screen = screenForRoute(route)

    override fun tabKeyFor(route: VglsRoute): String? =
        if (route is VglsRoute.NoArgs) {
            VglsTabSpec.entries.firstOrNull { it.key == route.destination.destName }?.key
        } else {
            null
        }

    override fun routeOf(target: ShellTarget): String? {
        val screen = target.screen ?: VglsTabSpec.entries.firstOrNull { it.key == target.tabKey }?.root
        return (screen as? RoutedScreen)?.route
    }
}

/** The app's navigation view model, provided around the shell so its screens can attach the navigator. */
internal val LocalNavViewModel = staticCompositionLocalOf<NavViewModel?> { null }

/**
 * Whether the app's chrome is hidden, as the viewer asks through `SageEvent.HideUiChrome` and every
 * screen undoes through `SageEvent.ShowUiChrome`. Only the viewer acts on it (see `ViewerChrome`).
 */
internal val LocalUiChromeHidden = compositionLocalOf { false }

/**
 * Attaches the shell's navigator to the app's navigation view model while the calling screen is
 * composed, so navigation events reach the navigator of the shell that is showing now.
 */
@Composable
internal fun AttachShellNavigator() {
    val navViewModel = LocalNavViewModel.current ?: return
    val navigator = LocalShellNavigator.current
    DisposableEffect(navViewModel, navigator) {
        navViewModel.attachNavigator(navigator)
        onDispose { navViewModel.detachNavigator(navigator) }
    }
}

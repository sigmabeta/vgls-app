package com.vgleadsheets.scaffold

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vgleadsheets.nav.NavViewModel
import com.vgleadsheets.nav.SystemUiVisibility
import com.vgleadsheets.nav.VglsRouteCodec
import com.vgleadsheets.strings.VglsStringId
import com.vgleadsheets.telemetry.VglsTelemetryScreen
import com.vgleadsheets.topbar.PartPickerAction
import com.vgleadsheets.topbar.TopBarAction
import com.vgleadsheets.topbar.TopBarTitle
import com.vgleadsheets.topbar.TopBarViewModel
import com.vgleadsheets.topbar.vglsTopBarColors
import com.vgleadsheets.ui.theme.AppTheme
import com.vgleadsheets.ui.theme.LocalSheetColorMode
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import net.sigmabeta.sage.telemetry.ScreenViewRecorder
import net.sigmabeta.sage.ui.composables.text
import net.sigmabeta.sage.ui.list.currentWindowWidthClass
import net.sigmabeta.sage.ui.navscaffold.TopBarCollapse
import net.sigmabeta.sage.ui.tabshell.SageTabShell
import net.sigmabeta.sage.ui.tabshell.ShellTopBarOptions
import net.sigmabeta.sage.ui.voyager.LocalScreenLifecycleOwner

/**
 * The app's UI: the theme, then SAGE's tab shell with the app's tabs ([VglsTabSpec]), its top bar
 * (a centred title over a subtitle, and the part picker) and its snackbar host.
 *
 * Navigation events from the view models reach the shell through [NavViewModel], which every screen
 * attaches the shell's navigator to while it is composed.
 *
 * [screenViews] records in Telemetry which screens are shown. This is the only place that does; no screen or ViewModel
 * reports itself.
 */
@Composable
fun RemasterAppUi(
    screenViews: ScreenViewRecorder,
    modifier: Modifier,
) {
    // The screen on display, for Telemetry, set from the shell's routes.
    val shownScreen = remember { MutableStateFlow<VglsTelemetryScreen?>(null) }
    LaunchedEffect(screenViews) { screenViews.follow(shownScreen) }

    val snackbarScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val navViewModel = metroViewModel<NavViewModel>()
    navViewModel.snackbarScope = snackbarScope
    navViewModel.snackbarHostState = snackbarHostState
    navViewModel.routes = VglsShellRoutes
    val navState by navViewModel.uiState.collectAsState()

    // Materialized before the theme so the persisted theme choice picks the color scheme.
    val appUiViewModel: AppUiViewModel = metroViewModel()
    val themeMode by appUiViewModel.themeMode.collectAsState()
    val sheetColorMode by appUiViewModel.sheetColorMode.collectAsState()

    val topBarViewModel: TopBarViewModel = metroViewModel()
    val topBarState by topBarViewModel.uiState.collectAsState()

    val widthClass = currentWindowWidthClass()

    AppTheme(
        darkTheme = themeMode.darkOverride,
    ) {
        val topBar = rememberVglsTopBarOptions(
            selectedPart = topBarState.selectedPart,
            onMenu = { topBarViewModel.sendAction(TopBarAction.Menu) },
            onOpenPartPicker = { topBarViewModel.sendAction(TopBarAction.OpenPartPicker) },
        )
        CompositionLocalProvider(
            LocalSheetColorMode provides sheetColorMode,
            // Screens read the width class here, since Screen.Content() takes no parameters.
            LocalDisplayWidthClass provides widthClass,
            // Screens resume and pause with the host window/activity, so a screen sends Resume only
            // once the host is foregrounded.
            LocalScreenLifecycleOwner provides LocalLifecycleOwner.current,
            LocalNavViewModel provides navViewModel,
            LocalUiChromeHidden provides (navState.visibility == SystemUiVisibility.HIDDEN),
        ) {
            SageTabShell(
                tabs = rememberVglsTabs(),
                widthClass = widthClass,
                topBar = topBar,
                modifier = modifier,
                homeTabKey = VglsTabSpec.HOME.key,
                // Short windows (e.g. landscape phone) collapse the top bar on scroll to reclaim
                // vertical space.
                topBarCollapse = TopBarCollapse.ShortWindowsOnly(),
                snackbarHostState = snackbarHostState,
                onRouteChanged = { target ->
                    VglsShellRoutes.routeOf(target)?.let { route ->
                        navViewModel.onRouteShown(route)
                        shownScreen.value = VglsRouteCodec.decode(route)?.destination?.telemetryScreen
                    }
                },
                onOuterBack = navViewModel::onOuterBack,
            )
        }
    }
}

/**
 * The app's top bar on the shell: a centred title over the screen's subtitle, the app's colours, and
 * the selected part, which opens the part picker. Previews draw the shell's chrome with it too.
 */
@Composable
fun rememberVglsTopBarOptions(
    selectedPart: String?,
    onMenu: () -> Unit,
    onOpenPartPicker: () -> Unit,
): ShellTopBarOptions {
    val menuDescription = VglsStringId.ACCY_CDESC_TOPBAR_MENU.text()
    val backDescription = VglsStringId.ACCY_CDESC_TOPBAR_BACK.text()
    val colors = vglsTopBarColors()
    return remember(menuDescription, backDescription, colors, selectedPart) {
        ShellTopBarOptions(
            menuDescription = menuDescription,
            backDescription = backDescription,
            onMenu = { onMenu() },
            centered = true,
            colors = colors,
            actions = { PartPickerAction(selectedPart = selectedPart, onClick = onOpenPartPicker) },
            titleContent = { model -> TopBarTitle(model) },
        )
    }
}

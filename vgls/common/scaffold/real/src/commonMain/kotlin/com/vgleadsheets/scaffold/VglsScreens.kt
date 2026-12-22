package com.vgleadsheets.scaffold

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cafe.adriel.voyager.core.screen.ScreenKey
import com.vgleadsheets.nav.Destination
import com.vgleadsheets.nav.RoutedScreen
import com.vgleadsheets.nav.VglsRoute
import com.vgleadsheets.nav.VglsRouteCodec
import com.vgleadsheets.remaster.browse.BrowseViewModel
import com.vgleadsheets.remaster.composers.detail.ComposerDetailViewModel
import com.vgleadsheets.remaster.composers.list.ComposerListViewModel
import com.vgleadsheets.remaster.difficulty.list.DifficultyListViewModel
import com.vgleadsheets.remaster.difficulty.values.DifficultyValuesViewModel
import com.vgleadsheets.remaster.favorites.FavoritesViewModel
import com.vgleadsheets.remaster.games.detail.GameDetailViewModel
import com.vgleadsheets.remaster.games.list.GameListViewModel
import com.vgleadsheets.remaster.home.HomeViewModel
import com.vgleadsheets.remaster.menu.MenuViewModel
import com.vgleadsheets.remaster.offline.content.OfflineContentViewModel
import com.vgleadsheets.remaster.offline.updates.OfflineUpdatesViewModel
import com.vgleadsheets.remaster.parts.PartsListViewModel
import com.vgleadsheets.remaster.setlists.SetlistViewModel
import com.vgleadsheets.remaster.setlists.SetlistsViewModel
import com.vgleadsheets.remaster.songs.detail.SongDetailViewModel
import com.vgleadsheets.remaster.songs.list.SongListViewModel
import com.vgleadsheets.remaster.tags.list.TagListViewModel
import com.vgleadsheets.remaster.tags.songs.TagValueSongsViewModel
import com.vgleadsheets.remaster.tags.values.TagValuesViewModel
import com.vgleadsheets.remaster.updates.UpdatesViewModel
import com.vgleadsheets.search.searchViewModel
import com.vgleadsheets.search.SearchScreen as SearchScreenUi
import com.vgleadsheets.ui.licenses.LicenseScreen as LicenseScreenUi
import com.vgleadsheets.ui.licenses.LicenseViewModel
import com.vgleadsheets.ui.list.ListScreenContent
import com.vgleadsheets.ui.viewer.setlistReaderViewModel
import com.vgleadsheets.ui.viewer.viewerViewModel
import com.vgleadsheets.ui.viewer.ViewerScreen as ViewerScreenUi
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import dev.zacsweers.metrox.viewmodel.metroViewModel
import com.vgleadsheets.viewmodel.list.VglsListViewModel
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.ui.composables.LocalSageStringProvider
import net.sigmabeta.sage.ui.navscaffold.ShellChrome
import net.sigmabeta.sage.ui.perf.DURATION_THRESHOLD_ERROR_SCREEN_DEVICE
import net.sigmabeta.sage.ui.perf.DURATION_THRESHOLD_WARNING_SCREEN_DEVICE
import net.sigmabeta.sage.ui.perf.WithMeasurementScreen
import net.sigmabeta.sage.ui.settings.SageSettingsContent
import net.sigmabeta.sage.ui.tabshell.RequestShellChrome
import net.sigmabeta.sage.ui.tabshell.ReportShellTitle
import net.sigmabeta.sage.ui.tabshell.ShellChromeScreen
import net.sigmabeta.sage.ui.tabshell.TablessScreen
import net.sigmabeta.sage.list.WidthClass
import net.sigmabeta.sage.ui.voyager.ScreenLifecycleEffect

/**
 * Voyager screen definitions for VGLS. Each [VglsScreen] carries the string [VglsScreen.route] that
 * VGLS VMs emit via `SageEvent.NavigateTo`, and [screenForRoute] maps typed routes (and the strings
 * decoded into them) to the right screen. They are shown inside the app's tab shell (see
 * [RemasterAppUi]).
 *
 * Screens read the display width class from [LocalDisplayWidthClass] (provided by RemasterAppUi)
 * since Voyager's `Screen.Content()` takes no parameters.
 */
val LocalDisplayWidthClass = staticCompositionLocalOf<WidthClass> {
    error("LocalDisplayWidthClass not provided")
}

/**
 * A screen in the app's tab shell. [Content] attaches the shell's navigator to the app's
 * navigation view model while the screen is composed, then draws [ScreenContent].
 */
sealed interface VglsScreen : RoutedScreen {
    @Composable
    fun ScreenContent()

    @Composable
    override fun Content() {
        AttachShellNavigator()
        ScreenContent()
    }
}

/**
 * A tab's root: [screen] under a key of its own, so the same screen can still be pushed onto
 * another tab's stack (Browse links to Favorites and Setlists) without two tabs composing one key.
 */
data class TabRootScreen(val screen: VglsScreen) :
    VglsScreen,
    ShellChromeScreen {
    override val route get() = screen.route
    override val key: ScreenKey get() = "tab:${screen.route}"
    override val shellChrome get() = (screen as? ShellChromeScreen)?.shellChrome
    override val shellTitle get() = (screen as? ShellChromeScreen)?.shellTitle

    @Composable
    override fun ScreenContent() = screen.ScreenContent()
}

/** A list screen: [viewModel]'s list, with its title reported to the shell's top bar. */
@Composable
private fun VglsListScreen(viewModel: VglsListViewModel<*>, route: String) {
    val state by viewModel.uiStateActual.collectAsStateWithLifecycle()
    ReportTitle(state.title)
    ListScreenContent(viewModel, route, LocalDisplayWidthClass.current, Modifier.fillMaxSize())
}

/** The shared SAGE settings screen hosted with the app's title report, lifecycle, timing and row cap. */
@Composable
private fun VglsSettingsScreen(viewModel: MenuViewModel, screenName: String) {
    WithMeasurementScreen(
        screenName,
        DURATION_THRESHOLD_WARNING_SCREEN_DEVICE,
        DURATION_THRESHOLD_ERROR_SCREEN_DEVICE,
    ) {
        ScreenLifecycleEffect(viewModel)
        val state by viewModel.uiStateActual.collectAsStateWithLifecycle()
        ReportTitle(state.title)
        SageSettingsContent(
            state = state,
            actionSink = viewModel,
            widthClass = LocalDisplayWidthClass.current,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** Reports [model] as the screen's top-bar title once it has one; until then the bar shows the app's name. */
@Composable
private fun ReportTitle(model: TitleBarModel) {
    if (model.title != null) {
        ReportShellTitle(model)
    }
}

/**
 * The viewer hides the top bar and the navigation bar while the app's chrome is hidden (see
 * [LocalUiChromeHidden]); every other screen keeps them whatever that state says.
 */
@Composable
private fun ViewerChrome() {
    if (LocalUiChromeHidden.current) {
        RequestShellChrome(ShellChrome(showTopBar = false, showNavBar = false))
    }
}

// region No-arg list screens

data object HomeScreen : VglsScreen {
    override val route = "home"

    @Composable
    override fun ScreenContent() {
        VglsListScreen(metroViewModel<HomeViewModel>(), route)
    }
}

data object BrowseScreen : VglsScreen {
    override val route = "browse"

    @Composable
    override fun ScreenContent() {
        VglsListScreen(metroViewModel<BrowseViewModel>(), route)
    }
}

data object GamesListScreen : VglsScreen {
    override val route = "games"

    @Composable
    override fun ScreenContent() {
        VglsListScreen(metroViewModel<GameListViewModel>(), route)
    }
}

data object ComposersListScreen : VglsScreen {
    override val route = "composers"

    @Composable
    override fun ScreenContent() {
        VglsListScreen(metroViewModel<ComposerListViewModel>(), route)
    }
}

data object SongsListScreen : VglsScreen {
    override val route = "songs"

    @Composable
    override fun ScreenContent() {
        VglsListScreen(metroViewModel<SongListViewModel>(), route)
    }
}

data object FavoritesScreen : VglsScreen {
    override val route = "favorites"

    @Composable
    override fun ScreenContent() {
        VglsListScreen(metroViewModel<FavoritesViewModel>(), route)
    }
}

data class SetlistsScreen(val pendingSongId: Long? = null) : VglsScreen {
    override val route get() = pendingSongId?.let { "setlists/pick/$it" } ?: "setlists"
    override val key: ScreenKey get() = route

    @Composable
    override fun ScreenContent() {
        VglsListScreen(
            assistedMetroViewModel<SetlistsViewModel, SetlistsViewModel.Factory> { create(pendingSongId) },
            route,
        )
    }
}

data object DifficultyListScreen : VglsScreen {
    override val route = "difficulties"

    @Composable
    override fun ScreenContent() {
        VglsListScreen(metroViewModel<DifficultyListViewModel>(), route)
    }
}

data object TagsListScreen : VglsScreen {
    override val route = "tags"

    @Composable
    override fun ScreenContent() {
        VglsListScreen(metroViewModel<TagListViewModel>(), route)
    }
}

data object PartsScreen : VglsScreen {
    override val route = "parts"

    @Composable
    override fun ScreenContent() {
        VglsListScreen(metroViewModel<PartsListViewModel>(), route)
    }
}

data object MenuScreen : VglsScreen, TablessScreen {
    override val route = "menu"

    @Composable
    override fun ScreenContent() {
        VglsSettingsScreen(metroViewModel<MenuViewModel>(), route)
    }
}

data object UpdatesScreen : VglsScreen {
    override val route = "updates"

    @Composable
    override fun ScreenContent() {
        VglsListScreen(metroViewModel<UpdatesViewModel>(), route)
    }
}

data object OfflineScreen : VglsScreen {
    override val route = "offline"

    @Composable
    override fun ScreenContent() {
        VglsListScreen(metroViewModel<OfflineContentViewModel>(), route)
    }
}

data object OfflineUpdatesScreen : VglsScreen {
    override val route = "offline/updates"

    @Composable
    override fun ScreenContent() {
        VglsListScreen(metroViewModel<OfflineUpdatesViewModel>(), route)
    }
}

// endregion

// region Id-arg list screens

data class GameDetailScreen(val id: Long) : VglsScreen {
    override val route get() = "games/$id"
    override val key: ScreenKey get() = route

    @Composable
    override fun ScreenContent() {
        VglsListScreen(
            assistedMetroViewModel<GameDetailViewModel, GameDetailViewModel.Factory> { create(id) },
            route,
        )
    }
}

data class ComposerDetailScreen(val id: Long) : VglsScreen {
    override val route get() = "composers/$id"
    override val key: ScreenKey get() = route

    @Composable
    override fun ScreenContent() {
        VglsListScreen(
            assistedMetroViewModel<ComposerDetailViewModel, ComposerDetailViewModel.Factory> { create(id) },
            route,
        )
    }
}

data class SongDetailScreen(val id: Long) : VglsScreen {
    override val route get() = "songs/$id"
    override val key: ScreenKey get() = route

    @Composable
    override fun ScreenContent() {
        VglsListScreen(
            assistedMetroViewModel<SongDetailViewModel, SongDetailViewModel.Factory> { create(id) },
            route,
        )
    }
}

data class DifficultyValuesScreen(val id: Long) : VglsScreen {
    override val route get() = "difficulties/$id"
    override val key: ScreenKey get() = route

    @Composable
    override fun ScreenContent() {
        VglsListScreen(
            assistedMetroViewModel<DifficultyValuesViewModel, DifficultyValuesViewModel.Factory> { create(id) },
            route,
        )
    }
}

data class TagValuesScreen(val id: Long) : VglsScreen {
    override val route get() = "tags/$id"
    override val key: ScreenKey get() = route

    @Composable
    override fun ScreenContent() {
        VglsListScreen(
            assistedMetroViewModel<TagValuesViewModel, TagValuesViewModel.Factory> { create(id) },
            route,
        )
    }
}

data class TagValueSongsScreen(val id: Long) : VglsScreen {
    override val route get() = "tags/value/$id"
    override val key: ScreenKey get() = route

    @Composable
    override fun ScreenContent() {
        VglsListScreen(
            assistedMetroViewModel<TagValueSongsViewModel, TagValueSongsViewModel.Factory> { create(id) },
            route,
        )
    }
}

// endregion

// region Special screens (inlined from the former *ScreenNavEntry bodies)

/** Search draws its own search bar where the top bar would be, so it never shows the top bar. */
data object SearchNavScreen :
    VglsScreen,
    ShellChromeScreen {
    override val route = "search"
    override val shellChrome = ShellChrome(showTopBar = false)

    @Composable
    override fun ScreenContent() {
        var searchText by rememberSaveable { mutableStateOf("") }
        val textFieldUpdater = { newText: String -> searchText = newText }

        val viewModel = searchViewModel(textFieldUpdater)

        ScreenLifecycleEffect(viewModel)

        val state by viewModel.uiState.collectAsStateWithLifecycle()
        val showDebug by viewModel.showDebug.collectAsStateWithLifecycle()

        SearchScreenUi(
            query = searchText,
            results = state.toListItems(viewModel.stringProvider),
            textFieldUpdater = textFieldUpdater,
            showDebug = showDebug,
            actionSink = viewModel,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

data class ViewerNavScreen(val id: Long, val page: Long) : VglsScreen {
    override val route get() = "songs/viewer/$id/$page"
    override val key: ScreenKey get() = route

    @Composable
    override fun ScreenContent() {
        val viewModel = viewerViewModel(
            idArg = id,
            pageArg = page,
        )

        ScreenLifecycleEffect(viewModel)

        val state by viewModel.uiState.collectAsStateWithLifecycle()
        val showDebug by viewModel.showDebug.collectAsStateWithLifecycle()

        ReportTitle(state.title(LocalSageStringProvider.current))
        ViewerChrome()

        ViewerScreenUi(
            state = state,
            actionSink = viewModel,
            showDebug = showDebug,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * The reader on a Setlist entry. It moves between entries itself, so Back leaves it for the Setlist in
 * one step, and a fresh tap opens a fresh reader.
 */
data class SetlistReaderNavScreen(val setlistId: Long, val entryId: Long) : VglsScreen {
    override val route get() = Destination.SETLIST_READER.forTwoArgs(setlistId, entryId)
    override val key: ScreenKey get() = route

    @Composable
    override fun ScreenContent() {
        val viewModel = setlistReaderViewModel(
            setlistId = setlistId,
            entryId = entryId,
        )

        ScreenLifecycleEffect(viewModel)

        val state by viewModel.uiState.collectAsStateWithLifecycle()
        val showDebug by viewModel.showDebug.collectAsStateWithLifecycle()

        ReportTitle(state.title(LocalSageStringProvider.current))
        ViewerChrome()

        ViewerScreenUi(
            state = state,
            actionSink = viewModel,
            showDebug = showDebug,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

data object LicensesNavScreen : VglsScreen {
    override val route = "licenses"

    @Composable
    override fun ScreenContent() {
        val viewModel: LicenseViewModel = metroViewModel()

        ScreenLifecycleEffect(viewModel)

        val state by viewModel.uiState.collectAsStateWithLifecycle()

        ReportTitle(state.title(LocalSageStringProvider.current))

        LicenseScreenUi(
            state = state,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

data class SetlistScreen(val id: Long) : VglsScreen {
    override val route get() = "setlists/$id"
    override val key: ScreenKey get() = route

    @Composable
    override fun ScreenContent() {
        VglsListScreen(
            assistedMetroViewModel<SetlistViewModel, SetlistViewModel.Factory> { create(id) },
            route,
        )
    }
}

// endregion

/**
 * Parses a VGLS route string (as emitted by VMs through `SageEvent.NavigateTo`) through the app's
 * SAGE-backed [VglsRouteCodec] into the typed route, then maps it to its [VglsScreen].
 */
internal fun screenForRoute(route: String): VglsScreen {
    val parsed = VglsRouteCodec.decode(route) ?: error("No Voyager screen for route: $route")
    return screenForRoute(parsed)
}

/**
 * Maps a typed [route] and its destination arguments to the corresponding [VglsScreen]. A route
 * with no screen throws.
 */
internal fun screenForRoute(route: VglsRoute): VglsScreen = when (route) {
    is VglsRoute.NoArgs -> noArgsScreen(route.destination)
    is VglsRoute.WithId -> idScreen(route.destination, route.id)
    is VglsRoute.WithTwoArgs -> twoArgsScreen(route.destination, route.firstArg, route.secondArg)
}

private fun noArgsScreen(destination: Destination): VglsScreen = when (destination) {
    Destination.HOME -> HomeScreen

    Destination.BROWSE -> BrowseScreen

    Destination.SEARCH -> SearchNavScreen

    Destination.MENU -> MenuScreen

    Destination.PART_PICKER -> PartsScreen

    Destination.GAMES_LIST -> GamesListScreen

    Destination.COMPOSERS_LIST -> ComposersListScreen

    Destination.SONGS_LIST -> SongsListScreen

    Destination.DIFFICULTY_LIST -> DifficultyListScreen

    Destination.TAGS_LIST -> TagsListScreen

    Destination.FAVORITES -> FavoritesScreen

    Destination.SETLISTS -> SetlistsScreen()

    Destination.LICENSES -> LicensesNavScreen

    Destination.UPDATES -> UpdatesScreen

    Destination.OFFLINE -> OfflineScreen

    Destination.OFFLINE_UPDATES -> OfflineUpdatesScreen

    Destination.NONE,
    Destination.GAME_DETAIL,
    Destination.COMPOSER_DETAIL,
    Destination.SONG_VIEWER,
    Destination.SETLIST_READER,
    Destination.SONG_DETAIL,
    Destination.DIFFICULTY_VALUES_LIST,
    Destination.TAGS_VALUES_LIST,
    Destination.TAGS_VALUES_SONG_LIST,
    Destination.SETLIST_DETAIL,
    Destination.SETLIST_PICKER,
    -> noScreen(VglsRoute.NoArgs(destination))
}

private fun idScreen(destination: Destination, id: Long): VglsScreen = when (destination) {
    Destination.GAME_DETAIL -> GameDetailScreen(id)
    Destination.COMPOSER_DETAIL -> ComposerDetailScreen(id)
    Destination.SONG_DETAIL -> SongDetailScreen(id)
    Destination.DIFFICULTY_VALUES_LIST -> DifficultyValuesScreen(id)
    Destination.TAGS_VALUES_LIST -> TagValuesScreen(id)
    Destination.TAGS_VALUES_SONG_LIST -> TagValueSongsScreen(id)
    Destination.SETLIST_DETAIL -> SetlistScreen(id)
    Destination.SETLIST_PICKER -> SetlistsScreen(id)
    else -> noScreen(VglsRoute.WithId(destination, id))
}

private fun twoArgsScreen(
    destination: Destination,
    firstArg: Long,
    secondArg: Long,
): VglsScreen = when (destination) {
    Destination.SONG_VIEWER -> ViewerNavScreen(firstArg, secondArg)
    Destination.SETLIST_READER -> SetlistReaderNavScreen(firstArg, secondArg)
    else -> noScreen(VglsRoute.WithTwoArgs(destination, firstArg, secondArg))
}

private fun noScreen(route: VglsRoute): Nothing =
    error("No Voyager screen for route: ${route.render() ?: route.destination.destName}")

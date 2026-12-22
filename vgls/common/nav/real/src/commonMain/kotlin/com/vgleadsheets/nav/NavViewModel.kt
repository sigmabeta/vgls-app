package com.vgleadsheets.nav

import androidx.compose.material3.SnackbarHostState
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vgleadsheets.appcomm.VglsEvent
import com.vgleadsheets.nav.DeepLink
import com.vgleadsheets.notif.NotifManager
import com.vgleadsheets.repository.UpdateManager
import com.vgleadsheets.strings.VglsStringId
import com.vgleadsheets.viewmodel.VglsViewModel
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import net.sigmabeta.sage.analytics.Analytics
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.ui.composables.showSageSnackbar
import net.sigmabeta.sage.ui.tabshell.ShellNavigator
import net.sigmabeta.sage.ui.tabshell.ShellTarget

@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
class NavViewModel(
    override val dispatchers: SageDispatchers,
    override val delayManager: DelayManager,
    override val hatchet: Hatchet,
    override val analytics: Analytics,
    override val eventDispatcher: EventDispatcher,
    private val notifManager: NotifManager,
    private val updateManager: UpdateManager,
    private val debugSettingsManager: DebugSettingsManager,
    private val stringProvider: StringProvider,
    override val showDebugProvider: ShowDebugProvider,
) : VglsViewModel<NavState>() {
    init {
        eventDispatcher.addEventSink(this)
        sendAction(SageAction.InitNoArgs)
    }

    private val internalShowSnackbarState = MutableStateFlow(false)

    private var settingsWatchJob: Job? = null

    /**
     * The shell's navigators, newest last, as the composed screens attach them (see
     * [attachNavigator]). Every screen of one shell attaches the same navigator, so this holds one
     * distinct navigator at a time; when the shell leaves composition (an activity recreation, the
     * window closing) its screens detach it and no stale navigator is kept.
     */
    private val attachedNavigators = mutableListOf<ShellNavigator>()

    private val navigator: ShellNavigator? get() = attachedNavigators.lastOrNull()

    /** How routes map to screens and tabs, set by the shell's host before any screen attaches. */
    var routes: ShellRoutes? = null

    lateinit var snackbarScope: CoroutineScope
    lateinit var snackbarHostState: SnackbarHostState

    /** A link that arrived before the navigator was attached (a fresh launch), waiting for it. */
    private var pendingLink: VglsRoute? = null

    private val activityEventChannel = Channel<ActivityEvent>()
    val activityEvents: ReceiveChannel<ActivityEvent> = activityEventChannel

    override val screenIdentifier = null

    override fun initialState() = NavState()

    override fun sendInitAction() = Unit

    override fun handleAction(action: SageAction) {
        viewModelScope.launch(dispatchers.main) {
            hatchet.v("${this.javaClass.simpleName} - Handling action: $action")
        }
    }

    override fun handleEvent(event: SageEvent) {
        viewModelScope.launch(dispatchers.main) {
            hatchet.v("${this@NavViewModel.javaClass.simpleName} - Handling event: $event")
            when (event) {
                is SageEvent.NavigateTo -> navigateTo(event.destination)
                is SageEvent.NavigateBack -> navigateBack()
                is SageEvent.ShowSnackbar -> showSnackbar(event)
                is SageEvent.HideUiChrome -> hideSystemUi()
                is SageEvent.ShowUiChrome -> showSystemUi()
                is SageEvent.ClearNotif -> clearNotif(event.id)
                is VglsEvent.RefreshDb -> refreshDb()
                is VglsEvent.IgdbLinkClicked -> launchWebsite(URL_IGDB_WEBSITE)
                is VglsEvent.SearchYoutubeClicked -> launchWebsite(getYoutubeSearchUrlForQuery(event.query))
                is VglsEvent.PrivacyLinkClicked -> launchWebsite(URL_PRIVACY)
                is VglsEvent.WebsiteLinkClicked -> launchWebsite(URL_VGLS_WEBSITE)
                is VglsEvent.OpenUrl -> launchWebsite(event.url)
                is VglsEvent.RestartApp -> restartApp()
            }
        }
    }

    /**
     * Opens a `vgleadsheets://` link. Returns false, doing nothing, when [text] is not a link to a
     * known screen. Call from the main thread.
     *
     * A link to a tab's root selects that tab; any other link is pushed onto the active tab, so on a
     * fresh launch it opens over Home and Back goes Home. Before the shell's navigator exists (a fresh
     * launch) the link waits for it. This goes through the navigator directly rather than the event
     * bus, since an event sent before the navigator is attached would be dropped.
     */
    fun openLink(text: String): Boolean {
        val route = DeepLink.parse(text) ?: return false
        return if (navigator == null) {
            pendingLink = route
            true
        } else {
            navigateInternal(route, routeText = null, topLevel = true)
            true
        }
    }

    /**
     * Attaches the shell's [navigator] while a screen that can reach it is composed; call
     * [detachNavigator] with the same navigator when that screen leaves composition.
     */
    fun attachNavigator(navigator: ShellNavigator) {
        attachedNavigators += navigator
        if (pendingLink != null) {
            viewModelScope.launch(dispatchers.main) { openPendingLink() }
        }
    }

    /** Detaches one attachment of [navigator] made by [attachNavigator]. */
    fun detachNavigator(navigator: ShellNavigator) {
        attachedNavigators.remove(navigator)
    }

    /**
     * Reports the route the shell now shows, whatever moved it there (a tab, Back or a navigation
     * event), as a [SageEvent.NavigateSuccessTo].
     */
    fun onRouteShown(route: String) {
        eventDispatcher.sendEvent(SageEvent.NavigateSuccessTo(route))
    }

    /** Back that reached the shell at Home's root: there is nothing left in the app to go back to. */
    fun onOuterBack() {
        viewModelScope.launch { activityEventChannel.send(ActivityEvent.Finish) }
    }

    private fun openPendingLink() {
        val route = pendingLink ?: return
        if (navigator != null && routes != null) {
            pendingLink = null
            navigateInternal(route, routeText = null, topLevel = true)
        }
    }

    private fun setupSettingsCollection() {
        if (settingsWatchJob == null) {
            hatchet.i("Settings watcher not initialized. Starting now...")
            settingsWatchJob = debugSettingsManager.getShouldShowSnackbars()
                .map { it }
                .onEach { shouldShow ->
                    internalShowSnackbarState.update {
                        shouldShow
                    }
                }
                .flowOn(dispatchers.disk)
                .launchIn(viewModelScope)
        }
    }

    private fun restartApp() {
        viewModelScope.launch {
            activityEventChannel.send(ActivityEvent.Restart)
        }
    }

    private fun clearNotif(notifId: Long) {
        notifManager.removeNotif(notifId)
    }

    private fun refreshDb() {
        updateManager.refresh()
        notifManager.removeNotif(id = VglsStringId.ERROR_DB_UPDATE.hashCode().toLong())
        notifManager.removeNotif(id = VglsStringId.ERROR_API_UPDATE.hashCode().toLong())
    }

    private fun launchWebsite(url: String) {
        val event = ActivityEvent.LaunchUrl(url)
        viewModelScope.launch {
            activityEventChannel.send(event)
        }
    }

    private fun showSnackbar(snackbarEvent: SageEvent.ShowSnackbar) {
        snackbarScope.launch {
            snackbarHostState.showSageSnackbar(snackbarEvent)
        }
    }

    private fun navigateTo(destination: String) {
        navigateInternal(VglsRouteCodec.decode(destination), routeText = destination, topLevel = false)
    }

    private fun currentRoute(): String? = navigator?.let { routes?.routeOf(it.route) }

    /**
     * Pushes [route]'s screen onto the active tab. With [topLevel] (a link from outside the app)
     * a tab root's route selects that tab instead. [routeText] is the route string an event named,
     * when the call came from one; links and pending links carry only the typed route.
     */
    @Suppress("SwallowedException", "ReturnCount")
    private fun navigateInternal(route: VglsRoute?, routeText: String?, topLevel: Boolean) {
        val navigator = this.navigator ?: return
        val routes = this.routes ?: return
        try {
            if (route == null) {
                error("No Voyager screen for route: $routeText")
            }
            if (currentRoute()?.let(VglsRouteCodec::decode) == route) {
                hatchet.w("Destination ${routeLabel(route)} matches current location; ignoring navigation request.")
                return
            }

            if (internalShowSnackbarState.value) {
                val message = "Navigating to ${routeLabel(route)}"
                hatchet.v(message)
                showSnackbar(
                    SageEvent.ShowSnackbar(message, false, source = "Navigation")
                )
            }

            setupSettingsCollection()

            val tabKey = if (topLevel) routes.tabKeyFor(route) else null
            if (tabKey != null) {
                navigator.navigateTo(ShellTarget(tabKey))
            } else {
                navigator.push(routes.screenFor(route))
            }
        } catch (ex: IllegalStateException) {
            sendEvent(
                SageEvent.ShowSnackbar(
                    message = stringProvider.getStringOneArg(
                        VglsStringId.SNACKBAR_UNIMPLEMENTED_SCREEN,
                        routeText ?: route?.render() ?: route.toString()
                    ),
                    withDismissAction = true,
                    source = "Navigation"
                )
            )
        }
    }

    private fun routeLabel(route: VglsRoute): String = route.render() ?: route.toString()

    private fun navigateBack() {
        setupSettingsCollection()

        val navigator = this.navigator ?: return
        if (internalShowSnackbarState.value) {
            val message = "Going back from ${currentRoute()}"
            showSnackbar(
                SageEvent.ShowSnackbar(message, false, source = "Navigation")
            )
        }
        navigator.back()
    }

    private fun showSystemUi() {
        if (internalUiState.value.visibility == SystemUiVisibility.VISIBLE) {
            return
        }

        hatchet.d("Showing system UI.")
        updateState {
            it.copy(visibility = SystemUiVisibility.VISIBLE)
        }
        emitEvent(SageEvent.SystemBarsBecameShown)
    }

    private fun hideSystemUi() {
        if (internalUiState.value.visibility == SystemUiVisibility.HIDDEN) {
            return
        }

        hatchet.d("Hiding system UI.")
        updateState {
            it.copy(visibility = SystemUiVisibility.HIDDEN)
        }
        emitEvent(SageEvent.SystemBarsBecameHidden)
    }

    companion object {
        private const val URL_VGLS_WEBSITE = "https://www.vgleadsheets.com/"
        private const val URL_IGDB_WEBSITE = "https://www.igdb.com/"
        private const val URL_PRIVACY = "https://github.com/sigmabeta/vgls-app/blob/beta/PRIVACY.md"
    }
}

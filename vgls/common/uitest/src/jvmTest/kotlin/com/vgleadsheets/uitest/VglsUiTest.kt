package com.vgleadsheets.uitest

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import com.vgleadsheets.model.Part
import com.vgleadsheets.model.Song
import com.vgleadsheets.nav.Destination
import com.vgleadsheets.nav.NavViewModel
import com.vgleadsheets.network.model.ApiDigest
import com.vgleadsheets.network.model.ApiSong
import com.vgleadsheets.pdf.LocalSheetDecoderSource
import com.vgleadsheets.remaster.home.HomeViewModel
import com.vgleadsheets.ui.viewer.ViewerTags
import com.vgleadsheets.ui.viewer.ViewerState
import com.vgleadsheets.ui.viewer.ViewerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.math.abs
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.viewmodel.factory.SageMetroViewModelFactory
import com.vgleadsheets.composables.ProvideVglsRenderers
import com.vgleadsheets.scaffold.RemasterAppUi
import com.vgleadsheets.timers.LocalTimerScale
import com.vgleadsheets.uitest.harness.TestAppGraph
import com.vgleadsheets.uitest.harness.createTestAppGraph
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.cancel
import net.sigmabeta.sage.components.IconNameValueListModel
import net.sigmabeta.sage.components.ImageNameCaptionListModel
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.testing.uitest.SageUiTest
import net.sigmabeta.sage.testing.uitest.runSageUiTest
import net.sigmabeta.sage.ui.navscaffold.NAV_BAR_TAG
import net.sigmabeta.sage.ui.navscaffold.NAV_RAIL_TAG

/**
 * Runs [block] against the real VGLS shell, hosted over a fresh [TestAppGraph], on the desktop JVM or
 * a device. When the test is over, the ViewModels are cleared and then the graph's app scope is
 * cancelled, so no catalogue sync or Home module work outlives its test.
 *
 * ```
 * runVglsUiTest(launchLink = "vgleadsheets://composers") {
 *     awaitRoute("composers")
 *     assertExistsWhenShown("Alona Franco")
 * }
 * ```
 */
@OptIn(ExperimentalTestApi::class)
fun runVglsUiTest(
    setUp: TestAppGraph.() -> Unit = {},
    graph: TestAppGraph = createTestAppGraph(),
    launchLink: String? = null,
    block: VglsUiTest.() -> Unit,
) {
    graph.setUp()
    // What each app starts once its UI is up.
    graph.setlistUpkeep.start()
    try {
        runSageUiTest(
            create = { compose -> VglsUiTest(compose, graph).also { it.launchLink = launchLink } },
            block = block,
        )
    } finally {
        graph.coroutineScope.cancel()
    }
}

/** The fake API's seeded catalogue, for a spec whose launch link names a catalogue id. */
fun TestAppGraph.fakeDigest(): ApiDigest = runBlocking { vglsApi.getDigest() }

/** Every Song in the fake API's seeded catalogue, in the order the fake API serves it. */
fun TestAppGraph.fakeSongs(): List<ApiSong> = fakeDigest().games.flatMap { it.songs }

/**
 * The VGLS verbs over SAGE's [SageUiTest]. The catalogue arrives off the Compose clock (the fake API
 * syncs into the database on start), which `waitForIdle` does not wait for, so the verbs that act on
 * or assert loaded content wait for it to be shown first, for at most the harness's load timeout.
 */
@OptIn(ExperimentalTestApi::class, DelicateCoilApi::class)
class VglsUiTest internal constructor(
    compose: ComposeUiTest,
    internal val graph: TestAppGraph,
) : SageUiTest(compose) {
    /** The Compose test, for verbs kept in their own files. */
    internal val ui: ComposeUiTest get() = compose

    /** The route of the screen the navigator last landed on, as it reports each landing. */
    @Volatile
    private var currentRoute: String? = null

    init {
        // The shell's images resolve through Coil's singleton, as in both apps.
        SingletonImageLoader.setUnsafe(graph.imageLoader)
        graph.eventDispatcher.addEventSink { event ->
            if (event is SageEvent.NavigateSuccessTo) currentRoute = event.destination
        }
    }

    override val hatchet: Hatchet get() = graph.hatchet

    /** The window the shell is hosted in; [setWindowSize] resizes it. */
    internal val window = TestWindow()

    /** The Compose scene, for the verbs that live in files of their own (see `SetlistEditVerbs.kt`). */
    internal val scene: ComposeUiTest get() = compose

    /** The viewer's ViewModel, once the viewer has opened, so a spec can read its state. */
    private var viewerViewModel: ViewerViewModel? = null

    /** Every state the viewers opened in this test have had, in order. */
    private val viewerStates = java.util.concurrent.CopyOnWriteArrayList<ViewerState>()

    /** Home's ViewModel, once Home has opened, so a spec can read its state. */
    @Volatile
    internal var homeViewModel: HomeViewModel? = null
        private set

    /** The shell's navigation ViewModel, once the shell has opened, so a spec can open a link. */
    @Volatile
    internal var navViewModel: NavViewModel? = null
        private set

    /** A link handed to the navigation ViewModel before the shell opens, as a cold start does. */
    internal var launchLink: String? = null

    /** The graph's ViewModels, with Home's, the shell's and the viewer's recorded as they are created. */
    override val viewModelFactory: MetroViewModelFactory = SageMetroViewModelFactory(
        viewModelProviders = graph.viewModelProviders + mapOf(
            HomeViewModel::class to {
                (graph.viewModelProviders.getValue(HomeViewModel::class)() as HomeViewModel).also { homeViewModel = it }
            },
            NavViewModel::class to {
                (graph.viewModelProviders.getValue(NavViewModel::class)() as NavViewModel).also { navViewModel = it }
            },
        ),
        assistedFactoryProviders = graph.assistedFactoryProviders,
        manualAssistedFactoryProviders = graph.manualAssistedFactoryProviders + (
            ViewerViewModel.Factory::class to {
                val real = graph.manualAssistedFactoryProviders.getValue(ViewerViewModel.Factory::class)()
                    as ViewerViewModel.Factory
                ViewerViewModel.Factory { args -> real.create(args).also { recordViewer(it) } }
            }
        ),
    )

    /**
     * The shell both apps host: the sheet decoder and the renderers over the app's strings, then the
     * remastered UI.
     */
    @Composable
    override fun Content() {
        val link = launchLink
        val navigator = metroViewModel<NavViewModel>()
        if (link != null) {
            remember(link) { check(navigator.openLink(link)) { "The launch link was not a known link: $link" } }
        }
        val showListItemDebugOverlay by graph.listItemOverlayProvider
            .showListItemOverlayFlow
            .collectAsState()
        CompositionLocalProvider(
            LocalSheetDecoderSource provides graph.sheetDecoderSource,
            LocalTimerScale provides graph.timerScale,
        ) {
            ProvideVglsRenderers(graph.stringProvider, showListItemDebugOverlay) {
                window.Host { RemasterAppUi(screenViews = graph.screenViewRecorder, modifier = Modifier.fillMaxSize()) }
            }
        }
    }

    /** Waits until a node shows [text], then clicks the only node showing it. */
    fun clickWhenShown(text: String) {
        waitForContent(text)
        click(text)
    }

    /**
     * Clicks Browse's link reading [name], once it is shown: the row, not a navigation tab with the
     * same label (Favorites is both).
     */
    fun clickBrowseLink(name: String) {
        waitForContent(name)
        clickItem<IconNameValueListModel>(name)
    }

    /** Clicks the only node announced as [description], once there is one. */
    fun clickContentDescription(description: String) {
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
        }
        pauseForObservation()
        compose.onNodeWithContentDescription(description).performClick()
        compose.waitForIdle()
    }

    /** Waits until a node shows [text], then asserts that exactly one node shows it. */
    fun assertExistsWhenShown(text: String) {
        waitForContent(text)
        compose.onNodeWithText(text).assertExists()
    }

    /** Waits for the catalogue to hold a song matching [predicate], and returns the first one. */
    fun songWith(predicate: (Song) -> Boolean): Song {
        var found: Song? = null
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            found = runBlocking { graph.songRepository.getAllSongs().first() }.firstOrNull(predicate)
            found != null
        }
        return checkNotNull(found)
    }

    /**
     * Rewrites [song] in the catalogue as having no lyric Pages (the fake catalogue has no such song),
     * and returns it as stored.
     */
    fun withoutLyrics(song: Song): Song {
        runBlocking {
            graph.songDataSource.remove(listOf(song.id))
            graph.songDataSource.insert(listOf(song.copy(lyricPageCount = 0, hasVocals = false)))
        }
        var stored: Song? = null
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            stored = runBlocking { graph.songRepository.getSong(song.id).first() }.takeIf { it.lyricPageCount == 0 }
            stored != null
        }
        return checkNotNull(stored)
    }

    /**
     * Rewrites [song] in the catalogue as having [count] Pages for every part (the fake catalogue has
     * at most two), and returns it as stored.
     */
    fun withPages(song: Song, count: Int): Song {
        runBlocking {
            graph.songDataSource.remove(listOf(song.id))
            graph.songDataSource.insert(listOf(song.copy(pageCount = count, altPageCount = count)))
        }
        var stored: Song? = null
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            stored = runBlocking { graph.songRepository.getSong(song.id).first() }.takeIf { it.pageCount == count }
            stored != null
        }
        return checkNotNull(stored)
    }

    /** Removes [song] from the catalogue, as a refresh that dropped it would, and waits for that. */
    fun forgetSong(song: Song) {
        runBlocking { graph.songDataSource.remove(listOf(song.id)) }
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            runBlocking { graph.songRepository.getAllSongs().first() }.none { it.id == song.id }
        }
    }

    /** Puts [song] back in the catalogue, as a refresh that restored it would, and waits for that. */
    fun rememberSong(song: Song) {
        runBlocking { graph.songDataSource.insert(listOf(song)) }
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            runBlocking { graph.songRepository.getAllSongs().first() }.any { it.id == song.id }
        }
    }

    /** Selects [part], as the Parts screen would, and waits until the app has taken it up. */
    fun selectPart(part: Part) {
        graph.selectedPartManager.setPart(part)
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            graph.urlInfoProvider.urlInfoFlow.value.partId == part.apiId
        }
    }

    /**
     * Opens the viewer on [song]'s 0-based [page] by its app link, as a deep link does, and waits for
     * the Sheet to show [landsOn], which is [page] unless the link points past the Sheet. For a spec
     * that adjusted the catalogue after launch, so the viewer cannot be the launch link.
     */
    fun openViewer(song: Song, page: Int, landsOn: Int = page) {
        waitForContent(NAV_HOME_LABEL)
        val route = Destination.SONG_VIEWER.forTwoArgs(song.id, page.toLong())
        check(openLink("vgleadsheets://$route")) { "The link was not known: $route" }
        awaitRoute(route)
        awaitViewer(song, landsOn)
    }

    /**
     * Waits for the viewer to show [song]'s 0-based [page] whole, with the strip laid out and ready for
     * a gesture: after opening it, or after a Turn into another Sheet.
     */
    fun awaitViewer(song: Song, page: Int) {
        val description = pageDescription(song, page)
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            compose.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
        }
        awaitViewerSettled()
        // The Page's node appears a frame before the strip is laid out: its Turn controls stay
        // disabled, and its scroll state unreadable, until telephoto reports the viewport. A gesture
        // sent in that window is swallowed, so wait for the strip to be armed first.
        assertPageFullyVisible(song, page)
        eventually("the page strip is laid out and can scroll") {
            val range = compose.onAllNodes(stripMatcher()).fetchSemanticsNodes().singleOrNull()
                ?.config?.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)
            range != null && range.maxValue.invoke() > 0f
        }
        compose.waitForIdle()
        pauseForObservation()
    }

    /**
     * Waits for the viewer to have hidden its app chrome, and for the strip to fill the window and stop
     * placing itself. The app bars lie over the strip until they have slid away, and a gesture that
     * starts on one never reaches it.
     */
    fun awaitViewerSettled() {
        eventually("the app bars have slid away") { !isNavBarShown() }
        eventually("the viewer fills the window") { stripFillsRoot() }
        awaitStripAtRest()
    }

    /**
     * Records [viewModel] as the viewer, and every state it takes from now on. Collected unconfined,
     * so a state that lasts only until a database read answers is still seen.
     */
    private fun recordViewer(viewModel: ViewerViewModel) {
        viewerViewModel = viewModel
        graph.coroutineScope.launch(Dispatchers.Unconfined) {
            viewModel.uiState.collect { viewerStates += it }
        }
    }

    /**
     * Asserts that no state of the Setlist reader ever resolved an entry of [song] to its regular
     * Sheet: what it hands its strip to open is the alternate from the start.
     */
    fun assertReaderNeverResolvedRegularSheetOf(song: Song) {
        val regular = viewerStates.mapNotNull { state ->
            state.setlistSheets()?.filter { it.sheet.config.documentId == song.id && !it.sheet.config.isAltSelected }
        }.filter { it.isNotEmpty() }
        check(regular.isEmpty()) { "The reader resolved ${song.name}'s regular Sheet: $regular" }
    }

    /** Makes the next [count] opens of a Sheet fail, as a download with no network would. */
    fun failNextSheetOpens(count: Int = 1) = graph.sheetDecoderSource.failNextOpens(count)

    /** Makes the next [count] opens of [song]'s Sheet fail, whenever the reader opens it. */
    fun failNextSheetOpensOf(song: Song, count: Int = 1) = graph.sheetDecoderSource.failNextOpensOf(song.id, count)

    /**
     * Makes the next open of [song]'s Sheet wait, as a slow download would, until the returned
     * function is called.
     */
    fun holdNextSheetOpenOf(song: Song): () -> Unit {
        val release = graph.sheetDecoderSource.holdNextOpenOf(song.id)
        return { compose.runOnIdle { release() } }
    }

    /** Each open of [song]'s Sheet so far, as whether it asked for the alternate. */
    fun sheetOpensOf(song: Song): List<Boolean> =
        graph.sheetDecoderSource.configsOpened.filter { it.documentId == song.id }.map { it.isAltSelected }

    /** Starts counting the most Sheets open at once again, from those open now. */
    fun resetOpenSheetCount() = graph.sheetDecoderSource.resetOpenCount()

    /** The most Sheets the viewer has had open at once since [resetOpenSheetCount]. */
    val mostSheetsOpenAtOnce: Int get() = graph.sheetDecoderSource.mostOpenAtOnce

    /**
     * Opens the reader on the Setlist [setlistId]'s entry [entryId] by its route (the reader is not
     * linkable), without waiting for the Sheet.
     */
    fun navigateToSetlistReader(setlistId: Long, entryId: Long) {
        waitForContent(APP_NAME)
        compose.runOnUiThread {
            graph.eventDispatcher.sendEvent(
                SageEvent.NavigateTo(
                    Destination.SETLIST_READER.forTwoArgs(setlistId, entryId),
                    source = "uitest",
                ),
            )
        }
    }

    /**
     * Opens [song]'s detail screen by its app link, as a deep link does, and waits for it. The
     * navigation lands off the Compose clock, and another Song's detail screen may be up until it
     * does, so this waits for the navigator to reach [song]'s screen before waiting for its
     * Add-to-Setlist action.
     */
    fun openSongDetail(song: Song) {
        waitForContent(NAV_HOME_LABEL)
        val route = Destination.SONG_DETAIL.forId(song.id)
        check(openLink("vgleadsheets://$route")) { "The link was not known: $route" }
        awaitRoute(route)
        waitForContent(ADD_TO_SETLIST)
    }

    /** Waits until the shell reports it is showing [route]. */
    fun awaitRoute(route: String) {
        eventually("$route is open") { currentRoute == route }
        compose.waitForIdle()
    }

    /**
     * Opens [text] as an external link does, on the main thread, and returns whether it was a known
     * link. The shell must be up first: the link goes straight to its attached navigator.
     */
    fun openLink(text: String): Boolean {
        var opened = false
        compose.runOnUiThread {
            opened = checkNotNull(navViewModel) { "The shell's NavViewModel is not open yet" }.openLink(text)
        }
        compose.waitForIdle()
        return opened
    }

    /** Goes back as a screen's own Back does: a `NavigateBack` on the app's event bus. */
    fun goBack() {
        compose.runOnUiThread {
            graph.eventDispatcher.sendEvent(SageEvent.NavigateBack(source = "uitest"))
        }
        compose.waitForIdle()
        pauseForObservation()
    }

    /**
     * Asserts that [labels] are all shown, top to bottom in the order given, now or soon: a change of
     * order reaches the list off the Compose clock, and its rows then move into place.
     */
    fun assertDisplayedFromTopToBottom(vararg labels: String) {
        labels.forEach(::waitForContent)
        var tops = emptyList<Float>()
        try {
            compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
                tops = labels.map { label ->
                    compose.onAllNodesWithText(label).onFirst().fetchSemanticsNode().boundsInRoot.top
                }
                tops.zipWithNext().all { (above, below) -> above < below }
            }
        } catch (timeout: ComposeTimeoutException) {
            val index = tops.zipWithNext().indexOfFirst { (above, below) -> above >= below }
            throw AssertionError(
                "${labels[index]} should be above ${labels[index + 1]} (${labels.joinToString()} at $tops)",
                timeout,
            )
        }
        compose.waitForIdle()
    }

    /** Asserts that exactly [count] nodes show [text], at least one of them on screen. */
    fun assertDisplayedTimes(text: String, count: Int) {
        waitForContent(text)
        compose.onAllNodesWithText(text).assertCountEquals(count)
    }

    /**
     * Asserts that a Song row (thumbnail + name + caption) is on screen, once it is shown: a list's rows
     * load off the Compose clock, as when Back returns to a screen.
     */
    fun assertImageNameCaptionItemDisplayed(name: String, caption: String? = null) {
        val texts = listOfNotNull(name, caption)
        val tag = hasTestTag(checkNotNull(ImageNameCaptionListModel::class.simpleName))
        val row = texts.fold(tag) { row, text -> row and (hasText(text) or hasAnyDescendant(hasText(text))) }
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            compose.onAllNodes(row).fetchSemanticsNodes().isNotEmpty()
        }
        assertItemDisplayed(ImageNameCaptionListModel::class, texts)
    }

    /** Presses [key] on the viewer's page strip, [times] times in a row with no frame between them. */
    fun pressViewerKey(key: ViewerKey, times: Int = 1) {
        strip().performKeyInput { repeat(times) { pressKey(key.key) } }
        compose.waitForIdle()
        pauseForObservation()
    }

    /** The labels of the accessibility actions the viewer's page strip offers now, in order. */
    fun stripAccessibilityActions(): List<String> =
        compose.onAllNodes(stripMatcher()).fetchSemanticsNodes().singleOrNull()
            ?.config?.getOrNull(SemanticsActions.CustomActions)?.map { it.label }.orEmpty()

    /** Waits for the viewer's page strip to offer exactly the accessibility actions [labels], in order. */
    fun assertStripAccessibilityActions(vararg labels: String) {
        val expected = labels.toList()
        try {
            compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) { stripAccessibilityActions() == expected }
        } catch (timeout: ComposeTimeoutException) {
            throw AssertionError("The strip offers ${stripAccessibilityActions()}, not $expected", timeout)
        }
    }

    /** Performs the viewer's page strip's accessibility action labelled [label], as a screen reader would. */
    fun performStripAccessibilityAction(label: String) {
        strip().performCustomAccessibilityActionWithLabel(label)
        compose.waitForIdle()
        pauseForObservation()
    }

    /**
     * Taps the Sheet, which shows the app bars for a moment, and asserts that the top bar shows [title]
     * over [subtitle], now or soon. That moment is timed in real time, and on a slow machine it can run
     * out before the frames that show the bars are drawn, so the bars are kept up until the assertion
     * is done; then they hide as they would have.
     */
    fun assertTapShowsTitle(title: String, subtitle: String) {
        graph.chromeHold.hold()
        try {
            strip().performTouchInput { click() }
            compose.waitForIdle()
            pauseForObservation()
            waitForContent(title)
            waitForContent(subtitle)
            assertDisplayed(title)
            assertDisplayed(subtitle)
        } finally {
            compose.runOnUiThread { graph.chromeHold.release() }
            compose.waitForIdle()
        }
    }

    /** Taps one of the viewer's Turn buttons, with a pointer, as a user would. */
    fun clickViewerButton(button: ViewerButton) {
        compose.onNodeWithTag(button.tag).performTouchInput { click() }
        compose.waitForIdle()
        pauseForObservation()
    }

    /** Taps one of the viewer's Turn buttons twice, [QUICK_TAP_GAP_MS] apart: quicker than a double tap's limit. */
    fun doubleClickViewerButton(button: ViewerButton) {
        compose.onNodeWithTag(button.tag).performTouchInput {
            click()
            advanceEventTime(QUICK_TAP_GAP_MS)
            click()
        }
        compose.waitForIdle()
        pauseForObservation()
    }

    /**
     * Drags from the middle of one of the viewer's Turn buttons towards the screen's centre, slowly,
     * across [DRAG_WIDTH_FRACTION] of the strip's width: across the previous button that scrolls back,
     * across the next one forward. A share of the strip, not a fixed distance, so it passes half a
     * Page at any window width.
     */
    fun dragAcrossViewerButton(button: ViewerButton) {
        val stripWidthPx = strip().fetchSemanticsNode().size.width.toFloat()
        val towardsCentre = if (button == ViewerButton.PREVIOUS) 1f else -1f
        compose.onNodeWithTag(button.tag).performTouchInput {
            val dragPx = towardsCentre * stripWidthPx * DRAG_WIDTH_FRACTION
            swipe(start = center, end = center + Offset(dragPx, 0f), durationMillis = DRAG_MS)
        }
        compose.waitForIdle()
        pauseForObservation()
    }

    /**
     * Swipes the viewer's page strip with one finger, in one gesture, across [fraction] of its width:
     * [SwipeDirection.FORWARD] drags the Pages leftwards, towards the Setlist's end.
     */
    fun swipeViewer(direction: SwipeDirection, fraction: Float = SWIPE_FRACTION, durationMillis: Long = SWIPE_MS) {
        strip().performTouchInput {
            val half = width * fraction / 2
            val sign = if (direction == SwipeDirection.FORWARD) 1f else -1f
            swipe(
                start = center + Offset(sign * half, 0f),
                end = center - Offset(sign * half, 0f),
                durationMillis = durationMillis,
            )
        }
        compose.waitForIdle()
        pauseForObservation()
    }

    /**
     * Swipes the viewer's page strip forward a short way at a time, slowly, until some of [song]'s
     * 0-based [page] shows: for a zoomed strip, whose Pages are far wider than a swipe.
     */
    fun swipeViewerUntilOnScreen(song: Song, page: Int) {
        var swipes = 0
        while (!isOnScreen(song, page)) {
            check(swipes++ < MAX_SEEKING_SWIPES) { "page ${page + 1} never came on screen" }
            swipeViewer(SwipeDirection.FORWARD, fraction = SEEKING_SWIPE_FRACTION, durationMillis = SEEKING_SWIPE_MS)
        }
    }

    /**
     * Swipes the viewer's page strip forward, one gesture at a time, until the Setlist's end: until the
     * Next button is disabled. Fails if that takes more than [maxSwipes].
     */
    fun swipeViewerToTheEnd(maxSwipes: Int, durationMillis: Long = SWIPE_MS) {
        var swipes = 0
        while (!isNextButtonDisabled()) {
            check(swipes++ < maxSwipes) { "the Setlist's end never came in $maxSwipes swipes" }
            swipeViewer(SwipeDirection.FORWARD, durationMillis = durationMillis)
        }
    }

    private fun isNextButtonDisabled(): Boolean {
        val next = compose.onAllNodesWithTag(ViewerButton.NEXT.tag).fetchSemanticsNodes().singleOrNull()
        return next != null && SemanticsProperties.Disabled in next.config
    }

    /** Pinches the viewer's page strip open, zooming in. */
    fun zoomViewerIn() {
        strip().performTouchInput {
            pinch(
                start0 = center - Offset(PINCH_START_PX, 0f),
                end0 = center - Offset(PINCH_END_PX, 0f),
                start1 = center + Offset(PINCH_START_PX, 0f),
                end1 = center + Offset(PINCH_END_PX, 0f),
            )
        }
        compose.waitForIdle()
        pauseForObservation()
    }

    /** Asserts that [song]'s 0-based [page] comes to lie wholly inside the strip's viewport. */
    fun assertPageFullyVisible(song: Song, page: Int) = eventually("page ${page + 1} is fully visible") {
        isFullyVisible(song, page)
    }

    /**
     * Asserts that [song]'s 0-based [page] comes to sit in the middle of the strip's viewport, as the
     * strip places a Page it opens on when one Page fits and there are Pages on both sides of it.
     */
    fun assertPageCentred(song: Song, page: Int) {
        try {
            eventually("page ${page + 1} is centred") { abs(pageOffCentre(song, page).value) <= CENTRED_SLACK_DP }
        } catch (error: AssertionError) {
            val offCentre = runCatching { pageOffCentre(song, page) }.getOrNull()
            val where = if (offCentre != null) ": it sits $offCentre off centre" else ""
            throw AssertionError("${error.message}$where", error)
        }
    }

    /** How far the centre of [song]'s only 0-based [page] sits from the centre of the strip's viewport. */
    private fun pageOffCentre(song: Song, page: Int): Dp {
        val bounds = pageBounds(song, page).single()
        val viewport = strip().getUnclippedBoundsInRoot()
        return (bounds.left + bounds.right) / 2 - (viewport.left + viewport.right) / 2
    }

    /**
     * Keeps the app bars up, whatever the viewer's timer says, until [clickWhileTheAppBarsHide] hides
     * them.
     */
    fun holdTheAppBars() = graph.chromeHold.hold()

    /**
     * Waits until the only node showing [text] is shown, starts hiding the app bars held by
     * [holdTheAppBars], then, [frames] frames into their animation (with the bars still sliding
     * away), clicks [text], as a reader would tap a button just as the bars go.
     */
    fun clickWhileTheAppBarsHide(text: String, frames: Int) {
        waitForContent(text)
        compose.mainClock.autoAdvance = false
        try {
            compose.runOnUiThread {
                // A hide the viewer's timer sent while held, and another in case it hasn't yet: the
                // second does nothing once the bars are hiding.
                graph.chromeHold.release()
                graph.eventDispatcher.sendEvent(SageEvent.HideUiChrome)
            }
            repeat(frames) { compose.mainClock.advanceTimeByFrame() }
            compose.onNodeWithText(text).performClick()
        } finally {
            compose.mainClock.autoAdvance = true
        }
        compose.waitForIdle()
        pauseForObservation()
    }

    /** Asserts that [song]'s 0-based [page] is cut off by, or outside, the strip's viewport. */
    fun assertPageNotFullyVisible(song: Song, page: Int) =
        check(!isFullyVisible(song, page)) { "page ${page + 1} is fully visible" }

    /** Asserts that some of [song]'s 0-based [page] comes to show inside the strip's viewport. */
    fun assertPageOnScreen(song: Song, page: Int) = eventually("page ${page + 1} is on screen") {
        isOnScreen(song, page)
    }

    /** Asserts that [song]'s 0-based [page] comes to be in the strip, open, whether on screen or not. */
    fun assertPageInStrip(song: Song, page: Int) = eventually("page ${page + 1} is in the strip") {
        pageBounds(song, page).isNotEmpty()
    }

    /** Asserts that [song]'s 0-based [page] isn't in the strip now: its Sheet isn't open. */
    fun assertPageNotInStrip(song: Song, page: Int) =
        check(pageBounds(song, page).isEmpty()) { "page ${page + 1} is in the strip" }

    /** Waits until the reader has started opening [song]'s Sheet. */
    fun awaitSheetOpenStarted(song: Song) = eventually("${song.name}'s Sheet is being opened") {
        sheetOpensOf(song).isNotEmpty()
    }

    /** Asserts that none of [song]'s 0-based [page] shows inside the strip's viewport. */
    fun assertPageNotOnScreen(song: Song, page: Int) =
        check(!isOnScreen(song, page)) { "page ${page + 1} is on screen" }

    /**
     * The space between [before]'s 0-based [beforePage] and [after]'s [afterPage] as the strip shows
     * them, from the right edge of one to the left edge of the other.
     */
    fun spaceBetweenPages(before: Song, beforePage: Int, after: Song, afterPage: Int): Dp {
        val left = pageBounds(before, beforePage).single()
        val right = pageBounds(after, afterPage).single()
        return right.left - left.right
    }

    /** Asserts that [button] is, or comes to be, enabled or disabled as [enabled] says. */
    fun assertViewerButtonEnabled(button: ViewerButton, enabled: Boolean) {
        eventually("${button.name} enabled = $enabled") {
            val node = compose.onAllNodesWithTag(button.tag).fetchSemanticsNodes().singleOrNull()
            node != null && (SemanticsProperties.Disabled !in node.config) == enabled
        }
        if (enabled) {
            compose.onNodeWithTag(button.tag).assertIsEnabled()
        } else {
            compose.onNodeWithTag(button.tag).assertIsNotEnabled()
        }
    }

    /** Asserts that the Turn buttons are, or come to be, shown or hidden as [shown] says. */
    fun assertViewerButtonsShown(shown: Boolean) = eventually("the Turn buttons shown = $shown") {
        ViewerButton.entries.all { compose.onAllNodesWithTag(it.tag).fetchSemanticsNodes().isNotEmpty() == shown }
    }

    /** Asserts that the viewer's state records [page] (0-based) as the Focused page, now or soon. */
    fun assertViewerFocusedPage(page: Int) = eventually("the viewer state's Focused page is $page") {
        viewerViewModel?.uiState?.value?.focusedPage == page
    }

    private fun stripMatcher() = SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange) and
        hasAnyDescendant(hasContentDescription(PAGE_DESCRIPTION_MARK, substring = true))

    private fun strip() = compose.onNode(stripMatcher())

    /** True until the rail or the bottom bar has slid out of the window, which the top bar does with it. */
    private fun isNavBarShown(): Boolean = listOf(NAV_RAIL_TAG, NAV_BAR_TAG).any {
        compose.onAllNodesWithTag(it).fetchSemanticsNodes().isNotEmpty()
    }

    /** True when the strip fills the window. */
    private fun stripFillsRoot(): Boolean {
        fun Dp.matches(other: Dp) = abs((this - other).value) <= ROOT_SLACK_DP

        val root = compose.onNodeWithTag(TestWindow.TAG).getUnclippedBoundsInRoot()
        val strip = strip().getUnclippedBoundsInRoot()
        return strip.left.matches(root.left) &&
            strip.top.matches(root.top) &&
            strip.right.matches(root.right) &&
            strip.bottom.matches(root.bottom)
    }

    /** Waits until the strip's scroll position holds still, so it has finished placing its Page. */
    private fun awaitStripAtRest() {
        var previous: Float? = null
        var unchanged = 0
        compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            val offset = stripRange()?.value?.invoke()
            unchanged = if (offset != null && offset == previous) unchanged + 1 else 0
            previous = offset
            unchanged >= AT_REST_SAMPLES
        }
    }

    private fun stripRange() = compose.onAllNodes(stripMatcher()).fetchSemanticsNodes().singleOrNull()
        ?.config?.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)

    /** True when one of the Pages announced as [song]'s [page] (a repeated Song has several) is whole in view. */
    private fun isFullyVisible(song: Song, page: Int): Boolean {
        val pages = pageBounds(song, page)
        if (pages.isEmpty()) return false
        val viewport = strip().getUnclippedBoundsInRoot()
        val slack = 1.dp
        return pages.any { bounds ->
            bounds.left >= viewport.left - slack && bounds.right <= viewport.right + slack
        }
    }

    /**
     * True when part of one of the Pages announced as [song]'s [page] is in view. A zoomed Page's
     * node is placed where the Page starts, but keeps its unzoomed width.
     */
    private fun isOnScreen(song: Song, page: Int): Boolean {
        val pages = pageBounds(song, page)
        if (pages.isEmpty()) return false
        val viewport = strip().getUnclippedBoundsInRoot()
        val slack = 1.dp
        return pages.any { bounds ->
            bounds.right > viewport.left + slack && bounds.left < viewport.right - slack
        }
    }

    /** Where every Page announced as [song]'s [page] is, in the root's coordinates. */
    private fun pageBounds(song: Song, page: Int): List<DpRect> {
        val matcher = hasContentDescription(pageDescription(song, page))
        val count = compose.onAllNodes(matcher).fetchSemanticsNodes().size
        return (0 until count).map { compose.onAllNodes(matcher)[it].getUnclippedBoundsInRoot() }
    }

    private fun eventually(what: String, condition: () -> Boolean) {
        try {
            compose.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) { condition() }
        } catch (timeout: ComposeTimeoutException) {
            throw AssertionError("Timed out waiting until $what", timeout)
        }
    }

    internal fun pageDescription(song: Song, page: Int) =
        "${song.name} from ${song.gameName}$PAGE_DESCRIPTION_MARK${page + 1}"

    private companion object {
        /** The harness's own load timeout (`waitForContent`). */
        const val LOAD_TIMEOUT_MS = 10_000L

        /** The title Home shows once the shell is up. */
        const val APP_NAME = "VGLeadSheets"

        /** The navigation rail's Home tab, present on every screen once the shell is up. */
        const val NAV_HOME_LABEL = "Home"

        /** The Song detail action that opens the Setlist picker; only Song detail has it. */
        const val ADD_TO_SETLIST = "Add to Setlist"

        /** What every Page's description holds before its number. */
        const val PAGE_DESCRIPTION_MARK = ", page "

        const val QUICK_TAP_GAP_MS = 100L

        /** A swipe across most of the strip, quick enough to count as a deliberate one. */
        const val SWIPE_FRACTION = 0.8f
        const val SWIPE_MS = 300L

        /** A short, slow swipe, which moves the strip less than a Page's unzoomed width. */
        const val SEEKING_SWIPE_FRACTION = 0.3f
        const val SEEKING_SWIPE_MS = 1_000L
        const val MAX_SEEKING_SWIPES = 60

        /** More than half the page width, and short enough to stay inside the strip from a button. */
        const val DRAG_WIDTH_FRACTION = 0.6f
        const val DRAG_MS = 1_000L

        const val PINCH_START_PX = 20f
        const val PINCH_END_PX = 300f

        /** How far the strip's bounds may sit from the window's to count as filling it, in dp. */
        const val ROOT_SLACK_DP = 1f

        /** How far a Page's centre may sit from the viewport's to count as centred, in dp. */
        const val CENTRED_SLACK_DP = 1f

        /** How many times the strip's offset must read the same to count as at rest. */
        const val AT_REST_SAMPLES = 3
    }
}

/**
 * The keys that Turn the viewer (a page-turn pedal sends the page keys), Escape, which leaves it, and
 * the Setlist reader's Retry and Skip for a failed Sheet.
 */
enum class ViewerKey(val key: Key) {
    LEFT(Key.DirectionLeft),
    RIGHT(Key.DirectionRight),
    PAGE_UP(Key.PageUp),
    PAGE_DOWN(Key.PageDown),
    ESCAPE(Key.Escape),
    RETRY(Key.R),
    SKIP(Key.S),
}

/** Which way a swipe moves through the Pages: forward drags them leftwards. */
enum class SwipeDirection { FORWARD, BACKWARD }

/** The viewer's Turn buttons. */
enum class ViewerButton(val tag: String) {
    PREVIOUS(ViewerTags.BUTTON_PREVIOUS),
    NEXT(ViewerTags.BUTTON_NEXT),
}

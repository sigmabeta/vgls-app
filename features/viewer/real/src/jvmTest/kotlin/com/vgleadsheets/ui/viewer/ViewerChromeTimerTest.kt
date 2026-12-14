package com.vgleadsheets.ui.viewer

import com.vgleadsheets.analytics.NoopVglsAnalytics
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.AlternateSettingDataSource
import com.vgleadsheets.environment.Environment
import com.vgleadsheets.model.Song
import com.vgleadsheets.repository.RealSetlistRepository
import com.vgleadsheets.repository.SongLookup
import com.vgleadsheets.repository.SongRepository
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.settings.display.SheetScrollManager
import com.vgleadsheets.settings.part.SelectedPartManager
import com.vgleadsheets.timers.TimerScale
import com.vgleadsheets.urlinfo.UrlInfoProvider
import com.vgleadsheets.wakelocks.WakeLockManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.settings.environment.EnvironmentManager
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.time.JavaTimeProvider
import java.lang.reflect.Proxy
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertTrue

/** The viewer's real-time chrome timer runs through the app's [TimerScale]. */
@OptIn(ExperimentalCoroutinesApi::class)
class ViewerChromeTimerTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `the chrome hides after the scaled delay`() = runTest(dispatcher) {
        val sent = mutableListOf<SageEvent>()
        val viewer = viewer(TimerScale.of(0.04), sent)

        viewer.sendAction(SageAction.Resume)
        runCurrent()
        // 1.5 s scaled by 0.04 is 60 ms.
        advanceTimeBy(59)
        runCurrent()
        assertTrue(SageEvent.HideUiChrome !in sent, "the chrome hid before the scaled 60 ms: $sent")

        advanceTimeBy(2)
        runCurrent()
        assertTrue(SageEvent.HideUiChrome in sent, "the chrome never hid after the scaled 60 ms: $sent")
    }

    @Test
    fun `production identity hides the chrome after the full delay`() = runTest(dispatcher) {
        val sent = mutableListOf<SageEvent>()
        val viewer = viewer(TimerScale.Identity, sent)

        viewer.sendAction(SageAction.Resume)
        runCurrent()
        advanceTimeBy(1_499)
        runCurrent()
        assertTrue(SageEvent.HideUiChrome !in sent, "the chrome hid before 1.5 s: $sent")

        advanceTimeBy(2)
        runCurrent()
        assertTrue(SageEvent.HideUiChrome in sent, "the chrome never hid after 1.5 s: $sent")
    }

    private fun TestScope.viewer(timerScale: TimerScale, sent: MutableList<SageEvent>): ViewerViewModel {
        val dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher)
        val storage = FakeStorage()
        val song = song()
        val songDataSource = object : SongDataSource by unused() {
            override fun getOneById(id: Long) = MutableStateFlow(song)
        }
        val alternateSettings = object : AlternateSettingDataSource {
            override suspend fun toggleAlternate(id: Long) = Unit

            override fun isAlternateSelected(id: Long) = MutableStateFlow(false)
        }
        val songRepository = SongRepository(songDataSource, unused(), alternateSettings)
        val setlistRepository = RealSetlistRepository(
            setlistDataSource = unused(),
            songLookup = SongLookup { null },
            timeProvider = JavaTimeProvider(),
            catalogChanges = MutableStateFlow(0L),
        )
        val historyRepository = SongHistoryRepository(
            songHistoryDataSource = unused(),
            gamePlayCountDataSource = unused(),
            composerPlayCountDataSource = unused(),
            songPlayCountDataSource = unused(),
            tagValuePlayCountDataSource = unused(),
            gameDataSource = unused(),
            composerDataSource = unused(),
            tagValueDataSource = unused(),
            songDataSource = unused(),
            coroutineScope = backgroundScope,
            dispatchers = dispatchers,
            hatchet = RecordingHatchet(),
        )
        val debugSettingsManager = DebugSettingsManager(storage)
        val urlInfoProvider = UrlInfoProvider(
            environmentManager = EnvironmentManager(storage, Environment.entries, Environment.PROD),
            partManager = SelectedPartManager(storage),
            debugSettingsManager = debugSettingsManager,
            coroutineScope = backgroundScope,
            dispatchers = dispatchers,
        )
        return ViewerViewModel(
            stringProvider = FakeStringProvider.ids(),
            songRepository = songRepository,
            setlistRepository = setlistRepository,
            sheetRetention = unused(),
            songHistoryRepository = historyRepository,
            urlInfoProvider = urlInfoProvider,
            generalSettingsManager = GeneralSettingsManager(storage),
            sheetScrollManager = SheetScrollManager(storage),
            wakeLockManager = NoWakeLockManager,
            timerScale = timerScale,
            hatchet = RecordingHatchet(),
            analytics = NoopVglsAnalytics(),
            dispatchers = dispatchers,
            delayManager = NoDelayManager,
            eventDispatcher = recordingDispatcher(sent),
            showDebugProvider = ShowDebugProvider(debugSettingsManager, backgroundScope, dispatchers),
            args = ViewerArgs.Sheet(songId = 1L, page = 0L),
        )
    }

    private fun recordingDispatcher(sent: MutableList<SageEvent>) = object : EventDispatcher {
        override val sendEvent: (SageEvent) -> Unit = { sent += it }
        override fun addEventSink(sink: EventSink) = Unit
        override fun removeEventSink(sink: EventSink) = Unit
    }

    private fun song() = Song(
        id = 1L,
        name = "Some Song",
        filename = "Game - Some Song",
        gameId = 2L,
        gameName = "Game",
        game = null,
        hasVocals = false,
        pageCount = 1,
        altPageCount = 0,
        lyricPageCount = 0,
        composers = null,
        playCount = 0,
        isFavorite = false,
        isAvailableOffline = false,
        isAltSelected = false,
        lastModifiedOnServer = 0L,
        lastDownloaded = 0L,
    )

    private companion object {
        val NoWakeLockManager = object : WakeLockManager {
            override fun keepScreenOn() = Unit

            override fun allowScreenOff() = Unit
        }

        val NoDelayManager = object : DelayManager {
            override fun shouldDelay() = false
        }
    }
}

/** A stand-in for the interface [T] whose every call fails the test; override what a test needs. */
@Suppress("UNCHECKED_CAST")
private inline fun <reified T : Any> unused(): T =
    Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { proxy, method, args ->
        when (method.name) {
            "toString" -> "unused<${T::class.simpleName}>"
            "hashCode" -> System.identityHashCode(proxy)
            "equals" -> proxy === args[0]
            else -> error("Unexpected call to ${T::class.simpleName}.${method.name}")
        }
    } as T

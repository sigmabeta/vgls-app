package com.vgleadsheets.remaster.menu

import com.vgleadsheets.appcomm.VglsEvent
import com.vgleadsheets.model.SheetColorMode
import com.vgleadsheets.offline.OfflineWorkScheduler
import com.vgleadsheets.repository.DbUpdater
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.repository.history.UserContentGenerator
import com.vgleadsheets.repository.history.UserContentMigrator
import com.vgleadsheets.settings.display.SheetColorManager
import com.vgleadsheets.settings.display.SheetScrollManager
import com.vgleadsheets.strings.VglsStringId
import com.vgleadsheets.telemetry.VglsTelemetryAction
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.components.NameCaptionCheckboxListModel
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.settings.ThemeMode
import net.sigmabeta.sage.testing.FakeAnalytics
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.FakeTelemetry
import net.sigmabeta.sage.testing.FakeTelemetryConsent
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.ui.SageSettingsStringId
import net.sigmabeta.sage.ui.settings.SageSettingsAction
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class MenuViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val storage = FakeStorage()
    private val bus = RecordingEventDispatcher()
    private val telemetry = FakeTelemetry()
    private val consent = FakeTelemetryConsent()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel() = MenuViewModel(
        stringProvider = FakeStringProvider.ids(),
        analytics = FakeAnalytics(),
        hatchet = RecordingHatchet(),
        dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher),
        eventDispatcher = bus,
        dbUpdater = object : DbUpdater {
            override val completedRefreshes = MutableStateFlow(0)

            override suspend fun clearSheets() = Unit

            override fun refresh(): Flow<Boolean> = emptyFlow()
        },
        songHistoryRepository = stub<SongHistoryRepository>(fallback = { emptyFlow<Any>() }),
        generalSettingsManager = GeneralSettingsManager(storage),
        debugSettingsManager = DebugSettingsManager(storage),
        sheetColorManager = SheetColorManager(storage),
        sheetScrollManager = SheetScrollManager(storage),
        userContentGenerator = stub<UserContentGenerator>(fallback = { emptyFlow<Int>() }),
        userContentMigrator = stub<UserContentMigrator>(fallback = { emptyFlow<Int>() }),
        appInfo = AppInfo(
            isDebug = true,
            versionName = "2.1.1",
            versionCode = 20101,
            buildTimeMs = null,
            buildBranch = "beta"
        ),
        offlineWorkScheduler = stub<OfflineWorkScheduler>(),
        telemetry = telemetry,
        telemetryConsent = consent,
    )

    @Test
    fun `resume shows the ui chrome and listens on the bus`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.sendAction(SageAction.Resume)
        advanceUntilIdle()

        assertEquals(listOf<SageEvent>(SageEvent.ShowUiChrome), bus.sent)
        assertEquals(listOf<EventSink>(viewModel), bus.sinks)
    }

    @Test
    fun `pause stops listening and the next resume shows the chrome again`() = runTest(dispatcher) {
        val viewModel = viewModel()
        viewModel.sendAction(SageAction.Resume)
        advanceUntilIdle()

        viewModel.sendAction(SageAction.Pause)
        advanceUntilIdle()
        assertEquals(emptyList(), bus.sinks)

        viewModel.sendAction(SageAction.Resume)
        advanceUntilIdle()

        assertEquals(
            listOf<SageEvent>(SageEvent.ShowUiChrome, SageEvent.ShowUiChrome),
            bus.sent
        )
        assertEquals(listOf<EventSink>(viewModel), bus.sinks)
    }

    @Test
    fun `device back navigates back`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.sendAction(SageAction.DeviceBack)
        advanceUntilIdle()

        assertEquals(listOf<SageEvent>(SageEvent.NavigateBack("MenuViewModel")), bus.sent)
    }

    @Test
    fun `app events are forwarded to the dispatcher`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.sendAction(Action.WebsiteLinkClicked)
        advanceUntilIdle()

        assertEquals(listOf<SageEvent>(VglsEvent.WebsiteLinkClicked), bus.sent)
    }

    @Test
    fun `selecting a theme writes the shared setting`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.sendAction(SageSettingsAction.ThemeSelected(ThemeMode.DARK))
        advanceUntilIdle()

        assertEquals("DARK", storage.raw("setting.general.theme"))
        assertEquals(ThemeMode.DARK, viewModel.state.value.themeMode)
    }

    @Test
    fun `the Privacy row shows the app's caption and turns Telemetry off`() = runTest(dispatcher) {
        val viewModel = viewModel()
        // The first read starts the rendering.
        viewModel.uiStateActual.value
        advanceUntilIdle()

        val rows = viewModel.uiStateActual.value.listItems.filterIsInstance<NameCaptionCheckboxListModel>()
        val row = rows.single { it.name == SageSettingsStringId.LABEL_SHARE_TELEMETRY.toString() }
        assertEquals(VglsStringId.SETTINGS_CAPTION_TELEMETRY.toString(), row.caption)
        assertEquals(true, row.checked)
        viewModel.sendAction(SageSettingsAction.TelemetryToggled)
        advanceUntilIdle()

        assertEquals(listOf(false), consent.setEnabledCalls)
    }

    @Test
    fun `each changed setting is recorded once with its new value`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        // The second of each pair comes before the first has been read back.
        viewModel.sendAction(SageSettingsAction.ThemeSelected(ThemeMode.DARK))
        viewModel.sendAction(SageSettingsAction.ThemeSelected(ThemeMode.DARK))
        viewModel.sendAction(Action.SheetColorModeSelected(SheetColorMode.GENTLE))
        viewModel.sendAction(Action.SheetColorModeSelected(SheetColorMode.GENTLE))
        viewModel.sendAction(Action.ScrollFreelyInPortraitClicked)
        viewModel.sendAction(Action.ScrollFreelyInPortraitClicked)
        advanceUntilIdle()
        val keepScreenOn = checkNotNull(viewModel.state.value.appState.keepScreenOn)
        viewModel.sendAction(Action.KeepScreenOnClicked)
        advanceUntilIdle()
        viewModel.sendAction(Action.KeepScreenOnClicked)
        advanceUntilIdle()

        assertEquals(
            listOf(
                "theme=dark",
                "sheet_colors=gentle",
                "scroll_freely=on",
                if (keepScreenOn) "keep_screen_on=off" else "keep_screen_on=on",
                if (keepScreenOn) "keep_screen_on=on" else "keep_screen_on=off",
            ),
            telemetry.calls.map { call ->
                val change = call as FakeTelemetry.Call.Action
                assertEquals(VglsTelemetryAction.SETTING_CHANGED, change.action)
                change.detail?.wireValue
            },
        )
    }

    @Test
    fun `a setting changed, changed back and changed again in quick succession is three changes`() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()

            // None of these has been read back before the next.
            listOf(ThemeMode.DARK, ThemeMode.SYSTEM, ThemeMode.DARK).forEach {
                viewModel.sendAction(SageSettingsAction.ThemeSelected(it))
            }
            listOf(SheetColorMode.GENTLE, SheetColorMode.LIGHT, SheetColorMode.GENTLE).forEach {
                viewModel.sendAction(Action.SheetColorModeSelected(it))
            }
            advanceUntilIdle()

            assertEquals(
                listOf(
                    "theme=dark",
                    "theme=system",
                    "theme=dark",
                    "sheet_colors=gentle",
                    "sheet_colors=light",
                    "sheet_colors=gentle",
                ),
                telemetry.calls.map { (it as FakeTelemetry.Call.Action).detail?.wireValue },
            )
        }

    @Test
    fun `picking the value a setting already has records nothing`() = runTest(dispatcher) {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.sendAction(SageSettingsAction.ThemeSelected(viewModel.state.value.themeMode))
        viewModel.sendAction(Action.SheetColorModeSelected(viewModel.state.value.appState.sheetColorMode))
        advanceUntilIdle()

        assertEquals(emptyList(), telemetry.calls.toList())
    }

    private class RecordingEventDispatcher : EventDispatcher {
        val sent = mutableListOf<SageEvent>()
        val sinks = mutableListOf<EventSink>()

        override val sendEvent: (SageEvent) -> Unit = { sent += it }

        override fun addEventSink(sink: EventSink) {
            if (sink !in sinks) sinks += sink
        }

        override fun removeEventSink(sink: EventSink) {
            sinks -= sink
        }
    }
}

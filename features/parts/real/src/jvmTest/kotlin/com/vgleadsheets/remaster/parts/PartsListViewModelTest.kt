package com.vgleadsheets.remaster.parts

import com.vgleadsheets.settings.part.SelectedPartManager
import com.vgleadsheets.telemetry.VglsTelemetryAction
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.testing.FakeAnalytics
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.FakeTelemetry
import net.sigmabeta.sage.testing.RecordingHatchet
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** What picking a part records in Telemetry. */
@OptIn(ExperimentalCoroutinesApi::class)
class PartsListViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val telemetry = FakeTelemetry()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `only a part that differs from the one in use is a change`() = runTest(dispatcher) {
        val dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher)
        val viewModel = PartsListViewModel(
            stringProvider = FakeStringProvider.ids(),
            analytics = FakeAnalytics(),
            hatchet = RecordingHatchet(),
            dispatchers = dispatchers,
            delayManager = DelayManager.NONE,
            eventDispatcher = stub<EventDispatcher>("getSendEvent" to { _ -> { _: SageEvent -> } }, fallback = {}),
            showDebugProvider = ShowDebugProvider(DebugSettingsManager(FakeStorage()), backgroundScope, dispatchers),
            selectedPartManager = SelectedPartManager(FakeStorage()),
            telemetry = telemetry,
        )
        advanceUntilIdle()

        // C is the part a new install starts with. The repeated ones come before the first has been read back.
        listOf(PartSelectorOption.C, PartSelectorOption.B, PartSelectorOption.B, PartSelectorOption.VOCAL).forEach {
            viewModel.sendAction(Action.PartSelected(it))
        }
        advanceUntilIdle()

        val calls = telemetry.calls.map { it as FakeTelemetry.Call.Action }
        assertEquals(listOf(VglsTelemetryAction.SETTING_CHANGED), calls.map { it.action }.distinct())
        assertEquals(listOf("part=b", "part=vocal"), calls.map { it.detail?.wireValue })
    }
}

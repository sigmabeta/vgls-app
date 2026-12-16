package com.vgleadsheets.nav

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import com.vgleadsheets.model.time.Time
import com.vgleadsheets.notif.createNotifManager
import com.vgleadsheets.repository.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.testing.FakeAnalytics
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.RecordingHatchet
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@OptIn(ExperimentalCoroutinesApi::class)
class NavViewModelSnackbarTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(): NavViewModel {
        val dispatchers = SageDispatchers(dispatcher, dispatcher, dispatcher, dispatcher)
        val debugSettingsManager = DebugSettingsManager(FakeStorage())
        val viewModel = NavViewModel(
            dispatchers = dispatchers,
            delayManager = object : DelayManager {
                override fun shouldDelay() = false
            },
            hatchet = RecordingHatchet(),
            analytics = FakeAnalytics(),
            eventDispatcher = RecordingEventDispatcher(),
            notifManager = createNotifManager(FakeStorage(), backgroundScope, RecordingHatchet()),
            updateManager = FakeUpdateManager(),
            debugSettingsManager = debugSettingsManager,
            stringProvider = FakeStringProvider.ids(),
            showDebugProvider = ShowDebugProvider(debugSettingsManager, backgroundScope, dispatchers),
        )
        viewModel.snackbarScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        viewModel.snackbarHostState = SnackbarHostState()
        return viewModel
    }

    @Test
    fun `a plain snackbar uses the short default duration`() = runTest(dispatcher) {
        val viewModel = viewModel()

        viewModel.sendEvent(
            SageEvent.ShowSnackbar(
                message = "Hello",
                withDismissAction = false,
                source = "test",
            )
        )
        runCurrent()

        val data = assertNotNull(viewModel.snackbarHostState.currentSnackbarData)
        assertEquals(SnackbarDuration.Short, data.visuals.duration)
        data.dismiss()
        runCurrent()
    }

    @Test
    fun `a snackbar with an action uses the indefinite default duration`() = runTest(dispatcher) {
        val viewModel = viewModel()
        val sent = mutableListOf<SageAction>()
        val details = SageEvent.ShowSnackbar.SnackbarActionDetails(
            actionSink = ActionSink { sent += it },
            clickAction = SageAction.KeepScreenOnSnackCtaClicked,
            clickActionLabel = "Keep screen on",
        )

        viewModel.sendEvent(
            SageEvent.ShowSnackbar(
                message = "Screen off",
                withDismissAction = false,
                actionDetails = details,
                source = "test",
            )
        )
        runCurrent()

        val data = assertNotNull(viewModel.snackbarHostState.currentSnackbarData)
        assertEquals(SnackbarDuration.Indefinite, data.visuals.duration)
        data.performAction()
        runCurrent()
        assertEquals(listOf<SageAction>(SageAction.KeepScreenOnSnackCtaClicked), sent)
    }
}

private class RecordingEventDispatcher : EventDispatcher {
    override val sendEvent: (SageEvent) -> Unit = {}

    override fun addEventSink(sink: EventSink) = Unit

    override fun removeEventSink(sink: EventSink) = Unit
}

private class FakeUpdateManager : UpdateManager {
    override fun refresh() = Unit

    override fun getLastApiUpdateTime(): Flow<Time> = flowOf(Time(id = 0, timeMs = 0L))

    override suspend fun refreshAndAwait() = true
}

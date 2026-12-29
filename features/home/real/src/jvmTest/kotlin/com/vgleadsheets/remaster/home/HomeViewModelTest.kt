package com.vgleadsheets.remaster.home

import com.vgleadsheets.repository.RandomRepository
import com.vgleadsheets.repository.TagRepository
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.home.HomeModule
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.testing.single
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun everyModuleHearsTheActionsHomeHandles() = runTest(dispatcher) {
        val modules = listOf(ListeningModule("First"), ListeningModule("Second"))
        val dispatchers = SageDispatchers.single(dispatcher)
        val viewModel = HomeViewModel(
            stringProvider = FakeStringProvider.ids(),
            hatchet = RecordingHatchet(),
            dispatchers = dispatchers,
            delayManager = DelayManager.NONE,
            eventDispatcher = stub<EventDispatcher>("getSendEvent" to { { _: SageEvent -> } }, fallback = { }),
            showDebugProvider = ShowDebugProvider(DebugSettingsManager(FakeStorage()), backgroundScope, dispatchers),
            homeModuleProvider = object : HomeModuleProvider {
                override val modules = modules
            },
            tagRepository = stub<TagRepository>(),
            randomRepository = stub<RandomRepository>(),
            threeTenTime = stub(),
            sectionOrder = ArrivalHomeSectionOrder,
        )

        listOf(SageAction.Resume, Action.MostPlaysSongClicked(1L), SageAction.Pause).forEach(viewModel::sendAction)
        advanceUntilIdle()

        val handled = listOf(
            SageAction.InitNoArgs,
            SageAction.Resume,
            Action.MostPlaysSongClicked(1L),
            SageAction.Pause,
        )
        modules.forEach { assertEquals(it.id, handled, it.heard) }
    }

    private class ListeningModule(override val id: String) : HomeModule {
        val heard = mutableListOf<SageAction>()

        override val priority = Priority.MID.ordinal

        override fun state(): Flow<LCE<HomeModuleSection>> = emptyFlow()

        override fun onAction(action: SageAction) {
            heard += action
        }
    }
}

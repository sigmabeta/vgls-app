package com.vgleadsheets.remaster.home

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.SectionHeaderListModel
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.home.HomeModule
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.home.asSectionStates
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.single
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A module collected once for the app's lifetime, as Home sees it. */
@OptIn(ExperimentalCoroutinesApi::class)
class StartedHomeModuleTest {
    @Test
    fun aModuleThatHasPublishedNothingYetIsStillWaitedFor() = runTest {
        val source = MutableSharedFlow<LCE<HomeModuleSection>>()
        val slow = started(TestModule("Slow", Priority.HIGHEST, source))
        val quick = started(TestModule("Quick", Priority.HIGH, flowOf(content("Quick"))))
        var state = State.awaiting(listOf(slow, quick), ArrivalHomeSectionOrder)
        listOf(slow, quick).forEach { module ->
            module.state()
                .onEach { state = state.withReport(module.id, it) }
                .launchIn(backgroundScope)
        }
        runCurrent()

        assertEquals(emptyList<Long>(), keys(state))

        source.emit(LCE.Uninitialized)
        runCurrent()

        assertEquals(listOf("Quick"), headers(state))
    }

    @Test
    fun aReopenedHomeGetsTheLastStateWithoutLoadingAgain() = runTest {
        var collections = 0
        val module = started(
            TestModule(
                "Counted",
                Priority.MID,
                flow {
                    collections++
                    emit(LCE.Loading("load"))
                    emit(content("Counted"))
                },
            ),
        )
        runCurrent()

        assertEquals(content("Counted"), module.state().first())
        assertEquals(content("Counted"), module.state().first())
        assertEquals(1, collections)
    }

    @Test
    fun aFailedLoadReachesEveryHomeIncludingOneOpenedLater() = runTest {
        val failure = IllegalStateException("boom")
        val source = MutableSharedFlow<HomeModuleSection?>()
        val module = started(
            TestModule("Broken", Priority.MID, source.onEach { throw failure }.asSectionStates("Broken")),
        )
        val seen = mutableListOf<LCE<HomeModuleSection>>()
        module.state().onEach { seen += it }.launchIn(backgroundScope)
        runCurrent()

        source.emit(null)
        runCurrent()

        val failed = LCE.Error("home.Broken.load", failure)
        assertEquals(listOf(LCE.Loading("home.Broken.load"), failed), seen)
        assertEquals(failed, module.state().first())
    }

    @Test
    fun aSlowCollectorGetsTheLatestStateNotEveryOneItMissed() = runTest {
        val source = MutableSharedFlow<LCE<HomeModuleSection>>()
        val module = started(TestModule("Busy", Priority.MID, source))
        val seen = mutableListOf<LCE<HomeModuleSection>>()
        module.state()
            .onEach {
                seen += it
                delay(1_000)
            }
            .launchIn(backgroundScope)
        runCurrent()

        listOf("First", "Second", "Third").forEach {
            source.emit(content(it))
            runCurrent()
        }
        advanceTimeBy(5_000)

        assertEquals(listOf(content("First"), content("Third")), seen)
    }

    @Test
    fun theDebugDelayPostponesEveryStateButTheFirst() = runTest {
        val arrivals = mutableListOf<Pair<LCE<HomeModuleSection>, Long>>()
        val module = started(
            TestModule("Delayed", Priority.MID, flowOf(LCE.Loading("load"), content("Delayed"))),
            delayManager = object : DelayManager {
                override fun shouldDelay() = true
            },
        )
        module.state().onEach { arrivals += it to currentTime }.launchIn(backgroundScope)
        runCurrent()

        assertEquals(listOf(LCE.Loading("load") to 0L), arrivals)

        advanceTimeBy(5_001)

        assertEquals(content("Delayed"), arrivals.last().first)
        assertTrue("arrived at ${arrivals.last().second} ms", arrivals.last().second in 1_000L..5_000L)
    }

    @Test
    fun aStartedModuleKeepsItsSettingsAndHearsActions() = runTest {
        val module = TestModule("Plain", Priority.LOW, flowOf(LCE.Uninitialized))

        val started = started(module)
        started.onAction(SageAction.Noop)

        assertEquals("Plain", started.id)
        assertEquals(Priority.LOW.ordinal, started.priority)
        assertEquals(LoadingType.NOTIF, started.loadingType)
        assertEquals(true, started.singleItemAsCard)
        assertEquals(listOf<SageAction>(SageAction.Noop), module.heard)
    }

    private fun TestScope.started(module: HomeModule, delayManager: DelayManager = DelayManager.NONE) =
        module.startedIn(
            scope = backgroundScope,
            dispatchers = SageDispatchers.single(UnconfinedTestDispatcher(testScheduler)),
            delayManager = delayManager,
        )

    private fun keys(state: State) = state.toActual(FakeStringProvider.ids()).listItems.map { it.dataId }

    private fun headers(state: State) = state.toActual(FakeStringProvider.ids())
        .listItems
        .filterIsInstance<SectionHeaderListModel>()
        .map { it.title }

    private fun content(title: String): LCE<HomeModuleSection> = LCE.Content(
        HomeModuleSection(title = title, items = persistentListOf(SectionHeaderListModel("$title item"))),
    )

    private class TestModule(
        override val id: String,
        priority: Priority,
        private val states: Flow<LCE<HomeModuleSection>>,
    ) : HomeModule {
        val heard = mutableListOf<SageAction>()

        override val priority = priority.ordinal
        override val singleItemAsCard = true
        override val loadingType = LoadingType.NOTIF

        override fun state() = states

        override fun onAction(action: SageAction) {
            heard += action
        }
    }
}

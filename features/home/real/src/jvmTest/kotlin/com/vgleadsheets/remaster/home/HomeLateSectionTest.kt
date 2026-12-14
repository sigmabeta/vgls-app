package com.vgleadsheets.remaster.home

import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.NoopListModel
import net.sigmabeta.sage.components.NotifListModel
import net.sigmabeta.sage.components.SectionHeaderListModel
import net.sigmabeta.sage.testing.FakeStringProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Home's list as its modules report, in whatever order they report. Home's list keeps its first visible
 * item in place when items arrive above it, so an item first shown at the top must stay at the top for as
 * long as it is shown: otherwise Home opens scrolled down.
 */
class HomeLateSectionTest {
    private val strings = FakeStringProvider.ids()

    @Test
    fun nothingAfterAModuleThatHasNotReportedIsShown() {
        val state = State.awaiting(MODULES.map { it.details }, ArrivalHomeSectionOrder)
            .report(RECENT, RECENT.loaded)
            .report(PLAYS, PLAYS.loaded)
            .report(GAMES, GAMES.loaded)

        assertEquals(emptyList<Long>(), keys(state))
    }

    @Test
    fun aLateModuleGoesAboveTheSectionsItWasHoldingBack() {
        val state = State.awaiting(MODULES.map { it.details }, ArrivalHomeSectionOrder)
            .report(RECENT, RECENT.loaded)
            .report(PLAYS, PLAYS.loaded)
            .report(GAMES, GAMES.loaded)
            .report(NOTIF, NOTIF.loading)

        // While the notifications load, the priority below them shows and the one below that waits.
        assertEquals(NOTIF.loadingKeys + RECENT.loadedKeys + PLAYS.loadedKeys, keys(state))
    }

    @Test
    fun theFirstItemShownStaysFirstWhileItIsShownForEveryReportOrderOnAFirstOpen() {
        val reports = MODULES.map { module -> listOf(module to module.loading, module to module.loaded) }

        assertTopStaysPut(interleavings(reports))
    }

    @Test
    fun theFirstItemShownStaysFirstWhileItIsShownForEveryReportOrderOnAReopen() {
        val reports = MODULES.map { module -> listOf(module to module.loaded) }

        assertTopStaysPut(interleavings(reports))
    }

    @Test
    fun equalRankSectionsKeepTheOrderTheirModulesReportedIn() {
        val state = State.awaiting(MODULES.map { it.details }, ArrivalHomeSectionOrder)
            .report(NOTIF, NOTIF.loaded)
            .report(PLAYS, PLAYS.loaded)
            .report(GAMES, GAMES.loaded)
            .report(RECENT, RECENT.loaded)

        assertEquals(listOf(PLAYS.title, RECENT.title, GAMES.title), titles(state))
    }

    @Test
    fun anAlreadyReportedEmptySectionDoesNotJumpAboveTheTopWhenItFillsLater() {
        val modules = listOf(NOTIF, RECENT)
        val sectionOrders = listOf(ArrivalHomeSectionOrder, ProviderHomeSectionOrder(modules.map { it.name }))

        sectionOrders.forEach { sectionOrder ->
            val before = State.awaiting(modules.map { it.details }, sectionOrder)
                .report(NOTIF, NOTIF.loaded)
                .report(RECENT, RECENT.loaded)
            val firstShown = keys(before).first()

            val after = before.report(NOTIF, NOTIF.shownWithItems)

            assertTrue("$sectionOrder: the filled section is shown", NOTIF.shownKeys.single() in keys(after))
            assertEquals("$sectionOrder: the top item stays first", firstShown, keys(after).first())
        }
    }

    @Test
    fun anUninitializedReportLeavesTheModuleWaiting() {
        val state = State.awaiting(MODULES.map { it.details }, ArrivalHomeSectionOrder)
            .report(NOTIF, LCE.Uninitialized)
            .report(RECENT, RECENT.loaded)

        assertEquals(emptyList<Long>(), keys(state))
    }

    /**
     * For every report order, under both section orders: an item shown first is, in every later list
     * that still shows it, still first. Compose may skip any of the states in between, so every later
     * list counts, not just the next one.
     */
    private fun assertTopStaysPut(orders: List<List<Pair<TestModule, LCE<HomeModuleState>>>>) {
        val sectionOrders = listOf(ArrivalHomeSectionOrder, ProviderHomeSectionOrder(MODULES.map { it.name }))

        sectionOrders.forEach { sectionOrder ->
            orders.forEach { order ->
                val lists = order
                    .runningFold(State.awaiting(MODULES.map { it.details }, sectionOrder)) { state, (module, report) ->
                        state.report(module, report)
                    }
                    .map { keys(it) }

                lists.forEachIndexed { shownAt, shown ->
                    val top = shown.firstOrNull() ?: return@forEachIndexed
                    lists.drop(shownAt + 1).forEach { later ->
                        val index = later.indexOf(top)
                        if (index > 0) {
                            fail(
                                "$sectionOrder, reports ${order.map { it.describe() }}: " +
                                    "$top went from the top of $shown to index $index of $later",
                            )
                        }
                    }
                }
                assertTrue(lists.last().isNotEmpty())
            }
        }
    }

    private fun State.report(module: TestModule, report: LCE<HomeModuleState>) = withReport(module.details, report)

    private fun keys(state: State) = state.toActual(strings).listItems.map { it.dataId }

    private fun titles(state: State) =
        state.toActual(strings).listItems.filterIsInstance<SectionHeaderListModel>().map { it.title }

    private fun <T> interleavings(sequences: List<List<T>>): List<List<T>> {
        val remaining = sequences.filter { it.isNotEmpty() }
        if (remaining.isEmpty()) return listOf(emptyList())

        return remaining.indices.flatMap { index ->
            val head = remaining[index].first()
            val rest = remaining.mapIndexed { i, sequence -> if (i == index) sequence.drop(1) else sequence }
            interleavings(rest).map { listOf(head) + it }
        }
    }

    private fun Pair<TestModule, LCE<HomeModuleState>>.describe(): String {
        val data = (second as LCE.Content).data
        return "${first.name}:${if (data.isLoading) "loading" else "loaded"}"
    }

    /** A module as Home's state sees it: what it reports while loading, and once loaded. */
    private class TestModule(
        val name: String,
        val priority: Priority,
        val title: String?,
        val shownWhenLoaded: Boolean,
    ) {
        val details = ModuleDetails(name, priority)

        val loading: LCE<HomeModuleState> =
            LCE.Content(HomeModule.loadingStateFromName(title ?: "Unknown Module", title, LoadingType.SQUARE))

        val loaded: LCE<HomeModuleState> = LCE.Content(
            HomeModuleState(moduleName = name, shouldShow = shownWhenLoaded, title = title),
        )

        val shownWithItems: LCE<HomeModuleState> = LCE.Content(
            HomeModuleState(
                moduleName = name,
                shouldShow = true,
                title = title,
                items = listOf(
                    NotifListModel(
                        dataId = 1L,
                        title = "Notification",
                        description = "",
                        actionLabel = "",
                        action = SageAction.Noop,
                        isError = false,
                    ),
                ),
            ),
        )

        val loadingKeys get() = (loading as LCE.Content).data.toListItemsKeys()

        val loadedKeys get() = (loaded as LCE.Content).data.toListItemsKeys()

        val shownKeys get() = (shownWithItems as LCE.Content).data.toListItemsKeys()

        private fun HomeModuleState.toListItemsKeys() =
            toListItems().filterNot { it is NoopListModel }.map { it.dataId }
    }

    private companion object {
        /** Like the notifications: the top section, with no header, and nothing to show once loaded. */
        val NOTIF = TestModule("NotifModule", Priority.HIGHEST, title = null, shownWhenLoaded = false)
        val RECENT = TestModule("RecentSongsModule", Priority.HIGH, title = "Jump Back In", shownWhenLoaded = true)
        val PLAYS = TestModule("MostPlaysSongsModule", Priority.HIGH, title = "Most Plays", shownWhenLoaded = true)
        val GAMES = TestModule("MostPlaysGamesModule", Priority.MID, title = "Games", shownWhenLoaded = true)

        val MODULES = listOf(NOTIF, RECENT, PLAYS, GAMES)
    }
}

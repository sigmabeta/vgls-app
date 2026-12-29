package com.vgleadsheets.remaster.home

import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.components.ErrorStateListModel
import net.sigmabeta.sage.components.NotifListModel
import net.sigmabeta.sage.components.SectionHeaderListModel
import net.sigmabeta.sage.home.HomeModule
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.home.toListItems
import net.sigmabeta.sage.home.toSections
import net.sigmabeta.sage.home.withReport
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
        val state = State.awaiting(MODULES, ArrivalHomeSectionOrder)
            .report(RECENT, RECENT.loaded)
            .report(PLAYS, PLAYS.loaded)
            .report(GAMES, GAMES.loaded)

        assertEquals(emptyList<Long>(), keys(state))
    }

    @Test
    fun aLateModuleGoesAboveTheSectionsItWasHoldingBack() {
        val state = State.awaiting(MODULES, ArrivalHomeSectionOrder)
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
        val state = State.awaiting(MODULES, ArrivalHomeSectionOrder)
            .report(NOTIF, NOTIF.loaded)
            .report(PLAYS, PLAYS.loaded)
            .report(GAMES, GAMES.loaded)
            .report(RECENT, RECENT.loaded)

        assertEquals(listOf(PLAYS.title, RECENT.title, GAMES.title), titles(state))
    }

    @Test
    fun anAlreadyReportedEmptySectionDoesNotJumpAboveTheTopWhenItFillsLater() {
        val modules = listOf(NOTIF, RECENT)
        val sectionOrders = listOf(ArrivalHomeSectionOrder, ProviderHomeSectionOrder(modules.map { it.id }))

        sectionOrders.forEach { sectionOrder ->
            val before = State.awaiting(modules, sectionOrder)
                .report(NOTIF, NOTIF.loaded)
                .report(RECENT, RECENT.loaded)
            val firstShown = keys(before).first()

            val after = before.report(NOTIF, NOTIF.shownWithItems)

            assertTrue("$sectionOrder: the filled section is shown", NOTIF.shownKeys.single() in keys(after))
            assertEquals("$sectionOrder: the top item stays first", firstShown, keys(after).first())
        }
    }

    @Test
    fun aReportOfNothingToShowReleasesTheSectionsBelow() {
        val waiting = State.awaiting(listOf(NOTIF, RECENT), ArrivalHomeSectionOrder)
            .report(RECENT, RECENT.loaded)

        assertEquals(emptyList<Long>(), keys(waiting))
        assertEquals(RECENT.loadedKeys, keys(waiting.report(NOTIF, LCE.Uninitialized)))
    }

    @Test
    fun aFailedSectionIsShownAndHidesNothingBelowIt() {
        val state = State.awaiting(MODULES, ArrivalHomeSectionOrder)
            .report(NOTIF, NOTIF.loaded)
            .report(RECENT, LCE.Error("load", IllegalStateException("boom")))
            .report(PLAYS, PLAYS.loaded)
            .report(GAMES, GAMES.loaded)

        val items = state.toActual(strings).listItems
        assertEquals(
            "Failed to load data for home.RecentSongsModule.load.",
            (items.first() as ErrorStateListModel).errorString,
        )
        assertEquals(PLAYS.loadedKeys + GAMES.loadedKeys, items.drop(1).map { it.dataId })
    }

    /**
     * For every report order, under both section orders: an item shown first is, in every later list
     * that still shows it, still first. Compose may skip any of the states in between, so every later
     * list counts, not just the next one.
     */
    private fun assertTopStaysPut(orders: List<List<Pair<TestModule, LCE<HomeModuleSection>>>>) {
        val sectionOrders = listOf(ArrivalHomeSectionOrder, ProviderHomeSectionOrder(MODULES.map { it.id }))

        sectionOrders.forEach { sectionOrder ->
            orders.forEach { order ->
                val lists = order
                    .runningFold(State.awaiting(MODULES, sectionOrder)) { state, (module, report) ->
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

    private fun State.report(module: TestModule, report: LCE<HomeModuleSection>) = withReport(module.id, report)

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

    private fun Pair<TestModule, LCE<HomeModuleSection>>.describe() =
        "${first.id}:${if (second is LCE.Loading) "loading" else "loaded"}"

    /** A module as Home's state sees it: what it reports while loading, and once loaded. */
    private class TestModule(
        override val id: String,
        priority: Priority,
        val title: String?,
        shownWhenLoaded: Boolean,
    ) : HomeModule {
        override val priority = priority.ordinal
        override val showHeader = title != null
        override val singleItemAsCard = true

        val loading: LCE<HomeModuleSection> = LCE.Loading("load")

        val shownWithItems: LCE<HomeModuleSection> = LCE.Content(
            HomeModuleSection(
                title = title.orEmpty(),
                items = persistentListOf(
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

        val loaded: LCE<HomeModuleSection> = if (shownWhenLoaded) shownWithItems else LCE.Uninitialized

        val loadingKeys get() = keysOf(loading)

        val loadedKeys get() = keysOf(loaded)

        val shownKeys get() = keysOf(shownWithItems)

        override fun state(): Flow<LCE<HomeModuleSection>> = emptyFlow()

        /** The rows this module's section alone gives for [report]. */
        private fun keysOf(report: LCE<HomeModuleSection>) =
            listOf(this).toSections().withReport(id, report).single().toListItems().map { it.dataId }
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

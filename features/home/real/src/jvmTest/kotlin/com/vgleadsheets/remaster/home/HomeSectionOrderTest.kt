package com.vgleadsheets.remaster.home

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.SectionHeaderListModel
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.home.HomeSectionState
import net.sigmabeta.sage.testing.FakeStringProvider
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeSectionOrderTest {
    private val names = listOf("Alpha", "Bravo", "Charlie", "Delta")

    @Test
    fun providerOrderGivesTheSameListForEveryArrivalOrder() {
        val order = ProviderHomeSectionOrder(names)

        permutations(names).forEach { arrival ->
            assertEquals(arrival.toString(), names, titles(stateArriving(arrival, order)))
        }
    }

    @Test
    fun providerOrderStillSortsByPriorityFirst() {
        val order = ProviderHomeSectionOrder(listOf("Late", "Early"))
        val state = State(
            sectionOrder = order,
            sections = persistentListOf(
                section("Late", Priority.LOW),
                section("Early", Priority.HIGH),
            ),
        )

        assertEquals(listOf("Early", "Late"), titles(state))
    }

    @Test
    fun arrivalOrderKeepsEqualPrioritySectionsInTheOrderTheyArrived() {
        permutations(names).forEach { arrival ->
            assertEquals(arrival.toString(), arrival, titles(stateArriving(arrival, ArrivalHomeSectionOrder)))
        }
    }

    @Test
    fun stateUsesArrivalOrderUnlessToldOtherwise() {
        val arrival = listOf("Delta", "Alpha")
        val state = State(sections = arrival.map { section(it) }.toImmutableList())

        assertEquals(arrival, titles(state))
    }

    private fun stateArriving(arrival: List<String>, order: HomeSectionOrder) = State(
        sectionOrder = order,
        sections = arrival.map { section(it) }.toImmutableList(),
    )

    private fun section(name: String, priority: Priority = Priority.MID) = HomeSectionState(
        id = name,
        priority = priority.ordinal,
        lce = LCE.Content(
            HomeModuleSection(title = name, items = persistentListOf(SectionHeaderListModel("$name item"))),
        ),
        hasEmitted = true,
        singleItemAsCard = true,
    )

    private fun titles(state: State): List<String> {
        val strings = FakeStringProvider.throwing()

        return state.toListItems(strings).filterIsInstance<SectionHeaderListModel>().map { it.title }
    }

    private fun <T> permutations(items: List<T>): List<List<T>> =
        if (items.size <= 1) {
            listOf(items)
        } else {
            items.flatMap { head -> permutations(items - head).map { listOf(head) + it } }
        }
}

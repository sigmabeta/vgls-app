package com.vgleadsheets.search

import com.vgleadsheets.model.history.SearchHistoryEntry
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.SearchHistoryListModel
import net.sigmabeta.sage.testing.FakeStringProvider
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchStateTest {
    @Test
    fun `recent searches name each search in their remove button`() {
        val state = SearchState(
            searchHistory = LCE.Content(
                listOf(
                    SearchHistoryEntry(id = 1L, query = "chrono", timeMs = 0L),
                    SearchHistoryEntry(id = 2L, query = "final fantasy", timeMs = 0L),
                )
            )
        )

        val rows = state.toListItems(FakeStringProvider.prefixed())
            .filterIsInstance<SearchHistoryListModel>()

        assertEquals(
            listOf(
                "ACCY_CDESC_REMOVE_RECENT_SEARCH:chrono",
                "ACCY_CDESC_REMOVE_RECENT_SEARCH:final fantasy",
            ),
            rows.map { it.removeDescription },
        )
    }
}

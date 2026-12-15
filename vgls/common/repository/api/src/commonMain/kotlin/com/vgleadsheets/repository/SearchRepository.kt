package com.vgleadsheets.repository

import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.history.SearchHistoryEntry
import kotlinx.coroutines.flow.Flow

/**
 * Searches the catalog by name and alias, and keeps the musician's recent searches. A match found by
 * alias is named "Name (Alias)"; each item appears once.
 */
interface SearchRepository {
    fun getRecentSearches(): Flow<List<SearchHistoryEntry>>

    suspend fun addToSearchHistory(query: String)

    suspend fun removeFromSearchHistory(id: Long)

    fun searchSongsCombined(searchQuery: String): Flow<List<Song>>

    fun searchGamesCombined(searchQuery: String): Flow<List<Game>>

    fun searchComposersCombined(searchQuery: String): Flow<List<Composer>>
}

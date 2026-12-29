package com.vgleadsheets.repository

import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import kotlinx.coroutines.flow.Flow

/**
 * Picks catalog items at random; the same non-null `seed` picks the same items again.
 *
 * The single-item pickers emit nothing while the catalog is empty.
 */
interface RandomRepository {
    fun getRandomSong(seed: Long? = null): Flow<Song>

    /** Up to [count] distinct random Songs; none while the catalog is empty. */
    fun getRandomSongs(count: Int, seed: Long? = null): Flow<List<Song>>

    fun getRandomComposer(seed: Long? = null): Flow<Composer>

    fun getRandomGame(seed: Long? = null): Flow<Game>
}

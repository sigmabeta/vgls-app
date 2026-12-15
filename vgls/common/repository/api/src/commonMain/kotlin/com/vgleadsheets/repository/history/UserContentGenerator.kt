package com.vgleadsheets.repository.history

import kotlinx.coroutines.flow.Flow

/** Fills the play history with random plays, for debugging; each flow emits how many plays it added. */
interface UserContentGenerator {
    fun generateRandomUserData(): Flow<Int>

    fun generateRandomUserDataLegacy(): Flow<Int>
}

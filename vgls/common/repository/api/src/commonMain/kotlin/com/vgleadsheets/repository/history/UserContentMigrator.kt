package com.vgleadsheets.repository.history

import kotlinx.coroutines.flow.Flow

/** Moves the legacy per-Song play counts into the play history. */
interface UserContentMigrator {
    /** Migrates once the catalog has Songs; emits how many plays it added. */
    fun migrateUserData(): Flow<Int>
}

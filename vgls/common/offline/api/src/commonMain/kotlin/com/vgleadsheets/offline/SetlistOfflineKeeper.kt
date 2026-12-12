package com.vgleadsheets.offline

import kotlinx.coroutines.flow.Flow

/**
 * Download Setlist: keeps a Setlist's Sheets (every part and alternate of every Song) in the shared
 * PDF store, and keeps that set complete while the app is open and online.
 */
interface SetlistOfflineKeeper {
    /** Where the Setlist's offline copy stands, updated as it changes. */
    fun status(setlistId: Long): Flow<SetlistOfflineStatus>

    /** Download Setlist: keep it offline from now on. */
    suspend fun keep(setlistId: Long)

    /** Cancel: stop downloading it, keeping what has downloaded, until [resume]. */
    suspend fun cancel(setlistId: Long)

    /** Resume a cancelled download. */
    suspend fun resume(setlistId: Long)

    /** Stop keeping it offline. Its downloaded Sheets stay where they are. */
    suspend fun stopKeeping(setlistId: Long)
}

/** Where a Setlist's offline copy stands. */
sealed interface SetlistOfflineStatus {
    /** Nobody asked to keep it offline. */
    data object NotKept : SetlistOfflineStatus

    /**
     * Kept offline: [downloaded] of its [required] Sheets are in the store. [unknownSongs] of its
     * Songs are no longer in the catalog, so they are skipped and not counted.
     */
    data class Kept(
        val phase: Phase,
        val downloaded: Int,
        val required: Int,
        val unknownSongs: Int,
    ) : SetlistOfflineStatus

    enum class Phase {
        /** Sheets are missing and there is no connection to fetch them over. */
        WAITING_FOR_CONNECTION,

        /** Sheets are missing and are downloading. */
        DOWNLOADING,

        /** Cancelled: nothing downloads until Resume. */
        PAUSED,

        /** Every Sheet is in the store. */
        DOWNLOADED,

        /** Sheets are missing because their downloads failed; they are tried again on the next change. */
        INCOMPLETE,
    }
}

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

    /** Stop keeping it offline. Its downloaded Sheets stay where they are, even those no one keeps now. */
    suspend fun stopKeeping(setlistId: Long)
}

/** Where a Setlist's offline copy stands. */
sealed interface SetlistOfflineStatus {
    /** Nobody asked to keep it offline. */
    data object NotKept : SetlistOfflineStatus

    /**
     * Kept offline: [downloaded] of its [required] Sheets are readable in the store. [updatePending]
     * of those are only an older copy kept since a catalog refresh changed them, still readable with
     * their own Pages, until their new versions download. [unknownSongs] of its Songs are no longer
     * in the catalog, so they are skipped and not counted. [missingSongIds] are the catalog Songs
     * with at least one required Sheet the store has no readable copy of, so their names can be
     * shown; empty once everything is readable. [paused] while Cancel holds it, whatever its [phase].
     */
    data class Kept(
        val phase: Phase,
        val paused: Boolean,
        val downloaded: Int,
        val required: Int,
        val unknownSongs: Int,
        val updatePending: Int,
        val missingSongIds: Set<Long>,
    ) : SetlistOfflineStatus

    enum class Phase {
        /** Sheets are missing and there is no connection to fetch them over. */
        WAITING_FOR_CONNECTION,

        /** Sheets are missing and are downloading. */
        DOWNLOADING,

        /** Cancelled: nothing downloads until Resume. */
        PAUSED,

        /** Every Sheet is readable in the store, paused or not; some may have an update pending. */
        DOWNLOADED,

        /** It has no Sheets to keep: no entries, or only Songs the catalog no longer has. */
        NOTHING_TO_DOWNLOAD,

        /**
         * Sheets are missing because their downloads failed. They are retried with a backoff while
         * online and in the foreground, and at once on a change to the plan, connection or
         * foreground; the Setlist stays INCOMPLETE while they are being retried until they succeed.
         */
        INCOMPLETE,
    }
}

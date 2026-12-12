package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.offline.SetlistOfflineStatus
import com.vgleadsheets.offline.SetlistOfflineStatus.Phase

/**
 * How ready a Setlist is for playing without a connection, from where its offline copy stands and
 * what its entries are. The one place these rules live: the Setlist screen and the Setlists index
 * both read it, so they always agree.
 *
 * [SetlistOfflineStatus.NotKept] is [NotStarted] however much of the Setlist is on the device already:
 * keeping it offline is the musician's decision, not a side effect of other Setlists or Offline marks.
 */
sealed interface SetlistReadiness {
    /** Nobody asked to keep this Setlist offline. */
    data object NotStarted : SetlistReadiness

    /** Kept, with Sheets still to download or waiting: [downloaded] of [required] are readable. */
    data class InProgress(val phase: Phase, val downloaded: Int, val required: Int) : SetlistReadiness

    /** Kept, with at least one entry, every required Sheet readable and current. */
    data object Ready : SetlistReadiness

    /** As [Ready], but [count] Sheets are readable only as older copies while their updates arrive. */
    data class UpdatePending(val count: Int) : SetlistReadiness

    /**
     * Kept, with things that keep it from being playable offline: [unknown] entries whose Song left
     * the catalog, named by their place in the running order (1-based), and [missing] catalog Songs
     * whose required Sheets have no readable copy. Never [Ready] while either is non-empty.
     */
    data class Blocked(val unknown: List<Int>, val missing: List<String>) : SetlistReadiness

    /** Kept, with no entries (or nothing the catalog knows): the "nothing to download" state. */
    data object Empty : SetlistReadiness
}

/** How ready [status] and [entries] leave the Setlist; see [SetlistReadiness] for the rules. */
fun readinessOf(status: SetlistOfflineStatus, entries: List<SetlistEntry>): SetlistReadiness {
    if (status !is SetlistOfflineStatus.Kept) return SetlistReadiness.NotStarted
    val unknown = entries.filter { it.isUnknown }.map { it.position + 1 }
    // A Song is named only when its downloads failed; one still downloading is progress, not a blocker.
    val missing = if (status.phase == Phase.INCOMPLETE) {
        entries
            .filterNot { it.isUnknown }
            .filter { it.songId in status.missingSongIds }
            .distinctBy { it.songId }
            .mapNotNull { it.song?.name }
    } else {
        emptyList()
    }
    return when {
        // Nothing required and nothing unknown: the "nothing to download" state, never Ready.
        status.phase == Phase.NOTHING_TO_DOWNLOAD ->
            if (unknown.isEmpty()) SetlistReadiness.Empty else SetlistReadiness.Blocked(unknown, missing)

        // An Unknown Song is a blocker whatever else the store holds; so is a failed download.
        unknown.isNotEmpty() || (status.phase == Phase.INCOMPLETE && missing.isNotEmpty()) ->
            SetlistReadiness.Blocked(unknown, missing)

        status.phase in IN_PROGRESS && status.downloaded < status.required ->
            SetlistReadiness.InProgress(status.phase, status.downloaded, status.required)

        status.phase == Phase.DOWNLOADED && status.updatePending > 0 ->
            SetlistReadiness.UpdatePending(status.updatePending)

        status.phase == Phase.DOWNLOADED -> SetlistReadiness.Ready

        // Anything else is a state the rules don't name: show its progress, never Ready.
        else -> SetlistReadiness.InProgress(status.phase, status.downloaded, status.required)
    }
}

private val IN_PROGRESS = setOf(Phase.WAITING_FOR_CONNECTION, Phase.DOWNLOADING, Phase.PAUSED)

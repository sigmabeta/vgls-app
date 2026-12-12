package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.offline.SetlistOfflineStatus
import com.vgleadsheets.offline.SetlistOfflineStatus.Phase
import net.sigmabeta.sage.components.CtaListModel
import net.sigmabeta.sage.ui.SageStringId
import net.sigmabeta.sage.ui.StringProvider
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What every readiness, download phase and kept state reads on the Setlist screen and in the index.
 * Each table names every case of its closed set. The strings are the ids with their arguments, so
 * the tables pin which text each case picks, not the English.
 */
class SetlistReadinessTextTest {
    private val strings = IdStrings()

    @Test
    fun eachReadinessHasItsLabel() {
        val table = mapOf(
            SetlistReadiness.NotStarted to "SETLIST_NOT_STARTED",
            SetlistReadiness.Empty to "SETLIST_OFFLINE_NOTHING",
            SetlistReadiness.InProgress(Phase.DOWNLOADING, downloaded = 3, required = 7) to
                "SETLIST_OFFLINE_DOWNLOADING(3, 7)",
            SetlistReadiness.Ready to "SETLIST_READY",
            SetlistReadiness.UpdatePending(count = 2) to "SETLIST_READY_UPDATE_PENDING",
            SetlistReadiness.Blocked(unknown = emptyList(), missing = emptyList()) to "SETLIST_READY_BLOCKED",
            SetlistReadiness.Blocked(unknown = listOf(2), missing = listOf("Tune")) to
                "SETLIST_READY_BLOCKED_BY(SETLIST_READY_BLOCKED_LIST(SETLIST_READY_UNKNOWN_ENTRY(2), Tune))",
            SetlistReadiness.Blocked(unknown = listOf(1, 4), missing = listOf("Tune")) to
                "SETLIST_READY_BLOCKED_BY(SETLIST_READY_BLOCKED_LIST(SETLIST_READY_BLOCKED_LIST(" +
                "SETLIST_READY_UNKNOWN_ENTRY(1), SETLIST_READY_UNKNOWN_ENTRY(4)), Tune))",
        )

        assertEquals(table, table.mapValues { (readiness, _) -> readiness.label(strings) })
    }

    @Test
    fun eachReadinessHasItsIndexCaption() {
        val table = mapOf(
            SetlistReadiness.NotStarted to "SETLIST_NOT_STARTED",
            SetlistReadiness.Empty to "SETLIST_OFFLINE_NOTHING",
            SetlistReadiness.InProgress(Phase.PAUSED, downloaded = 2, required = 7) to "SETLIST_OFFLINE_PAUSED(2, 7)",
            SetlistReadiness.Ready to "SETLIST_READY",
            SetlistReadiness.UpdatePending(count = 2) to "SETLIST_READY_UPDATE_PENDING",
            SetlistReadiness.Blocked(unknown = listOf(1, 4), missing = listOf("Tune")) to
                "SETLIST_READY_BLOCKED_COUNT(3)",
        )

        assertEquals(table, table.mapValues { (readiness, _) -> readiness.caption(strings) })
    }

    @Test
    fun eachDownloadPhaseHasItsProgressLabel() {
        val table = mapOf(
            Phase.WAITING_FOR_CONNECTION to "SETLIST_OFFLINE_WAITING",
            Phase.DOWNLOADING to "SETLIST_OFFLINE_DOWNLOADING(3, 7)",
            Phase.PAUSED to "SETLIST_OFFLINE_PAUSED(3, 7)",
            Phase.DOWNLOADED to "SETLIST_READY",
            Phase.NOTHING_TO_DOWNLOAD to "SETLIST_OFFLINE_NOTHING",
            Phase.INCOMPLETE to "SETLIST_OFFLINE_INCOMPLETE(3, 7)",
        )

        assertEquals(Phase.entries.toSet(), table.keys)
        assertEquals(table, table.mapValues { (phase, _) -> phaseLabel(phase, 3, 7, strings) })
    }

    @Test
    fun eachKeptStateOffersItsActions() {
        val stop = "CTA_SETLIST_DOWNLOAD_STOP"
        val cancel = "CTA_SETLIST_DOWNLOAD_CANCEL"
        val resume = "CTA_SETLIST_DOWNLOAD_RESUME"
        val table = mapOf(
            (Phase.WAITING_FOR_CONNECTION to false) to listOf(cancel, stop),
            (Phase.DOWNLOADING to false) to listOf(cancel, stop),
            (Phase.PAUSED to false) to listOf(stop),
            (Phase.DOWNLOADED to false) to listOf(stop),
            (Phase.NOTHING_TO_DOWNLOAD to false) to listOf(stop),
            (Phase.INCOMPLETE to false) to listOf(cancel, stop),
        ) + Phase.entries.associate { (it to true) to listOf(resume, stop) }

        assertEquals(Phase.entries.size * 2, table.size)
        assertEquals(
            table,
            table.mapValues { (key, _) ->
                keptActions(kept(key.first, paused = key.second), strings).map { (it as CtaListModel).name }
            },
        )
    }

    private fun kept(phase: Phase, paused: Boolean) = SetlistOfflineStatus.Kept(
        phase = phase,
        paused = paused,
        downloaded = 0,
        required = 0,
        unknownSongs = 0,
        updatePending = 0,
        missingSongIds = emptySet(),
    )

    /** Reads each string as its id, with its arguments in brackets. */
    private class IdStrings : StringProvider {
        override fun getString(string: SageStringId) = "$string"

        override fun getStringOneArg(string: SageStringId, arg: String) = "$string($arg)"

        override fun getStringOneInt(string: SageStringId, arg: Int) = "$string($arg)"

        override fun getStringTwoArgs(string: SageStringId, first: String, second: String) = "$string($first, $second)"
    }
}

package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.model.Song
import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.offline.SetlistOfflineStatus
import com.vgleadsheets.offline.SetlistOfflineStatus.Phase
import net.sigmabeta.sage.components.CtaListModel
import net.sigmabeta.sage.components.LabelValueListModel
import net.sigmabeta.sage.components.NameCaptionListModel
import net.sigmabeta.sage.components.SingleTextListModel
import net.sigmabeta.sage.ui.SageStringId
import net.sigmabeta.sage.ui.StringProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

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
                "SETLIST_OFFLINE_DOWNLOADING",
            SetlistReadiness.InProgress(Phase.PAUSED, downloaded = 3, required = 7) to "SETLIST_OFFLINE_PAUSED",
            SetlistReadiness.InProgress(Phase.WAITING_FOR_CONNECTION, downloaded = 3, required = 7) to
                "SETLIST_OFFLINE_WAITING",
            SetlistReadiness.InProgress(Phase.INCOMPLETE, downloaded = 3, required = 7) to
                "SETLIST_OFFLINE_INCOMPLETE",
            SetlistReadiness.Ready to "SETLIST_READY",
            SetlistReadiness.UpdatePending(count = 2) to "SETLIST_READY_UPDATE_PENDING",
            SetlistReadiness.Blocked(unknown = emptyList(), missing = emptyList()) to "SETLIST_READY_BLOCKED",
            SetlistReadiness.Blocked(unknown = listOf(2), missing = listOf("Tune")) to "SETLIST_READY_BLOCKED",
            SetlistReadiness.Blocked(unknown = listOf(1, 4), missing = listOf("Tune")) to "SETLIST_READY_BLOCKED",
        )

        assertEquals(table, table.mapValues { (readiness, _) -> readiness.label(strings) })
    }

    @Test
    fun eachReadinessHasItsIndexCaption() {
        val table = mapOf(
            SetlistReadiness.NotStarted to "SETLIST_NOT_STARTED",
            SetlistReadiness.Empty to "SETLIST_OFFLINE_NOTHING",
            SetlistReadiness.InProgress(Phase.PAUSED, downloaded = 2, required = 7) to "SETLIST_OFFLINE_PAUSED",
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
            Phase.DOWNLOADING to "SETLIST_OFFLINE_DOWNLOADING",
            Phase.PAUSED to "SETLIST_OFFLINE_PAUSED",
            Phase.DOWNLOADED to "SETLIST_READY",
            Phase.NOTHING_TO_DOWNLOAD to "SETLIST_OFFLINE_NOTHING",
            Phase.INCOMPLETE to "SETLIST_OFFLINE_INCOMPLETE",
        )

        assertEquals(Phase.entries.toSet(), table.keys)
        assertEquals(table, table.mapValues { (phase, _) -> phaseLabel(phase, strings) })
    }

    @Test
    fun aDownloadInProgressShowsItsStatusAndItsCountOnASeparateRow() {
        val statuses = mapOf(
            Phase.WAITING_FOR_CONNECTION to "SETLIST_OFFLINE_WAITING",
            Phase.DOWNLOADING to "SETLIST_OFFLINE_DOWNLOADING",
            Phase.PAUSED to "SETLIST_OFFLINE_PAUSED",
            Phase.INCOMPLETE to "SETLIST_OFFLINE_INCOMPLETE",
        )

        statuses.forEach { (phase, status) ->
            val rows = offlineSection(kept(phase, downloaded = 3, required = 10), emptyList(), strings)
            val statusRow = rows.filterIsInstance<NameCaptionListModel>().single()
            val countRow = rows.filterIsInstance<LabelValueListModel>().single()

            assertEquals(status, statusRow.name, "status of $phase")
            assertEquals("SETLIST_OFFLINE_DOWNLOADED", countRow.label, "count label of $phase")
            assertEquals("SETLIST_OFFLINE_PROGRESS(3, 10)", countRow.value, "count value of $phase")
        }
    }

    @Test
    fun aBlockedSetlistShowsBlockedThenARowForEachBlocker() {
        val song = song(1)
        val entries = listOf(
            SetlistEntry(id = 1, songId = song.id, position = 0, song = song),
            SetlistEntry(id = 2, songId = UNKNOWN_SONG, position = 1, song = null),
        )
        val status = kept(Phase.INCOMPLETE, unknownSongs = 1, missing = setOf(song.id))

        val rows = offlineSection(status, entries, strings)
        val statusRow = rows.filterIsInstance<NameCaptionListModel>().single()

        assertEquals("SETLIST_READY_BLOCKED", statusRow.name)
        assertEquals("SETLIST_OFFLINE_UNKNOWN_SONG", statusRow.caption)
        assertEquals(
            listOf("SETLIST_READY_UNKNOWN_ENTRY(2)", "Song 1"),
            rows.filterIsInstance<SingleTextListModel>().map { it.name },
        )
        assertEquals(rows.size, rows.map { it.dataId }.toSet().size)
    }

    @Test
    fun onlyADownloadInProgressAddsACountRow() {
        val rows = offlineSection(kept(Phase.DOWNLOADED), emptyList(), strings)

        assertTrue(rows.none { it is LabelValueListModel })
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

    private fun kept(
        phase: Phase,
        paused: Boolean = false,
        downloaded: Int = 0,
        required: Int = 0,
        unknownSongs: Int = 0,
        missing: Set<Long> = emptySet(),
    ) = SetlistOfflineStatus.Kept(
        phase = phase,
        paused = paused,
        downloaded = downloaded,
        required = required,
        unknownSongs = unknownSongs,
        updatePending = 0,
        missingSongIds = missing,
    )

    private fun song(id: Long) = Song(
        id = id,
        name = "Song $id",
        filename = "Game - Song $id",
        gameId = 1,
        gameName = "Game",
        game = null,
        hasVocals = false,
        pageCount = 1,
        altPageCount = 0,
        lyricPageCount = 0,
        composers = null,
        playCount = 0,
        isFavorite = false,
        isAvailableOffline = false,
        isAltSelected = false,
        lastModifiedOnServer = 0,
        lastDownloaded = 0,
    )

    private companion object {
        const val UNKNOWN_SONG = 999L
    }

    /** Reads each string as its id, with its arguments in brackets. */
    private class IdStrings : StringProvider {
        override fun getString(string: SageStringId) = "$string"

        override fun getStringOneArg(string: SageStringId, arg: String) = "$string($arg)"

        override fun getStringOneInt(string: SageStringId, arg: Int) = "$string($arg)"

        override fun getStringTwoArgs(string: SageStringId, first: String, second: String) = "$string($first, $second)"
    }
}

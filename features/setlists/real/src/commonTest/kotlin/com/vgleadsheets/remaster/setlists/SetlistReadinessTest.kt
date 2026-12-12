package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.model.Song
import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.offline.SetlistOfflineStatus
import com.vgleadsheets.offline.SetlistOfflineStatus.Phase
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The readiness rules: which state a Setlist is in, and which blockers win, from its offline status
 * and its entries. The screens only label what this decides.
 */
class SetlistReadinessTest {
    @Test
    fun aSetlistNobodyKeepsIsNotStartedEvenWithEverySheetOnTheDevice() {
        val song = song(1)

        val readiness = readinessOf(SetlistOfflineStatus.NotKept, listOf(entry(1, song)))

        assertEquals(SetlistReadiness.NotStarted, readiness)
    }

    @Test
    fun aKeptEmptySetlistIsEmptyAndNeverReady() {
        val readiness = readinessOf(kept(Phase.NOTHING_TO_DOWNLOAD), emptyList())

        assertEquals(SetlistReadiness.Empty, readiness)
    }

    @Test
    fun aKeptSetlistOfUnknownSongsIsBlockedNamingTheEntryPlaces() {
        val entries = listOf(entry(1, null), entry(2, song(2)), entry(3, null))

        val readiness = readinessOf(kept(Phase.NOTHING_TO_DOWNLOAD, unknownSongs = 2), entries)

        assertEquals(SetlistReadiness.Blocked(unknown = listOf(1, 3), missing = emptyList()), readiness)
    }

    @Test
    fun anUnknownEntryBlocksEvenWhenEveryKnownSheetIsReadable() {
        val entries = listOf(entry(1, song(1)), entry(2, null))

        val readiness = readinessOf(kept(Phase.DOWNLOADED, downloaded = 7, required = 7, unknownSongs = 1), entries)

        assertEquals(SetlistReadiness.Blocked(unknown = listOf(2), missing = emptyList()), readiness)
    }

    @Test
    fun failedDownloadsBlockASetlistNamingTheSongTheyLeftUnreadable() {
        val first = song(1)
        val second = song(2)
        val entries = listOf(entry(1, first), entry(2, second))

        val readiness = readinessOf(
            kept(Phase.INCOMPLETE, downloaded = 3, required = 7, missing = setOf(second.id)),
            entries,
        )

        assertEquals(SetlistReadiness.Blocked(unknown = emptyList(), missing = listOf(second.name)), readiness)
    }

    @Test
    fun aMissingSongIsNamedOnceHoweverManyEntriesUseIt() {
        val repeated = song(2)
        val other = song(1)
        val entries = listOf(entry(1, repeated), entry(2, repeated), entry(3, other), entry(4, repeated))

        val readiness = readinessOf(
            kept(Phase.INCOMPLETE, downloaded = 3, required = 7, missing = setOf(repeated.id)),
            entries,
        ) as SetlistReadiness.Blocked

        assertEquals(listOf(repeated.name), readiness.missing)
    }

    @Test
    fun waitingForAConnectionShowsItsProgress() {
        val readiness = readinessOf(
            kept(Phase.WAITING_FOR_CONNECTION, downloaded = 0, required = 7),
            listOf(entry(1, song(1))),
        )

        assertEquals(SetlistReadiness.InProgress(Phase.WAITING_FOR_CONNECTION, 0, 7), readiness)
    }

    @Test
    fun downloadingShowsItsProgress() {
        val readiness = readinessOf(kept(Phase.DOWNLOADING, downloaded = 3, required = 7), listOf(entry(1, song(1))))

        assertEquals(SetlistReadiness.InProgress(Phase.DOWNLOADING, 3, 7), readiness)
    }

    @Test
    fun aPausedDownloadShowsItsProgress() {
        val readiness = readinessOf(
            kept(Phase.PAUSED, paused = true, downloaded = 2, required = 7),
            listOf(entry(1, song(1))),
        )

        assertEquals(SetlistReadiness.InProgress(Phase.PAUSED, 2, 7), readiness)
    }

    @Test
    fun anUnknownEntryBlocksWhileTheRestIsStillDownloading() {
        val song = song(1)
        val entries = listOf(entry(1, song), entry(2, null))

        val readiness = readinessOf(
            kept(Phase.DOWNLOADING, downloaded = 3, required = 7, unknownSongs = 1, missing = setOf(song.id)),
            entries,
        )

        // Still downloading is not missing: only the Unknown entry is named.
        assertEquals(SetlistReadiness.Blocked(unknown = listOf(2), missing = emptyList()), readiness)
    }

    @Test
    fun aDownloadedSetlistWithAnUpdatePendingIsNotReady() {
        val readiness = readinessOf(
            kept(Phase.DOWNLOADED, downloaded = 7, required = 7, updatePending = 2),
            listOf(entry(1, song(1))),
        )

        assertEquals(SetlistReadiness.UpdatePending(2), readiness)
    }

    @Test
    fun aDownloadedSetlistIsReady() {
        val readiness = readinessOf(kept(Phase.DOWNLOADED, downloaded = 7, required = 7), listOf(entry(1, song(1))))

        assertEquals(SetlistReadiness.Ready, readiness)
    }

    @Test
    fun aPausedSetlistWithEverySheetReadableIsReady() {
        val readiness = readinessOf(
            kept(Phase.DOWNLOADED, paused = true, downloaded = 7, required = 7),
            listOf(entry(1, song(1))),
        )

        assertEquals(SetlistReadiness.Ready, readiness)
    }

    @Test
    fun anIncompleteSetlistThatNamesNoSongIsNeverReady() {
        val readiness = readinessOf(kept(Phase.INCOMPLETE, downloaded = 3, required = 7), listOf(entry(1, song(1))))

        assertEquals(SetlistReadiness.InProgress(Phase.INCOMPLETE, 3, 7), readiness)
    }

    private fun kept(
        phase: Phase,
        paused: Boolean = false,
        downloaded: Int = 0,
        required: Int = 0,
        unknownSongs: Int = 0,
        updatePending: Int = 0,
        missing: Set<Long> = emptySet(),
    ) = SetlistOfflineStatus.Kept(
        phase = phase,
        paused = paused,
        downloaded = downloaded,
        required = required,
        unknownSongs = unknownSongs,
        updatePending = updatePending,
        missingSongIds = missing,
    )

    private fun entry(id: Long, song: Song?) = SetlistEntry(
        id = id,
        songId = song?.id ?: UNKNOWN_SONG,
        position = id.toInt() - 1,
        song = song,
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
}

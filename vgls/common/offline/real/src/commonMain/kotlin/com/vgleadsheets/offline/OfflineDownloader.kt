package com.vgleadsheets.offline

import com.vgleadsheets.downloader.offlineSheetFiles
import net.sigmabeta.sage.logging.Hatchet
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.updates.OfflineJobStatus
import com.vgleadsheets.repository.OfflineRepository
import com.vgleadsheets.downloader.SheetRetention
import net.sigmabeta.sage.time.TimeProvider
import kotlinx.coroutines.flow.first

/**
 * Keeps the Songs with an Offline mark (their own, their Game's or a Composer's) downloaded: after a
 * catalog refresh ([refreshCatalog], true when it succeeded), it downloads each such Song's missing
 * or outdated Sheets through [sheetRetention], so a Sheet that fails to download again keeps its old
 * readable copy.
 */
class OfflineDownloader(
    private val offlineRepo: OfflineRepository,
    private val sheetRetention: SheetRetention,
    private val threeTenTime: TimeProvider,
    private val hatchet: Hatchet,
    private val refreshCatalog: suspend () -> Boolean,
) {
    suspend fun checkAll() {
        val refreshSucceeded = refreshCatalog()
        if (!refreshSucceeded) {
            hatchet.e("DB refresh failed — aborting offline download.")
            offlineRepo.insertUpdateResult(0, OfflineJobStatus.ABORTED_REFRESH_FAILED)
            return
        }

        var consecutiveFailures = 0
        var successfulOfflines = 0
        // Read once for the whole check, not once per Sheet.
        val kept = sheetRetention.keptSongIds()

        var result = checkSongList("songs", offlineRepo.getAllSongs().first(), consecutiveFailures, kept)
        consecutiveFailures = result.first
        successfulOfflines += result.second

        result = checkSongList("composer songs", offlineRepo.getAllComposerSongs().first(), consecutiveFailures, kept)
        consecutiveFailures = result.first
        successfulOfflines += result.second

        result = checkSongList("game songs", offlineRepo.getAllGameSongs().first(), consecutiveFailures, kept)
        consecutiveFailures = result.first
        successfulOfflines += result.second

        val status = if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
            OfflineJobStatus.ABORTED
        } else {
            OfflineJobStatus.COMPLETED
        }

        if (successfulOfflines > 0 || status == OfflineJobStatus.ABORTED) {
            offlineRepo.insertUpdateResult(successfulOfflines, status)
        }
    }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun checkSongList(
        label: String,
        songs: List<Song>,
        initialConsecutiveFailures: Int,
        kept: Set<Long>,
    ): Pair<Int, Int> {
        hatchet.i("Checking that all offline $label are downloaded.")
        var consecutiveFailures = initialConsecutiveFailures
        var successfulDownloads = 0
        for (song in songs) {
            if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) {
                hatchet.w("$MAX_CONSECUTIVE_FAILURES consecutive failures — aborting offline download.")
                return consecutiveFailures to successfulDownloads
            }
            try {
                hatchet.d("Checking song ${song.gameName} - ${song.name}")
                if (checkSong(song, kept)) successfulDownloads++
                consecutiveFailures = 0
            } catch (e: Exception) {
                hatchet.e("Failed to download ${song.gameName} - ${song.name}: ${e.message}")
                consecutiveFailures++
            }
        }
        return consecutiveFailures to successfulDownloads
    }

    companion object {
        private const val MAX_CONSECUTIVE_FAILURES = 3
    }

    private suspend fun checkSong(song: Song, kept: Set<Long>): Boolean {
        val isStale = song.lastModifiedOnServer > 0 &&
            song.lastDownloaded < song.lastModifiedOnServer
        if (isStale) {
            hatchet.i("Song ${song.gameName} - ${song.name} is stale; downloading it again.")
        }

        var anyDownloaded = false
        song.offlineSheetFiles().forEach { file ->
            // A stale Sheet downloads even when the store has it; until the new copy is whole, the
            // old one stays where it is.
            val downloaded = if (isStale) {
                sheetRetention.download(song.id, file, kept)
                true
            } else {
                sheetRetention.keepCurrent(song.id, file, kept)
            }
            if (downloaded) {
                hatchet.v("Downloaded $file for ${song.gameName} - ${song.name}")
            }
            anyDownloaded = anyDownloaded || downloaded
        }

        if (anyDownloaded) {
            val now = threeTenTime.now().toEpochMilliseconds()
            offlineRepo.setSongLastDownloaded(song.id, now)
        }

        return anyDownloaded
    }
}

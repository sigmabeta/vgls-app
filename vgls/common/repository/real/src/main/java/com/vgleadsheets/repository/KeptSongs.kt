package com.vgleadsheets.repository

import com.vgleadsheets.downloader.ProtectedSongs
import com.vgleadsheets.database.source.SetlistUpkeepDataSource
import kotlinx.coroutines.flow.first

/**
 * The Songs kept offline: those with an ordinary Offline mark of their own, their Game's or a
 * Composer's, and those in a kept Setlist (paused or not).
 */
class KeptSongs(
    private val offlineRepository: OfflineRepository,
    private val setlistUpkeep: SetlistUpkeepDataSource,
) : ProtectedSongs {
    override suspend fun songIds(): Set<Long> = buildSet {
        addAll(offlineRepository.getOfflineSongIds())
        offlineRepository.getAllGameSongs().first().mapTo(this) { it.id }
        offlineRepository.getAllComposerSongs().first().mapTo(this) { it.id }
        setlistUpkeep.getKept().first().forEach { addAll(it.songIds) }
    }
}

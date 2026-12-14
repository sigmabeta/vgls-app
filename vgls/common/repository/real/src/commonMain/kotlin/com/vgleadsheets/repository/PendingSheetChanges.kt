package com.vgleadsheets.repository

import com.vgleadsheets.database.source.PendingSheetChange
import com.vgleadsheets.downloader.SongChange

internal fun PendingSheetChange.toSongChange() = SongChange(
    songId = songId,
    beforeFileName = beforeFileName,
    beforeHasVocals = beforeHasVocals,
    beforeAltPageCount = beforeAltPageCount,
    afterFileName = afterFileName,
    afterHasVocals = afterHasVocals,
    afterAltPageCount = afterAltPageCount,
)

internal fun SongChange.toPendingSheetChange() = PendingSheetChange(
    id = 0,
    songId = songId,
    beforeFileName = beforeFileName,
    beforeHasVocals = beforeHasVocals,
    beforeAltPageCount = beforeAltPageCount,
    afterFileName = afterFileName,
    afterHasVocals = afterHasVocals,
    afterAltPageCount = afterAltPageCount,
)

/**
 * Splits pending rows into batches with no Song twice in one batch, so changes for the same Song
 * recorded across separate refreshes are applied as separate retention calls with fresh record
 * state between them.
 */
internal fun List<PendingSheetChange>.distinctSongBatches(): List<List<PendingSheetChange>> {
    val batches = mutableListOf<MutableList<PendingSheetChange>>()
    forEach { change ->
        if (batches.isEmpty() || batches.last().any { it.songId == change.songId }) {
            batches.add(mutableListOf())
        }
        batches.last().add(change)
    }
    return batches
}

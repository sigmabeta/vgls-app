package com.vgleadsheets.repository

import com.vgleadsheets.database.source.PendingSheetChange
import com.vgleadsheets.database.source.PendingSheetChangeDataSource
import com.vgleadsheets.downloader.SongChange
import kotlinx.coroutines.CancellationException
import net.sigmabeta.sage.logging.Hatchet

internal fun PendingSheetChange.toSongChange() = SongChange(
    songId = songId,
    changedAt = committedAt,
    beforeFileName = beforeFileName,
    beforeHasVocals = beforeHasVocals,
    beforeAltPageCount = beforeAltPageCount,
    afterFileName = afterFileName,
    afterHasVocals = afterHasVocals,
    afterAltPageCount = afterAltPageCount,
)

internal fun SongChange.toPendingSheetChange() = PendingSheetChange(
    id = 0,
    committedAt = changedAt,
    songId = songId,
    beforeFileName = beforeFileName,
    beforeHasVocals = beforeHasVocals,
    beforeAltPageCount = beforeAltPageCount,
    afterFileName = afterFileName,
    afterHasVocals = afterHasVocals,
    afterAltPageCount = afterAltPageCount,
)

/** What [applyPending] could not apply, and whether the pending rows could be read at all. */
internal data class PendingApplyOutcome(
    val unread: Boolean,
    val unapplied: List<PendingSheetChange>,
) {
    /** The files named by changes that still need applying, so a sweep leaves them alone. */
    val unappliedFileNames: Set<String>
        get() = unapplied.flatMapTo(HashSet()) { listOf(it.beforeFileName, it.afterFileName) }
}

/**
 * Applies pending changes oldest first, removing each applied batch. A failure keeps that Song's
 * rows for a later pass and skips later changes for the same Song, but does not hold back other
 * Songs. Read and remove failures are logged and left for the next pass; only cancellation stops.
 */
@Suppress("TooGenericExceptionCaught") // a failed pending pass is retried on the next refresh or sweep
internal suspend fun PendingSheetChangeDataSource.applyPending(
    hatchet: Hatchet,
    apply: suspend (List<SongChange>) -> Unit,
): PendingApplyOutcome {
    val pending = try {
        getAll()
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        hatchet.e("Couldn't read pending catalog changes: ${e.message}")
        return PendingApplyOutcome(unread = true, unapplied = emptyList())
    }
    val failedSongs = HashSet<Long>()
    val unapplied = mutableListOf<PendingSheetChange>()
    for (batch in pending.distinctSongBatches()) {
        val candidates = batch.filter { it.songId !in failedSongs }
        batch.filterTo(unapplied) { it.songId in failedSongs }
        if (candidates.isEmpty()) continue
        val applied = if (applyBatch(candidates, apply, hatchet)) {
            candidates
        } else {
            applyIndividually(candidates, failedSongs, unapplied, apply, hatchet)
        }
        if (applied.isNotEmpty()) removeApplied(applied, hatchet)
    }
    return PendingApplyOutcome(unread = false, unapplied = unapplied.sortedBy { it.id })
}

private suspend fun applyIndividually(
    candidates: List<PendingSheetChange>,
    failedSongs: MutableSet<Long>,
    unapplied: MutableList<PendingSheetChange>,
    apply: suspend (List<SongChange>) -> Unit,
    hatchet: Hatchet,
): List<PendingSheetChange> {
    val applied = mutableListOf<PendingSheetChange>()
    for (change in candidates) {
        if (applyBatch(listOf(change), apply, hatchet)) {
            applied += change
        } else {
            failedSongs += change.songId
            unapplied += change
        }
    }
    return applied
}

@Suppress("TooGenericExceptionCaught")
private suspend fun applyBatch(
    changes: List<PendingSheetChange>,
    apply: suspend (List<SongChange>) -> Unit,
    hatchet: Hatchet,
): Boolean = try {
    apply(changes.map { it.toSongChange() })
    true
} catch (e: Exception) {
    if (e is CancellationException) throw e
    hatchet.e("Failed to update cached PDFs: ${e.message}")
    false
}

@Suppress("TooGenericExceptionCaught")
private suspend fun PendingSheetChangeDataSource.removeApplied(
    applied: List<PendingSheetChange>,
    hatchet: Hatchet,
) {
    try {
        remove(applied.map { it.id })
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        hatchet.e("Couldn't clear pending catalog changes: ${e.message}")
    }
}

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

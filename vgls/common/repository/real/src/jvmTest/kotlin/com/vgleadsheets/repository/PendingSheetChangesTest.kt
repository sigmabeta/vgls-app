package com.vgleadsheets.repository

import com.vgleadsheets.database.source.PendingSheetChange
import com.vgleadsheets.database.source.PendingSheetChangeDataSource
import com.vgleadsheets.downloader.SongChange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.testing.RecordingHatchet
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PendingSheetChangesTest {
    private val hatchet = RecordingHatchet()

    @Test
    fun aFailedSongsRowsWaitWhileOtherSongsApplyAndLaterChangesForItWaitToo() = runTest {
        val pending = FakePendingChanges(
            listOf(
                change(id = 1, songId = 1, changedAt = 10, before = "a", after = "b"),
                change(id = 2, songId = 2, changedAt = 11, before = "c", after = "d"),
                change(id = 3, songId = 1, changedAt = 12, before = "b", after = "e"),
            ),
        )
        var failSongOne = true
        val applied = mutableListOf<Pair<Long, Long>>()
        val apply: suspend (List<SongChange>) -> Unit = { changes ->
            if (failSongOne && changes.any { it.songId == 1L }) throw IOException("song 1 is locked")
            changes.forEach { applied += it.songId to it.changedAt }
        }

        val first = pending.applyPending(hatchet, apply)
        assertEquals(listOf(1L, 3L), first.unapplied.map { it.id })
        assertEquals(listOf(2L to 11L), applied)
        assertEquals(listOf(1L, 3L), pending.rows.map { it.id })
        assertEquals(listOf(listOf(2L)), pending.removed)
        assertTrue(hatchet.formatted.any { "song 1 is locked" in it }, hatchet.formatted.toString())

        failSongOne = false
        applied.clear()
        val second = pending.applyPending(hatchet, apply)
        assertFalse(second.unread)
        assertTrue(second.unapplied.isEmpty())
        assertEquals(listOf(1L to 10L, 1L to 12L), applied)
        assertTrue(pending.rows.isEmpty())
    }

    @Test
    fun twoChangesForTheSameSongAcrossRefreshesApplyInCommitOrder() = runTest {
        val pending = FakePendingChanges(
            listOf(
                change(id = 1, songId = 1, changedAt = 10, before = "a", after = "b"),
                change(id = 2, songId = 1, changedAt = 20, before = "b", after = "c"),
            ),
        )
        val appliedAt = mutableListOf<Long>()

        val outcome = pending.applyPending(hatchet) { changes -> appliedAt += changes.map { it.changedAt } }

        assertTrue(outcome.unapplied.isEmpty())
        assertEquals(listOf(10L, 20L), appliedAt)
        assertTrue(pending.rows.isEmpty())
    }

    @Test
    fun aRemovalFailureLeavesRowsForAnIdempotentReplay() = runTest {
        val pending = FakePendingChanges(
            listOf(
                change(id = 1, songId = 1, changedAt = 10, before = "a", after = "b"),
                change(id = 2, songId = 2, changedAt = 11, before = "c", after = "d"),
            ),
        )
        pending.removeFailure = IOException("database is busy")
        val applied = mutableListOf<List<Long>>()

        val first = pending.applyPending(hatchet) { applied += it.map { change -> change.songId } }

        assertTrue(first.unapplied.isEmpty())
        assertEquals(listOf(listOf(1L, 2L)), applied)
        assertEquals(listOf(1L, 2L), pending.rows.map { it.id })
        assertTrue(
            hatchet.formatted.any { "Couldn't clear pending catalog changes" in it },
            hatchet.formatted.toString(),
        )

        pending.removeFailure = null
        val second = pending.applyPending(hatchet) { applied += it.map { change -> change.songId } }

        assertTrue(second.unapplied.isEmpty())
        assertEquals(listOf(listOf(1L, 2L), listOf(1L, 2L)), applied)
        assertTrue(pending.rows.isEmpty())
    }

    @Test
    fun aReadFailureIsReportedWithoutApplyingOrThrowing() = runTest {
        val pending = FakePendingChanges(emptyList())
        pending.readFailure = IOException("database is closed")

        val outcome = pending.applyPending(hatchet) { error("must not apply") }

        assertTrue(outcome.unread)
        assertTrue(outcome.unapplied.isEmpty())
        assertTrue(
            hatchet.formatted.any { "Couldn't read pending catalog changes" in it },
            hatchet.formatted.toString(),
        )
    }

    @Test
    fun aCancellationWhileReadingPendingChangesIsRethrown() = runTest {
        val pending = FakePendingChanges(emptyList())
        pending.readFailure = CancellationException("scope closed")

        assertFailsWith<CancellationException> { pending.applyPending(hatchet) { } }
    }

    private fun change(id: Long, songId: Long, changedAt: Long, before: String, after: String) =
        PendingSheetChange(
            id = id,
            committedAt = changedAt,
            songId = songId,
            beforeFileName = before,
            beforeHasVocals = false,
            beforeAltPageCount = 0,
            afterFileName = after,
            afterHasVocals = false,
            afterAltPageCount = 0,
        )

    private class FakePendingChanges(initial: List<PendingSheetChange>) : PendingSheetChangeDataSource {
        val rows = initial.toMutableList()
        val removed = mutableListOf<List<Long>>()
        var readFailure: Exception? = null
        var removeFailure: Exception? = null

        override suspend fun getAll(): List<PendingSheetChange> = readFailure?.let { throw it } ?: rows.toList()

        override suspend fun insert(changes: List<PendingSheetChange>) {
            rows += changes
        }

        override suspend fun remove(ids: Collection<Long>) {
            removeFailure?.let { throw it }
            removed += ids.toList()
            rows.removeAll { it.id in ids }
        }
    }
}

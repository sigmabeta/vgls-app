package com.vgleadsheets.jvm.di

import com.vgleadsheets.downloader.SheetRetention
import com.vgleadsheets.downloader.SongChange
import com.vgleadsheets.jvm.di.RetentionRig.Companion.apiSong
import com.vgleadsheets.jvm.di.RetentionRig.Companion.partC
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Retrying pending catalog changes that a cancelled or failed refresh left for Sheet retention. */
class SheetRetentionPendingChangesTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun twoCancelledRefreshesForTheSameSongResumeInOrderAndUpdateTheKeptSheet() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.keepInSetlist(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, sheet)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.server.pages[OLD_FILE] = 3
            cancelRefreshAfterCommit(rig)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 4, lastModified = V3))
            rig.server.pages[OLD_FILE] = 4
            rig.failNextPendingRead = true
            cancelRefreshAfterCommit(rig)

            val pending = rig.pendingSheetChangeRows()
            assertEquals(2, pending.size)
            assertTrue(pending[0].committedAt < pending[1].committedAt)
            rig.retention.sweepOrphans()
            assertTrue(rig.pendingSheetChangeRows().isEmpty())
            assertTrue(rig.retention.retained.first().single().outdated)
            assertTrue(rig.retention.keepCurrent(SONG_ID, sheet))
            assertEquals(4, rig.pagesOf(sheet))
        }
    }

    @Test
    fun aChangedUnkeptSongsSheetThatCannotBeDeletedCompletesBookkeepingAndALaterSweepTakesIt() =
        runBlocking {
            RetentionRig(temp.root).use { rig ->
                val old = partC(OLD_FILE)
                rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
                rig.refresh()
                rig.store.download(old)
                rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2))

                rig.deletesFail = true
                rig.refresh()

                assertTrue(rig.pendingSheetChangeRows().isEmpty())
                assertTrue("the open file stays", rig.exists(old))
                rig.retention.sweepOrphans()
                assertTrue("a sweep that cannot delete leaves it", rig.exists(old))

                rig.deletesFail = false
                rig.retention.sweepOrphans()
                assertFalse("a later sweep takes it", rig.exists(old))
            }
        }

    @Test
    fun aPendingReadFailureDoesNotStopARefreshAndTheNewChangeResumesLater() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.refresh()

            rig.pendingReadsFail = true
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()
            rig.pendingReadsFail = false

            assertEquals(3, rig.songs.getOneByIdOrNull(SONG_ID)?.pageCount)
            assertEquals(1, rig.pendingSheetChangeRows().size)
            rig.retention.sweepOrphans()
            assertTrue(rig.pendingSheetChangeRows().isEmpty())
        }
    }

    @Test
    fun aReplayAfterRemovalFailedDoesNotMarkAnUpdatedSheetOutdatedAgain() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.keepInSetlist(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, sheet)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.server.pages[OLD_FILE] = 3

            rig.pendingRemovesFail = true
            rig.refresh()
            rig.pendingRemovesFail = false
            assertEquals(1, rig.pendingSheetChangeRows().size)
            assertTrue(rig.retention.retained.first().single().outdated)
            assertTrue(rig.retention.keepCurrent(SONG_ID, sheet))
            assertEquals(3, rig.pagesOf(sheet))
            assertFalse(rig.retention.retained.first().single().outdated)

            rig.retention.sweepOrphans()
            assertTrue(rig.pendingSheetChangeRows().isEmpty())
            assertFalse("replay leaves the verified sheet current", rig.retention.retained.first().single().outdated)
            assertFalse("replay does not download it again", rig.retention.keepCurrent(SONG_ID, sheet))
        }
    }

    /** Runs a refresh until its catalog commit has happened, then cancels it before bookkeeping ends. */
    private suspend fun cancelRefreshAfterCommit(rig: RetentionRig) {
        val committed = CompletableDeferred<Unit>()
        val held = CompletableDeferred<Unit>()
        val retention = rig.retention
        val heldRetention = object : SheetRetention by retention {
            override suspend fun catalogChanged(changes: List<SongChange>) {
                committed.complete(Unit)
                held.await()
                retention.catalogChanged(changes)
            }
        }
        coroutineScope {
            val refresh = async(Dispatchers.IO) { rig.refresh(heldRetention) }
            withTimeout(AWAIT_MS) { committed.await() }
            refresh.cancelAndJoin()
        }
    }

    private companion object {
        const val AWAIT_MS = 10_000L
        const val SONG_ID = 7L
        const val OLD_FILE = "Game - Tune"
        const val NEW_FILE = "Game - Tune (Revised)"
        const val V1 = "2026-01-01T00:00:00Z"
        const val V2 = "2026-02-01T00:00:00Z"
        const val V3 = "2026-03-01T00:00:00Z"
    }
}

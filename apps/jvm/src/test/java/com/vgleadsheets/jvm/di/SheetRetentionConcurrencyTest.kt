package com.vgleadsheets.jvm.di

import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.SheetFileResult
import com.vgleadsheets.downloader.SheetRetention
import com.vgleadsheets.downloader.SheetSourceType
import com.vgleadsheets.downloader.SongChange
import com.vgleadsheets.jvm.di.RetentionRig.Companion.apiSong
import com.vgleadsheets.jvm.di.RetentionRig.Companion.partC
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

/**
 * Sheet retention while other work runs, over real databases and real files: opening a kept Sheet
 * never waits for its update, and a sweep, a refresh or two keeps of one Sheet running together
 * never lose the copy a kept Song needs or leave one behind.
 */
class SheetRetentionConcurrencyTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun anOutdatedSheetKeptOnlyByAnOfflineMarkOpensItsOldCopyAtOnceAndItsUpdateOnceItLands() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, sheet)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.server.pages[OLD_FILE] = 3
            rig.refresh()

            assertEquals(disk(rig, sheet), promptly { rig.retention.open(SONG_ID, sheet, beforeDownload = OFFLINE) })
            assertEquals(2, rig.pagesOf(sheet))

            // Online, the old copy opens at once; its update downloads in the background.
            rig.server.hold()
            assertEquals(disk(rig, sheet), promptly { rig.retention.open(SONG_ID, sheet) })
            assertEquals(2, rig.pagesOf(sheet))
            rig.server.release()
            eventually { rig.pagesOf(sheet) == 3 }
            assertEquals("now current", disk(rig, sheet), promptly { rig.retention.open(SONG_ID, sheet) })
        }
    }

    @Test
    fun aRenamedSheetKeptByAnOfflineMarkOpensItsOldCopyAtOnceAndItsNewNameOnceItLands() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            val new = partC(NEW_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.server.pages[NEW_FILE] = 3
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, old)
            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()

            rig.server.hold()
            assertEquals(disk(rig, old), promptly { rig.retention.open(SONG_ID, new) })
            rig.server.release()
            eventually { !rig.exists(old) }
            assertEquals(disk(rig, new), promptly { rig.retention.open(SONG_ID, new, beforeDownload = OFFLINE) })
            assertEquals(3, rig.pagesOf(new))
        }
    }

    @Test
    fun aKeptSheetOpensAtOnceWhileItsUpdateNeverArrives() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            val new = partC(NEW_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.refresh()
            rig.keepInSetlist(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, old)
            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()

            // A venue's connection that never delivers the update.
            rig.server.hold()

            repeat(2) { assertEquals(disk(rig, old), promptly { rig.retention.open(SONG_ID, new) }) }
        }
    }

    @Test
    fun aSweepDuringARefreshKeepsTheUnrecordedSheetTheRefreshIsAboutToAdopt() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            val new = partC(NEW_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.refresh()
            rig.markOffline(SONG_ID)
            // Downloaded by a version that kept no records.
            rig.store.download(old)
            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2))

            // Holds the refresh after its commit, before it hands the changes to the retention.
            val committed = CompletableDeferred<Unit>()
            val proceed = CompletableDeferred<Unit>()
            val retention = rig.retention
            val held = object : SheetRetention by retention {
                override suspend fun catalogChanged(changes: List<SongChange>) {
                    committed.complete(Unit)
                    proceed.await()
                    retention.catalogChanged(changes)
                }
            }
            val refresh = async(Dispatchers.IO) { rig.refresh(held) }
            withTimeout(AWAIT_MS) { committed.await() }
            val sweep = async(Dispatchers.IO) { rig.retention.sweepOrphans() }
            delay(SETTLE_MS)
            proceed.complete(Unit)
            refresh.await()
            withTimeout(AWAIT_MS) { sweep.await() }

            assertTrue(rig.exists(old))
            assertEquals(disk(rig, old), rig.retention.open(SONG_ID, new, beforeDownload = OFFLINE))
        }
    }

    @Test
    fun aSweepLeavesAnOrphanADownloadHoldsAtOnceAndHoldsNoRefreshUp() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, old)
            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()
            rig.offlineRepository.removeOfflineSong(SONG_ID)

            // The released Song's old copy is an orphan, but a download of it is under way.
            rig.server.hold()
            val holder = async(Dispatchers.IO) { rig.store.download(old) }
            delay(SETTLE_MS)
            val sweep = async(Dispatchers.IO) { rig.retention.sweepOrphans() }
            delay(SETTLE_MS)
            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V3))
            promptly { rig.refresh() }
            promptly { sweep.await() }

            assertTrue("the next sweep decides", rig.exists(old))
            rig.server.release()
            withTimeout(AWAIT_MS) { holder.await() }
        }
    }

    @Test
    fun aBackgroundUpdateIsCutOffWhenTheAppIsBackgroundedAndResumesWhenItReturns() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, sheet)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.server.pages[OLD_FILE] = 3
            rig.refresh()
            rig.server.fetches.clear()
            rig.server.hold()

            assertEquals(disk(rig, sheet), promptly { rig.retention.open(SONG_ID, sheet) })
            eventually { rig.server.fetches.size == 1 }

            rig.foreground.value = false
            delay(SETTLE_MS)
            rig.server.release()
            delay(SETTLE_MS)

            assertEquals("backgrounding cut off the update", 2, rig.pagesOf(sheet))
            assertEquals("nothing was fetched in the background", 1, rig.server.fetches.size)

            rig.foreground.value = true
            eventually { rig.pagesOf(sheet) == 3 }
            assertEquals(2, rig.server.fetches.size)
        }
    }

    @Test
    fun openingASheetWhileBackgroundedServesItsOldCopyAndUpdatesOnlyOnceInTheForeground() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, sheet)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.server.pages[OLD_FILE] = 3
            rig.refresh()
            rig.server.fetches.clear()

            rig.foreground.value = false
            assertEquals(disk(rig, sheet), promptly { rig.retention.open(SONG_ID, sheet) })
            delay(SETTLE_MS)
            assertEquals(0, rig.server.fetches.size)
            assertEquals(2, rig.pagesOf(sheet))

            rig.foreground.value = true
            eventually { rig.pagesOf(sheet) == 3 }
            assertEquals(1, rig.server.fetches.size)
        }
    }

    @Test
    fun openingASheetWithNoOlderCopyDownloadsEvenWhileTheAppIsBackgrounded() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.server.hold()
            rig.foreground.value = false

            val opened = async(Dispatchers.IO) { rig.retention.open(SONG_ID, sheet) }
            eventually { rig.server.fetches.size == 1 }
            rig.server.release()

            val result = withTimeout(AWAIT_MS) { opened.await() }
            assertEquals(SheetFileResult(rig.store.pathOf(sheet), SheetSourceType.NETWORK), result)
            assertEquals(2, rig.pagesOf(sheet))
        }
    }

    @Test
    fun aFailedBackgroundUpdateIsNotTriedAgainAtOnce() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, sheet)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.server.pages[OLD_FILE] = 3
            rig.refresh()
            rig.server.fetches.clear()

            rig.server.failing = true
            assertEquals(disk(rig, sheet), promptly { rig.retention.open(SONG_ID, sheet) })
            eventually { rig.server.fetches.size == 1 }
            delay(SETTLE_MS)

            assertEquals(disk(rig, sheet), promptly { rig.retention.open(SONG_ID, sheet) })
            delay(SETTLE_MS)
            assertEquals("no second download yet", 1, rig.server.fetches.size)
            assertEquals(2, rig.pagesOf(sheet))
        }
    }

    @Test
    fun twoOpensDuringOneUpdateStartOneDownload() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, sheet)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.server.pages[OLD_FILE] = 3
            rig.refresh()
            rig.server.fetches.clear()

            rig.server.hold()
            repeat(2) { assertEquals(disk(rig, sheet), promptly { rig.retention.open(SONG_ID, sheet) }) }
            delay(SETTLE_MS)
            rig.server.release()
            eventually { rig.pagesOf(sheet) == 3 }
            delay(SETTLE_MS)

            assertEquals(listOf(sheet), rig.server.fetches)
        }
    }

    @Test
    fun twoKeepsOfOneSheetAcrossRenamesLeaveOneRecordAndNoOrphan() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val first = partC(OLD_FILE)
            val second = partC(NEW_FILE)
            val third = partC(FINAL_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 1, lastModified = V1))
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, first)
            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 2, lastModified = V2))
            rig.refresh()

            // A keep of the second name is still downloading when a refresh renames the Song again.
            rig.server.hold()
            val keepSecond = async(Dispatchers.IO) { rig.retention.keepCurrent(SONG_ID, second) }
            delay(SETTLE_MS)
            rig.publish(apiSong(SONG_ID, FINAL_FILE, pageCount = 3, lastModified = V3))
            rig.refresh()
            val keepThird = async(Dispatchers.IO) { rig.retention.keepCurrent(SONG_ID, third) }
            delay(SETTLE_MS)
            rig.server.release()
            withTimeout(AWAIT_MS) {
                keepSecond.await()
                keepThird.await()
            }

            assertEquals(listOf(FINAL_FILE), rig.retention.retained.first().map { it.fileName })
            assertEquals(listOf(true, false, false), listOf(third, second, first).map(rig::exists))
        }
    }

    private suspend fun <T> promptly(block: suspend () -> T): T = withTimeout(PROMPT_MS) { block() }

    private suspend fun eventually(condition: () -> Boolean) = withTimeout(AWAIT_MS) {
        while (!condition()) delay(POLL_MS)
    }

    private fun disk(rig: RetentionRig, file: SheetFile) = SheetFileResult(rig.store.pathOf(file), SheetSourceType.DISK)

    private companion object {
        const val AWAIT_MS = 10_000L
        const val POLL_MS = 20L

        /** How long opening a Sheet that is on disk may take. */
        const val PROMPT_MS = 2_000L

        /** Long enough for a step nothing holds back to finish. */
        const val SETTLE_MS = 300L

        val OFFLINE: () -> Unit = { throw IOException("No network.") }

        const val SONG_ID = 7L
        const val OLD_FILE = "Game - Tune"
        const val NEW_FILE = "Game - Tune (Revised)"
        const val FINAL_FILE = "Game - Tune (Final)"
        const val V1 = "2026-01-01T00:00:00Z"
        const val V2 = "2026-02-01T00:00:00Z"
        const val V3 = "2026-03-01T00:00:00Z"
    }
}

package com.vgleadsheets.jvm.di

import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.SheetFileResult
import com.vgleadsheets.downloader.SheetSourceType
import com.vgleadsheets.jvm.di.RetentionRig.Companion.apiSong
import com.vgleadsheets.jvm.di.RetentionRig.Companion.pagesIn
import com.vgleadsheets.jvm.di.RetentionRig.Companion.partC
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okio.FileSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Updating a kept Sheet the reader has open, on a file system that, as Windows does, neither replaces
 * nor deletes an open file: the update still lands and is served from then on without being fetched
 * again, the open copy stays readable while it is held, and the copy it superseded goes once nothing
 * holds it.
 */
class OpenSheetUpdateTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun anUpdateOfASheetTheReaderHoldsOpenLandsAndIsServedWithoutFetchingAgain() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(FILE)
            val shown = rig.showKeptSheetThenChangeIt(sheet)

            val opened = rig.openAndAwaitUpdate(this, sheet)
            assertEquals("the open copy is served until the update lands", shown, opened.path)

            val fetched = rig.server.fetches.size
            val updated = rig.retention.open(SONG_ID, sheet)
            assertEquals(SheetSourceType.DISK, updated.sourceType)
            assertNotEquals(shown, updated.path)
            assertEquals(NEW_PAGES, pagesIn(updated.path))
            assertEquals("the copy the reader holds stays whole", OLD_PAGES, pagesIn(shown))
            assertFalse(rig.retention.retained.first().single().outdated)

            rig.retention.open(SONG_ID, sheet)
            assertFalse(rig.retention.keepCurrent(SONG_ID, sheet))
            assertEquals("a landed update is not fetched again", fetched, rig.server.fetches.size)
        }
    }

    @Test
    fun theCopyTheReaderHeldGoesAtTheNextKeepOnceItIsClosed() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(FILE)
            val shown = rig.showKeptSheetThenChangeIt(sheet)
            rig.openAndAwaitUpdate(this, sheet)
            val updated = rig.retention.open(SONG_ID, sheet).path

            assertFalse(rig.retention.keepCurrent(SONG_ID, sheet))
            assertTrue("still open, so still there", FileSystem.SYSTEM.exists(shown))

            rig.closeAll()
            assertFalse(rig.retention.keepCurrent(SONG_ID, sheet))

            assertFalse(FileSystem.SYSTEM.exists(shown))
            assertEquals(SheetFileResult(updated, SheetSourceType.DISK), rig.retention.open(SONG_ID, sheet))
            assertEquals(NEW_PAGES, rig.pagesOf(sheet))
        }
    }

    @Test
    fun theCopyTheReaderHeldGoesWhenTheNextProcessStartsAndTheUpdateIsStillServed() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(FILE)
            val shown = rig.showKeptSheetThenChangeIt(sheet)
            rig.openAndAwaitUpdate(this, sheet)
            val updated = rig.retention.open(SONG_ID, sheet).path

            rig.closeAll()
            rig.restart()
            rig.store.clearInterruptedDownloads()

            assertFalse(FileSystem.SYSTEM.exists(shown))
            assertEquals(SheetFileResult(updated, SheetSourceType.DISK), rig.retention.open(SONG_ID, sheet))
            assertEquals(NEW_PAGES, rig.pagesOf(sheet))
        }
    }

    @Test
    fun aRenamedSheetsOldCopyTheReaderHoldsStaysUntilClosedThenTheSweepTakesIt() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(FILE)
            val new = partC(RENAMED)
            rig.publish(apiSong(SONG_ID, FILE, pageCount = OLD_PAGES, lastModified = V1))
            rig.server.pages[FILE] = OLD_PAGES
            rig.refresh()
            rig.keepInSetlist(SONG_ID)
            val shown = rig.retention.open(SONG_ID, old).path
            rig.holdOpen(shown)
            rig.publish(apiSong(SONG_ID, RENAMED, pageCount = NEW_PAGES, lastModified = V2))
            rig.server.pages[RENAMED] = NEW_PAGES
            rig.refresh()

            assertEquals(shown, rig.openAndAwaitUpdate(this, new).path)
            assertEquals(NEW_PAGES, pagesIn(rig.retention.open(SONG_ID, new).path))
            assertEquals(listOf(RENAMED), rig.retention.retained.first().map { it.fileName })
            assertTrue("open, so the delete waits for a sweep", FileSystem.SYSTEM.exists(shown))

            rig.retention.sweepOrphans()
            assertTrue("still open, so the sweep leaves it", FileSystem.SYSTEM.exists(shown))

            rig.closeAll()
            rig.retention.sweepOrphans()
            assertFalse(rig.exists(old))
            assertEquals(new, rig.retention.readableCopy(SONG_ID, new))
        }
    }

    /**
     * Keeps [sheet]'s Song, opens the Sheet and holds it open as the reader would, then publishes a
     * change to it; returns the path the reader holds.
     */
    private suspend fun RetentionRig.showKeptSheetThenChangeIt(sheet: SheetFile): okio.Path {
        publish(apiSong(SONG_ID, sheet.fileName, pageCount = OLD_PAGES, lastModified = V1))
        server.pages[sheet.fileName] = OLD_PAGES
        refresh()
        keepInSetlist(SONG_ID)
        val shown = retention.open(SONG_ID, sheet).path
        holdOpen(shown)
        publish(apiSong(SONG_ID, sheet.fileName, pageCount = NEW_PAGES, lastModified = V2))
        server.pages[sheet.fileName] = NEW_PAGES
        refresh()
        return shown
    }

    /** Opens [sheet], which starts its update in the background, and waits until the update lands. */
    private suspend fun RetentionRig.openAndAwaitUpdate(scope: CoroutineScope, sheet: SheetFile): SheetFileResult {
        val landed = CopyOnWriteArrayList<Long>()
        val listening = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            retention.updatesLanded.collect { landed += it }
        }
        val opened = retention.open(SONG_ID, sheet)
        withTimeout(AWAIT_MS) { while (landed.isEmpty()) delay(POLL_MS) }
        listening.cancel()
        return opened
    }

    private companion object {
        const val AWAIT_MS = 10_000L
        const val POLL_MS = 20L
        const val SONG_ID = 7L
        const val FILE = "Game - Tune"
        const val RENAMED = "Game - Tune (Revised)"
        const val OLD_PAGES = 2
        const val NEW_PAGES = 3
        const val V1 = "2026-01-01T00:00:00Z"
        const val V2 = "2026-02-01T00:00:00Z"
    }
}

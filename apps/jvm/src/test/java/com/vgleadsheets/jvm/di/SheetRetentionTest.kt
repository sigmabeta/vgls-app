package com.vgleadsheets.jvm.di

import com.vgleadsheets.downloader.SheetFileResult
import com.vgleadsheets.downloader.SheetSourceType
import com.vgleadsheets.downloader.UnreadableSheetException
import com.vgleadsheets.jvm.di.RetentionRig.Companion.apiSong
import com.vgleadsheets.jvm.di.RetentionRig.Companion.partC
import com.vgleadsheets.offline.OfflineDownloader
import kotlinx.coroutines.runBlocking
import net.sigmabeta.sage.logging.BasicHatchet
import okio.FileSystem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

/**
 * Keeping the last readable Sheet of a kept Song through catalog refreshes, over real databases and
 * real files: a refresh never deletes a kept Song's Sheet; its replacement takes over only once it
 * has downloaded whole, and until then the old copy is served with its own Pages, across a restart.
 * A Song nobody keeps loses its stale Sheets as before, and releasing one keeper deletes nothing.
 */
class SheetRetentionTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun aRefreshThatChangesAKeptSongKeepsItsSheetUntilTheNewVersionDownloadsThenServesTheNewOne() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.keepInSetlist(SONG_ID)
            assertTrue(rig.retention.keepCurrent(SONG_ID, sheet))

            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.server.pages[OLD_FILE] = 3
            rig.refresh()

            assertEquals(sheet, rig.retention.readableCopy(SONG_ID, sheet))
            assertEquals(2, rig.pagesOf(sheet))

            assertTrue("an outdated copy is downloaded again", rig.retention.keepCurrent(SONG_ID, sheet))
            assertEquals(sheet, rig.retention.readableCopy(SONG_ID, sheet))
            assertEquals(3, rig.pagesOf(sheet))
            assertFalse("a current copy is not downloaded again", rig.retention.keepCurrent(SONG_ID, sheet))
        }
    }

    @Test
    fun aFailedReplacementKeepsTheOldSheetReadableAcrossARestart() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            val new = partC(NEW_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.keepInSetlist(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, old)

            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()
            rig.server.failing = true
            assertThrows(Exception::class.java) { runBlocking { rig.retention.keepCurrent(SONG_ID, new) } }
            val interrupted = rig.leaveInterruptedDownload(new)

            rig.restart()
            rig.store.clearInterruptedDownloads()

            assertFalse(FileSystem.SYSTEM.exists(interrupted))
            assertEquals(old, rig.retention.readableCopy(SONG_ID, new))
            assertEquals(2, rig.pagesOf(old))
        }
    }

    @Test
    fun aRenamedSheetWithMorePagesIsServedFromTheOldCopyWithItsOwnPagesUntilTheNewOneLands() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            val new = partC(NEW_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.server.pages[NEW_FILE] = 5
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, old)

            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 5, lastModified = V2))
            rig.refresh()

            val served = rig.retention.readableCopy(SONG_ID, new)
            assertEquals(old, served)
            assertEquals(2, rig.pagesOf(old))

            assertTrue(rig.retention.keepCurrent(SONG_ID, new))
            assertEquals(new, rig.retention.readableCopy(SONG_ID, new))
            assertEquals(5, rig.pagesOf(new))
            assertFalse("the superseded copy is reclaimed", rig.exists(old))
        }
    }

    @Test
    fun aStaleSongWhoseDownloadFailsKeepsItsOldSheetUntilAnOfflineUpdateSucceeds() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            val downloader = OfflineDownloader(
                offlineRepo = rig.offlineRepository,
                sheetRetention = rig.retention,
                threeTenTime = StepClock(),
                hatchet = BasicHatchet(),
                refreshCatalog = {
                    rig.refresh()
                    true
                },
            )
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.markOffline(SONG_ID)
            downloader.checkAll()
            assertEquals(2, rig.pagesOf(sheet))

            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.server.pages[OLD_FILE] = 3
            rig.server.failing = true
            downloader.checkAll()

            assertEquals(sheet, rig.retention.readableCopy(SONG_ID, sheet))
            assertEquals(2, rig.pagesOf(sheet))

            rig.server.failing = false
            downloader.checkAll()
            assertEquals(3, rig.pagesOf(sheet))
        }
    }

    @Test
    fun theReaderOpensTheRetainedCopyOfflineAndADownloadOnlyOnceItArrivesWhole() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            val new = partC(NEW_FILE)
            val other = partC(OTHER_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.keepInSetlist(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, old)
            rig.publish(
                apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2),
                apiSong(OTHER_ID, OTHER_FILE, pageCount = 1, lastModified = V1),
            )
            rig.refresh()

            val offline = { throw IOException("No network.") }
            val opened = rig.retention.open(SONG_ID, new, beforeDownload = offline)
            assertEquals(SheetFileResult(rig.store.pathOf(old), SheetSourceType.DISK), opened)
            assertThrows(IOException::class.java) {
                runBlocking { rig.retention.open(OTHER_ID, other, beforeDownload = offline) }
            }

            rig.server.cutShort = true
            assertThrows(UnreadableSheetException::class.java) { runBlocking { rig.retention.open(OTHER_ID, other) } }
            assertFalse(rig.exists(other))

            rig.server.cutShort = false
            assertEquals(
                SheetFileResult(rig.store.pathOf(other), SheetSourceType.NETWORK),
                rig.retention.open(OTHER_ID, other),
            )
            assertEquals(1, rig.pagesOf(other))
        }
    }

    @Test
    fun aRefreshStillDeletesTheChangedSheetsOfASongNobodyKeeps() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.refresh()
            rig.retention.download(SONG_ID, sheet)
            assertTrue(rig.exists(sheet))

            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()

            assertFalse(rig.exists(sheet))
            assertNull(rig.retention.readableCopy(SONG_ID, sheet))
        }
    }

    @Test
    fun releasingOneKeeperOfASheetDeletesNothingAnotherKeeperNeeds() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            val setlist = rig.keepInSetlist(SONG_ID)
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, sheet)

            rig.userContent.setlistOffline.release(setlist)
            rig.retention.forgetUnkept()
            assertTrue(rig.exists(sheet))

            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()
            assertEquals("still kept by its Offline mark", 2, rig.pagesOf(sheet))

            rig.offlineRepository.removeOfflineSong(SONG_ID)
            rig.retention.forgetUnkept()
            rig.userContent.setlists.delete(setlist)
            assertEquals("releasing the last keeper deletes nothing either", 2, rig.pagesOf(sheet))
        }
    }

    private companion object {
        const val SONG_ID = 7L
        const val OLD_FILE = "Game - Tune"
        const val NEW_FILE = "Game - Tune (Revised)"
        const val OTHER_ID = 8L
        const val OTHER_FILE = "Game - Other Tune"
        const val V1 = "2026-01-01T00:00:00Z"
        const val V2 = "2026-02-01T00:00:00Z"
    }
}

package com.vgleadsheets.jvm.di

import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.SheetFileResult
import com.vgleadsheets.downloader.SheetSourceType
import com.vgleadsheets.downloader.UnreadableSheetException
import com.vgleadsheets.jvm.di.RetentionRig.Companion.apiSong
import com.vgleadsheets.jvm.di.RetentionRig.Companion.partC
import com.vgleadsheets.offline.SetlistOfflineStatus
import com.vgleadsheets.offline.SetlistOfflineStatus.Phase
import com.vgleadsheets.offline.SetlistUpkeep
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import com.vgleadsheets.downloader.SheetRetention
import com.vgleadsheets.downloader.SongChange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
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
            val downloader = rig.offlineDownloader()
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
    fun aKeptSetlistStaysAvailableWithUpdatesPendingUntilAnOfflineUpdateDownloadsThem() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            RetentionRig(temp.root).use { rig ->
                rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
                rig.refresh()
                val setlist = rig.keepInSetlist(SONG_ID)
                rig.markOffline(SONG_ID)
                val upkeep = rig.upkeep(scope)
                upkeep.start()
                awaitKept(upkeep, setlist) { it.phase == Phase.DOWNLOADED && it.updatePending == 0 }

                rig.server.failing = true
                rig.server.pages[NEW_FILE] = 3
                rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2))
                rig.refresh()
                val pending = awaitKept(upkeep, setlist) { it.updatePending == SHEETS_PER_SONG }
                assertEquals(Phase.DOWNLOADED, pending.phase)
                assertEquals(SHEETS_PER_SONG, pending.downloaded)

                // Paused, the upkeep downloads nothing: only the offline downloader can bring the update.
                upkeep.cancel(setlist)
                awaitKept(upkeep, setlist) { it.paused }
                rig.server.failing = false
                rig.offlineDownloader().checkAll()

                val updated = awaitKept(upkeep, setlist) { it.updatePending == 0 }
                assertEquals(Phase.DOWNLOADED, updated.phase)
                assertEquals(3, rig.pagesOf(partC(NEW_FILE)))
            }
        } finally {
            scope.cancel()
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
            assertTrue(rig.exists(sheet))

            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()
            assertEquals("still kept by its Offline mark", 2, rig.pagesOf(sheet))

            rig.offlineRepository.removeOfflineSong(SONG_ID)
            rig.userContent.setlists.delete(setlist)
            assertEquals("releasing the last keeper deletes nothing either", 2, rig.pagesOf(sheet))
        }
    }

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
    fun aRenamedSongWhoseOfflineMarkIsRemovedOpensOnlyItsNewName() = runBlocking {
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

            rig.offlineRepository.removeOfflineSong(SONG_ID)

            assertEquals("its record stays, unserved", 1, rig.retention.retained.first().size)
            assertThrows(IOException::class.java) {
                runBlocking { rig.retention.open(SONG_ID, new, beforeDownload = OFFLINE) }
            }
            assertEquals(network(rig, new), rig.retention.open(SONG_ID, new))
            assertEquals(3, rig.pagesOf(new))
        }
    }

    @Test
    fun aLeftoverRecordOfASongNobodyKeepsIsNeverServed() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            val new = partC(NEW_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.refresh()
            val setlist = rig.keepInSetlist(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, old)
            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()

            // Released: its record stays for if it is kept again, but is not served meanwhile.
            rig.userContent.setlistOffline.release(setlist)

            assertEquals(1, rig.retention.retained.first().size)
            assertNull(rig.retention.readableCopy(SONG_ID, new))
            assertThrows(IOException::class.java) {
                runBlocking { rig.retention.open(SONG_ID, new, beforeDownload = OFFLINE) }
            }
            Unit
        }
    }

    @Test
    fun releasingASongKeepsItsRecordsButTheSweepTakesItsOldCopies() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            val new = partC(NEW_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.refresh()
            rig.offlineRepository.addOfflineGame(RetentionRig.GAME_ID)
            val setlist = rig.keepInSetlist(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, old)
            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()

            rig.offlineRepository.removeOfflineGame(RetentionRig.GAME_ID)
            rig.userContent.setlists.delete(setlist)
            assertEquals("no record is dropped", 1, rig.retention.retained.first().size)
            assertTrue("no file is deleted", rig.exists(old))

            rig.retention.sweepOrphans()
            assertFalse("a released Song's record keeps nothing from the sweep", rig.exists(old))
        }
    }

    @Test
    fun aSupersededCopyThatCannotBeDeletedLeavesTheUpdateInPlaceAndTheSweepTakesItLater() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            val new = partC(NEW_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, old)
            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()

            rig.deletesFail = true
            assertTrue(rig.retention.keepCurrent(SONG_ID, new))
            assertEquals(listOf(NEW_FILE), rig.retention.retained.first().map { it.fileName })
            assertTrue("left behind", rig.exists(old))

            rig.retention.sweepOrphans()
            assertTrue("a sweep that can't delete leaves it", rig.exists(old))

            rig.deletesFail = false
            rig.retention.sweepOrphans()
            assertFalse(rig.exists(old))
            assertEquals(new, rig.retention.readableCopy(SONG_ID, new))
        }
    }

    @Test
    fun theSweepDeletesOnlySheetsThatNoRecordAndNoSongInTheCatalogName() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            val other = partC(OTHER_FILE)
            val gone = partC(GONE_FILE)
            rig.publish(
                apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1),
                apiSong(OTHER_ID, OTHER_FILE, pageCount = 1, lastModified = V1),
            )
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, old)
            rig.store.download(other)
            rig.store.download(gone)
            val inFlight = rig.leaveInterruptedDownload(gone)
            // Renamed: only the record names the kept Song's old file now.
            rig.publish(
                apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2),
                apiSong(OTHER_ID, OTHER_FILE, pageCount = 1, lastModified = V1),
            )
            rig.refresh()

            rig.retention.sweepOrphans()

            assertFalse("no record or Song names it", rig.exists(gone))
            assertTrue("a record names it", rig.exists(old))
            assertTrue("a Song in the catalog names it", rig.exists(other))
            assertTrue("a download's temporary file is not the sweep's", FileSystem.SYSTEM.exists(inFlight))
        }
    }

    @Test
    fun theUpkeepSweepsOrphanedSheetsWhenItStarts() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            RetentionRig(temp.root).use { rig ->
                val gone = partC(GONE_FILE)
                rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 1, lastModified = V1))
                rig.refresh()
                rig.store.download(gone)

                rig.upkeep(scope).start()

                withTimeout(AWAIT_MS) { while (rig.exists(gone)) delay(POLL_MS) }
            }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun aRefreshThatDropsAKeptSongsAlternatesForgetsTheirRecordsAndOutdatesTheRest() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1, altPageCount = 1))
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.offlineDownloader().checkAll()
            assertEquals(2 * SHEETS_PER_SONG, rig.retention.retained.first().size)

            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()

            val rows = rig.retention.retained.first()
            assertEquals(SHEETS_PER_SONG, rows.size)
            assertTrue("only the plain Sheets are left", rows.none { it.isAlternate })
            assertTrue("and they are outdated", rows.all { it.outdated })
        }
    }

    @Test
    fun anUpdateKeepsTheCopyItSupersedesWhileAnotherKeptSongsRecordNamesIt() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val shared = partC(OLD_FILE)
            val new = partC(NEW_FILE)
            rig.publish(
                apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1),
                apiSong(OTHER_ID, OLD_FILE, pageCount = 2, lastModified = V1),
            )
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.markOffline(OTHER_ID)
            rig.retention.keepCurrent(SONG_ID, shared)
            rig.retention.keepCurrent(OTHER_ID, shared)
            rig.publish(
                apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2),
                apiSong(OTHER_ID, OLD_FILE, pageCount = 2, lastModified = V1),
            )
            rig.refresh()

            assertTrue(rig.retention.keepCurrent(SONG_ID, new))

            assertTrue("the other Song's record still names it", rig.exists(shared))
            assertEquals(shared, rig.retention.readableCopy(OTHER_ID, shared))
        }
    }

    @Test
    fun aRefreshKeepsAnUnkeptSongsChangedSheetWhileAKeptSongsRecordNamesIt() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val shared = partC(OLD_FILE)
            rig.publish(
                apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1),
                apiSong(OTHER_ID, OLD_FILE, pageCount = 2, lastModified = V1),
            )
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, shared)

            // Only the Song nobody keeps changes.
            rig.publish(
                apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1),
                apiSong(OTHER_ID, OLD_FILE, pageCount = 3, lastModified = V2),
            )
            rig.refresh()

            assertTrue("the kept Song's record names it", rig.exists(shared))
            assertEquals(shared, rig.retention.readableCopy(SONG_ID, shared))
        }
    }

    @Test
    fun aRefreshAdoptsAKeptSongsSheetDownloadedBeforeItWasRecordedAsOutdated() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.markOffline(SONG_ID)
            // Downloaded by a version that kept no records.
            rig.store.download(sheet)
            assertTrue(rig.retention.retained.first().isEmpty())

            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V2))
            rig.server.pages[OLD_FILE] = 3
            rig.refresh()

            assertTrue(rig.retention.retained.first().single().outdated)
            assertTrue("the adopted copy is downloaded again", rig.retention.keepCurrent(SONG_ID, sheet))
            assertEquals(3, rig.pagesOf(sheet))
        }
    }

    @Test
    fun aRefreshThatRenamesAKeptSongAdoptsItsUnrecordedSheetAsTheCopyToServe() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            val new = partC(NEW_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.store.download(old)

            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()

            assertEquals(disk(rig, old), rig.retention.open(SONG_ID, new, beforeDownload = OFFLINE))
            assertEquals(2, rig.pagesOf(old))
        }
    }

    @Test
    fun aRenamedSongKeptAgainAfterARemovedMarkStillOpensItsOldCopyOfflineThroughASweep() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            val new = partC(NEW_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, old)
            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()
            rig.server.failing = true
            assertThrows(IOException::class.java) { runBlocking { rig.retention.keepCurrent(SONG_ID, new) } }

            rig.offlineRepository.removeOfflineSong(SONG_ID)
            rig.markOffline(SONG_ID)

            assertEquals(disk(rig, old), rig.retention.open(SONG_ID, new, beforeDownload = OFFLINE))
            rig.retention.sweepOrphans()
            assertEquals(disk(rig, old), rig.retention.open(SONG_ID, new, beforeDownload = OFFLINE))
            assertEquals(2, rig.pagesOf(old))
        }
    }

    @Test
    fun anOutdatedSongKeptAgainAfterARemovedMarkStillFetchesItsUpdate() = runBlocking {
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

            rig.offlineRepository.removeOfflineSong(SONG_ID)
            rig.markOffline(SONG_ID)

            assertTrue("the outdated copy is downloaded again", rig.retention.keepCurrent(SONG_ID, sheet))
            assertEquals(3, rig.pagesOf(sheet))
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
    fun aSongKeptAgainWhileTheSweepWaitsForItsOldCopyKeepsIt() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            val new = partC(NEW_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.markOffline(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, old)
            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2))
            rig.refresh()
            rig.offlineRepository.removeOfflineSong(SONG_ID)

            // Something holds the old copy's file while the sweep finds it orphaned; then it is kept again.
            rig.server.hold()
            val holder = async(Dispatchers.IO) { rig.store.download(old) }
            delay(SETTLE_MS)
            val sweep = async(Dispatchers.IO) { rig.retention.sweepOrphans() }
            delay(SETTLE_MS)
            rig.markOffline(SONG_ID)
            rig.server.release()
            withTimeout(AWAIT_MS) {
                holder.await()
                sweep.await()
            }

            assertEquals(disk(rig, old), rig.retention.open(SONG_ID, new, beforeDownload = OFFLINE))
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

    private fun network(rig: RetentionRig, file: SheetFile) =
        SheetFileResult(rig.store.pathOf(file), SheetSourceType.NETWORK)

    private suspend fun awaitKept(
        upkeep: SetlistUpkeep,
        setlistId: Long,
        predicate: (SetlistOfflineStatus.Kept) -> Boolean,
    ): SetlistOfflineStatus.Kept = withTimeout(AWAIT_MS) {
        upkeep.status(setlistId).first { it is SetlistOfflineStatus.Kept && predicate(it) } as SetlistOfflineStatus.Kept
    }

    private companion object {
        const val AWAIT_MS = 10_000L

        val OFFLINE: () -> Unit = { throw IOException("No network.") }

        /** Every part but Vocals, no alternates: see [RetentionRig.apiSong]. */
        const val SHEETS_PER_SONG = 7

        const val SONG_ID = 7L
        const val OLD_FILE = "Game - Tune"
        const val NEW_FILE = "Game - Tune (Revised)"
        const val FINAL_FILE = "Game - Tune (Final)"
        const val OTHER_ID = 8L
        const val OTHER_FILE = "Game - Other Tune"
        const val GONE_FILE = "Game - Gone Tune"
        const val POLL_MS = 20L

        /** How long opening a Sheet that is on disk may take. */
        const val PROMPT_MS = 2_000L

        /** Long enough for a sweep nothing holds back to finish. */
        const val SETTLE_MS = 300L
        const val V1 = "2026-01-01T00:00:00Z"
        const val V2 = "2026-02-01T00:00:00Z"
        const val V3 = "2026-03-01T00:00:00Z"
    }
}

package com.vgleadsheets.jvm.di

import com.vgleadsheets.jvm.di.RetentionRig.Companion.apiSong
import com.vgleadsheets.jvm.di.RetentionRig.Companion.partC
import com.vgleadsheets.pdf.DeletingRenderFailureHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import net.sigmabeta.sage.logging.BasicHatchet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

/**
 * What the thumbnails' render-failure handler does with a Sheet that failed to render, over real
 * files and databases: it deletes a file that no kept Song's current Sheet or record names, so it
 * downloads again, readable or not; a kept or named file stays, and a Page asked for past the end
 * deletes nothing, so a retained copy with fewer Pages than the catalog asks for is never lost.
 */
class UnrenderableSheetTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun aPagePastTheEndOfARetainedCopyLeavesTheCopyReadable() = runBlocking {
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

            val opened = rig.retention.open(SONG_ID, new) { throw IOException("No network.") }
            val pastTheEnd = IllegalArgumentException("PDF only has 2 pages, can't render page 2.")
            handler(rig).onRenderFailed(opened.path, pastTheEnd)

            assertEquals(old, rig.retention.readableCopy(SONG_ID, new))
            assertEquals(2, rig.pagesOf(old))
        }
    }

    @Test
    fun aPagePastTheEndOfASheetNobodyKeepsLeavesItInPlace() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 3, lastModified = V1))
            rig.server.pages[OLD_FILE] = 2
            rig.refresh()
            rig.retention.download(SONG_ID, sheet)

            val pastTheEnd = IllegalArgumentException("PDF only has 2 pages, can't render page 2.")
            handler(rig).onRenderFailed(rig.store.pathOf(sheet), pastTheEnd)

            assertTrue(rig.exists(sheet))
        }
    }

    @Test
    fun aReadableSheetNobodyKeepsThatFailsToRenderIsDeletedSoItDownloadsAgain() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 1, lastModified = V1))
            rig.refresh()
            rig.retention.download(SONG_ID, sheet)

            handler(rig).onRenderFailed(rig.store.pathOf(sheet), IOException("file not in PDF format"))

            assertFalse(rig.exists(sheet))
        }
    }

    @Test
    fun aReadableSheetOfAKeptSongThatFailsToRenderIsKept() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 1, lastModified = V1))
            rig.refresh()
            rig.keepInSetlist(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, sheet)

            handler(rig).onRenderFailed(rig.store.pathOf(sheet), IOException("file not in PDF format"))

            assertTrue(rig.exists(sheet))
        }
    }

    @Test
    fun anUnreadableSheetAKeptRecordNamesIsKept() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 1, lastModified = V1))
            rig.refresh()
            rig.keepInSetlist(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, old)
            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 1, lastModified = V2))
            rig.refresh()
            rig.corrupt(old)

            handler(rig).onRenderFailed(rig.store.pathOf(old), IOException("file not in PDF format"))

            assertTrue(rig.exists(old))
        }
    }

    @Test
    fun aSheetOnlyAReleasedSongsRecordNamesIsDeleted() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 1, lastModified = V1))
            rig.refresh()
            val setlist = rig.keepInSetlist(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, old)
            rig.publish(apiSong(SONG_ID, NEW_FILE, pageCount = 1, lastModified = V2))
            rig.refresh()
            rig.userContent.setlistOffline.release(setlist)

            handler(rig).onRenderFailed(rig.store.pathOf(old), IOException("file not in PDF format"))

            assertFalse(rig.exists(old))
        }
    }

    @Test
    fun anUnreadableSheetOfAKeptSongIsKept() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 1, lastModified = V1))
            rig.refresh()
            rig.retention.download(SONG_ID, sheet)
            rig.markOffline(SONG_ID)
            rig.corrupt(sheet)

            handler(rig).onRenderFailed(rig.store.pathOf(sheet), IOException("file not in PDF format"))

            assertTrue(rig.exists(sheet))
        }
    }

    @Test
    fun anUnreadableSheetNobodyKeepsIsDeletedSoItDownloadsAgain() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 1, lastModified = V1))
            rig.refresh()
            rig.retention.download(SONG_ID, sheet)
            rig.corrupt(sheet)

            handler(rig).onRenderFailed(rig.store.pathOf(sheet), IOException("file not in PDF format"))

            assertFalse(rig.exists(sheet))
        }
    }

    @Test
    fun aSheetThatIsAlreadyGoneIsNotAnError() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 1, lastModified = V1))
            rig.refresh()

            handler(rig).onRenderFailed(rig.store.pathOf(sheet), IOException("file not in PDF format"))

            assertFalse(rig.exists(sheet))
        }
    }

    @Test
    fun otherSheetsAreLeftAlone() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val broken = partC(OLD_FILE)
            val fine = partC(OTHER_FILE)
            rig.publish(
                apiSong(SONG_ID, OLD_FILE, pageCount = 1, lastModified = V1),
                apiSong(OTHER_ID, OTHER_FILE, pageCount = 1, lastModified = V1),
            )
            rig.refresh()
            rig.retention.download(SONG_ID, broken)
            rig.retention.download(OTHER_ID, fine)
            rig.corrupt(broken)

            handler(rig).onRenderFailed(rig.store.pathOf(broken), IOException("file not in PDF format"))

            assertFalse(rig.exists(broken))
            assertTrue(rig.exists(fine))
            assertEquals(1, rig.pagesOf(fine))
        }
    }

    @Test
    fun aSheetWhoseDownloadIsUnderWayIsLeftAtOnce() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 1, lastModified = V1))
            rig.refresh()
            rig.retention.download(SONG_ID, sheet)

            // The render fails while a download of the file is under way: the next failure decides.
            rig.server.hold()
            val download = async(Dispatchers.IO) { rig.store.download(sheet) }
            delay(SETTLE_MS)
            val failure = IOException("file not in PDF format")
            val discarded = withTimeout(PROMPT_MS) {
                rig.retention.discardUnrenderable(rig.store.pathOf(sheet), failure)
            }

            assertFalse(discarded)
            assertTrue(rig.exists(sheet))
            rig.server.release()
            withTimeout(AWAIT_MS) { download.await() }
        }
    }

    private fun handler(rig: RetentionRig) = DeletingRenderFailureHandler(rig.retention, BasicHatchet())

    private companion object {
        const val SONG_ID = 7L
        const val OLD_FILE = "Game - Tune"
        const val NEW_FILE = "Game - Tune (Revised)"
        const val OTHER_ID = 8L
        const val OTHER_FILE = "Game - Other Tune"
        const val V1 = "2026-01-01T00:00:00Z"
        const val V2 = "2026-02-01T00:00:00Z"

        /** Long enough for a step nothing holds back to finish. */
        const val SETTLE_MS = 300L
        const val AWAIT_MS = 10_000L

        /** How long deciding about a file another download holds may take. */
        const val PROMPT_MS = 2_000L
    }
}

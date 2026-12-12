package com.vgleadsheets.jvm.di

import com.vgleadsheets.jvm.di.RetentionRig.Companion.apiSong
import com.vgleadsheets.jvm.di.RetentionRig.Companion.partC
import com.vgleadsheets.pdf.DeletingRenderFailureHandler
import kotlinx.coroutines.runBlocking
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
 * files and databases: it deletes only a file that is unreadable and that nobody keeps, so a
 * retained copy with fewer Pages than the catalog asks for is never lost.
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
    fun aReadableSheetThatFailsToRenderIsKept() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 1, lastModified = V1))
            rig.refresh()
            rig.retention.download(SONG_ID, sheet)

            handler(rig).onRenderFailed(rig.store.pathOf(sheet), IOException("file not in PDF format"))

            assertTrue(rig.exists(sheet))
        }
    }

    @Test
    fun anUnreadableSheetARecordNamesIsKept() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val sheet = partC(OLD_FILE)
            rig.publish(apiSong(SONG_ID, OLD_FILE, pageCount = 1, lastModified = V1))
            rig.refresh()
            val setlist = rig.keepInSetlist(SONG_ID)
            rig.retention.keepCurrent(SONG_ID, sheet)
            rig.userContent.setlistOffline.release(setlist)
            rig.corrupt(sheet)

            handler(rig).onRenderFailed(rig.store.pathOf(sheet), IOException("file not in PDF format"))

            assertTrue(rig.exists(sheet))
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

    private fun handler(rig: RetentionRig) = DeletingRenderFailureHandler(rig.retention, BasicHatchet())

    private companion object {
        const val SONG_ID = 7L
        const val OLD_FILE = "Game - Tune"
        const val NEW_FILE = "Game - Tune (Revised)"
        const val V1 = "2026-01-01T00:00:00Z"
        const val V2 = "2026-02-01T00:00:00Z"
    }
}

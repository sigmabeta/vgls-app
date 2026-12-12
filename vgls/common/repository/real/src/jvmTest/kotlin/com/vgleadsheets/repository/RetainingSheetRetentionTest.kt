package com.vgleadsheets.repository

import com.vgleadsheets.database.source.RetainedSheetDataSource
import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.SheetFileStore
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.time.TimeProvider
import okio.Path.Companion.toPath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** How much of the catalog the Sheet retention reads, without databases or files. */
class RetainingSheetRetentionTest {
    private val unused: (String) -> Any? = { error("unexpected call to $it") }

    @Test
    fun aFailedRenderAsksTheCatalogOnceHoweverManySongsAreKept() = runTest {
        val file = SheetFile(fileName = "Game - Tune", partApiId = "C", isAlternate = false)
        val catalogReads = mutableListOf<String>()
        val retention = RetainingSheetRetention(
            store = object : SheetFileStore by stub<SheetFileStore>("fileAt" to { file }, fallback = unused) {
                override suspend fun deleteIfIdle(file: SheetFile, unwanted: suspend () -> Boolean) = unwanted()
            },
            records = object : RetainedSheetDataSource by stub<RetainedSheetDataSource>(fallback = unused) {
                override suspend fun songsNaming(fileName: String, partApiId: String, isAlternate: Boolean) =
                    emptySet<Long>()
            },
            protectedSongs = { (1L..KEPT_SONGS).toSet() },
            fileNames = object : CatalogFileNames {
                override suspend fun all(): Set<String> = emptySet<String>().also { catalogReads += "all" }

                override suspend fun songsUsing(fileName: String) = setOf(KEPT_SONGS).also { catalogReads += "using" }
            },
            timeProvider = stub<TimeProvider>(fallback = unused),
            hatchet = RecordingHatchet(),
            updates = stub<CoroutineScope>(fallback = unused),
        )

        val discarded = retention.discardUnrenderable("/pdfs/Game - Tune/C.pdf".toPath(), Exception("no PDF"))

        assertFalse(discarded, "the last kept Song's current Sheet stays")
        assertEquals(1, catalogReads.size, "catalog reads: $catalogReads")
    }

    private companion object {
        const val KEPT_SONGS = 20L
    }
}

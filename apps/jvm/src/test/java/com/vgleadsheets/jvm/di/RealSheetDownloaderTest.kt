package com.vgleadsheets.jvm.di

import com.vgleadsheets.downloader.RealSheetDownloader
import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.SheetFileResult
import com.vgleadsheets.downloader.SheetSourceType
import com.vgleadsheets.environment.Environment
import com.vgleadsheets.jvm.di.RetentionRig.Companion.apiSong
import com.vgleadsheets.jvm.di.RetentionRig.Companion.partC
import com.vgleadsheets.settings.part.SelectedPartManager
import com.vgleadsheets.urlinfo.UrlInfoProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import net.sigmabeta.sage.connectivity.NetworkStatus
import net.sigmabeta.sage.connectivity.NetworkStatusProvider
import net.sigmabeta.sage.connectivity.NetworkUnavailableException
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.images.PdfSize
import net.sigmabeta.sage.logging.BasicHatchet
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.settings.environment.EnvironmentManager
import net.sigmabeta.sage.testing.FakeStorage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * The viewer's Sheets as the apps resolve them, over real databases and real files: the
 * [RealSheetDownloader] looks the Song up in the catalog and opens its Sheet through the retention,
 * checking the network before any download it waits for.
 */
class RealSheetDownloaderTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val network = MutableStateFlow(NetworkStatus.ONLINE)

    @After
    fun stop() = scope.cancel()

    @Test
    fun aKeptSongOpensItsRetainedCopyOfflineAndItsUpdateOnceOnline() = runBlocking {
        RetentionRig(temp.root).use { rig ->
            val old = partC(OLD_FILE)
            val new = partC(NEW_FILE)
            val other = partC(OTHER_FILE)
            rig.publish(
                apiSong(SONG_ID, OLD_FILE, pageCount = 2, lastModified = V1),
                apiSong(OTHER_ID, OTHER_FILE, pageCount = 1, lastModified = V1),
            )
            rig.server.pages[OLD_FILE] = 2
            rig.server.pages[NEW_FILE] = 3
            rig.refresh()
            rig.markOffline(SONG_ID)
            val downloader = downloader(rig)
            assertEquals(result(rig, old, SheetSourceType.NETWORK), downloader.getSheet(config(SONG_ID)))
            rig.publish(
                apiSong(SONG_ID, NEW_FILE, pageCount = 3, lastModified = V2),
                apiSong(OTHER_ID, OTHER_FILE, pageCount = 1, lastModified = V1),
            )
            rig.refresh()

            network.value = NetworkStatus.ONLINE_API_UNREACHABLE
            assertEquals(result(rig, old, SheetSourceType.DISK), downloader.getSheet(config(SONG_ID)))
            assertEquals(2, rig.pagesOf(old))
            assertThrows(NetworkUnavailableException::class.java) {
                runBlocking { downloader.getSheet(config(OTHER_ID)) }
            }
            assertFalse("nothing is fetched without the network", rig.exists(other))

            // Online, the retained copy still opens at once, and its update lands in the background.
            network.value = NetworkStatus.ONLINE
            assertEquals(result(rig, old, SheetSourceType.DISK), downloader.getSheet(config(SONG_ID)))
            withTimeout(AWAIT_MS) { while (!rig.exists(new)) delay(POLL_MS) }
            assertEquals(result(rig, new, SheetSourceType.DISK), downloader.getSheet(config(SONG_ID)))
            assertEquals(3, rig.pagesOf(new))
            assertEquals(result(rig, other, SheetSourceType.NETWORK), downloader.getSheet(config(OTHER_ID)))
        }
    }

    private suspend fun downloader(rig: RetentionRig): RealSheetDownloader {
        val dispatchers = Dispatchers.IO.let { SageDispatchers(it, it, it, it) }
        val storage = FakeStorage()
        val urlInfo = UrlInfoProvider(
            EnvironmentManager(storage = storage, environments = Environment.entries, default = Environment.PROD),
            SelectedPartManager(storage),
            DebugSettingsManager(storage),
            scope,
            dispatchers,
        )
        withTimeout(AWAIT_MS) { urlInfo.urlInfoFlow.first { it.loaded } }
        return RealSheetDownloader(
            urlInfoProvider = urlInfo,
            songRepository = rig.songRepository,
            sheetRetention = rig.retention,
            hatchet = BasicHatchet(),
            networkStatusProvider = object : NetworkStatusProvider {
                override val status = network

                override suspend fun checkApiAvailability() = Unit
            },
        )
    }

    private fun config(songId: Long) = PdfConfigById(
        documentId = songId,
        pageNumber = 0,
        isAltSelected = false,
        pdfSize = PdfSize.LARGE,
    )

    private fun result(rig: RetentionRig, file: SheetFile, source: SheetSourceType) =
        SheetFileResult(rig.store.pathOf(file), source)

    private companion object {
        const val AWAIT_MS = 10_000L
        const val POLL_MS = 20L
        const val SONG_ID = 7L
        const val OTHER_ID = 8L
        const val OLD_FILE = "Game - Tune"
        const val NEW_FILE = "Game - Tune (Revised)"
        const val OTHER_FILE = "Game - Other Tune"
        const val V1 = "2026-01-01T00:00:00Z"
        const val V2 = "2026-02-01T00:00:00Z"
    }
}

package com.vgleadsheets.uitest.harness

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.vgleadsheets.downloader.SheetFile
import com.vgleadsheets.downloader.sheetPartApiId
import com.vgleadsheets.downloader.SheetRetention
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.sigmabeta.sage.connectivity.NetworkStatusProvider
import net.sigmabeta.sage.connectivity.allowsApiRequests
import okio.FileSystem
import com.vgleadsheets.repository.SongRepository
import com.vgleadsheets.urlinfo.UrlInfoProvider
import com.vgleadsheets.urlinfo.requirePartId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.sigmabeta.sage.pdf.DocumentRegionDecoder
import net.sigmabeta.sage.pdf.DocumentRegionDecoderSource
import net.sigmabeta.sage.pdf.PdfConfigById
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Opens every Sheet as flat-colour Pages, with the page count the song has for the selected part
 * (Part C when the song has no sheet for that part), so the viewer never reads or renders a PDF.
 *
 * Once a spec calls [readFromStore], it opens Sheets the way the app does instead: through the
 * [SheetRetention] over the real store (a readable copy, else a download, which fails with no
 * network), with as many Pages as the file it opened says.
 *
 * It counts the Sheets open at once ([openNow], and the most since [resetOpenCount] in
 * [mostOpenAtOnce]), so a spec can check that a reader keeps only a few open.
 */
class FlatColourSheetDecoderSource(
    private val songRepository: SongRepository,
    private val urlInfoProvider: UrlInfoProvider,
    private val retention: SheetRetention,
    private val network: NetworkStatusProvider,
) : DocumentRegionDecoderSource {
    private val opensToFail = AtomicInteger(0)

    /** Songs whose next opens fail, with how many are left to fail. */
    private val songOpensToFail = mutableMapOf<Long, Int>()

    private val open = AtomicInteger(0)
    private val mostOpen = AtomicInteger(0)

    /** How many Sheets are open now: opened and not yet closed. */
    val openNow: Int get() = open.get()

    /** The most Sheets open at once since the last [resetOpenCount]. */
    val mostOpenAtOnce: Int get() = mostOpen.get()

    private val opened = mutableListOf<PdfConfigById>()

    /** Every config opened so far, in order, including the opens made to fail. */
    val configsOpened: List<PdfConfigById> get() = synchronized(opened) { opened.toList() }

    /** Starts counting [mostOpenAtOnce] again from the Sheets open now. */
    fun resetOpenCount() = mostOpen.set(open.get())

    @Volatile
    private var fromStore = false

    /** From now on, opens Sheets from the store, as the app does. */
    fun readFromStore() {
        fromStore = true
    }

    /** Makes the next [count] opens throw, as a download that fails would, before opening normally again. */
    fun failNextOpens(count: Int) = opensToFail.set(count)

    /** Makes the next [count] opens of [songId]'s Sheet throw, before it opens normally again. */
    fun failNextOpensOf(songId: Long, count: Int) = synchronized(songOpensToFail) {
        songOpensToFail[songId] = count
    }

    /** Songs whose next open waits until a spec releases it. */
    private val heldOpens = mutableMapOf<Long, CompletableDeferred<Unit>>()

    /**
     * Makes the next open of [songId]'s Sheet wait until [release] is called, so a spec can see the
     * Sheet while it is still opening. Call [release] on the test's thread: the open resumes there.
     */
    fun holdNextOpenOf(songId: Long): () -> Unit {
        val gate = CompletableDeferred<Unit>()
        synchronized(heldOpens) { heldOpens[songId] = gate }
        return { gate.complete(Unit) }
    }

    override suspend fun open(config: PdfConfigById): DocumentRegionDecoder {
        synchronized(opened) { opened += config }
        synchronized(heldOpens) { heldOpens.remove(config.documentId) }?.await()
        if (opensToFail.getAndUpdate { maxOf(0, it - 1) } > 0) throw IOException("No network.")
        if (takeSongFailure(config.documentId)) throw IOException("No network.")
        return counted(openUncounted(config))
    }

    private fun takeSongFailure(songId: Long): Boolean = synchronized(songOpensToFail) {
        val left = songOpensToFail[songId] ?: return false
        if (left <= 1) songOpensToFail.remove(songId) else songOpensToFail[songId] = left - 1
        true
    }

    /** [decoder], counted in [openNow] until it is closed. */
    private fun counted(decoder: DocumentRegionDecoder): DocumentRegionDecoder {
        mostOpen.accumulateAndGet(open.incrementAndGet(), ::maxOf)
        return object : DocumentRegionDecoder by decoder {
            private val closed = AtomicBoolean(false)

            override fun close() {
                decoder.close()
                if (closed.compareAndSet(false, true)) open.decrementAndGet()
            }
        }
    }

    private suspend fun openUncounted(config: PdfConfigById): DocumentRegionDecoder {
        // Looked up without suspending. The harness's first-generation runComposeUiTest runs the
        // strip's coroutines on an unconfined dispatcher, so an open that resumed from a database
        // thread would carry on there and have the strip write its state off the test thread. That
        // fails only when the test thread reads the same state at that moment: a rare race, not a
        // failure on every run. The store path resumes from Dispatchers.IO in just the same way, and
        // hasn't tripped only because the few specs that read from the store open a Sheet or two.
        // Not suspending also means a flat open is done before the strip next draws, so a Sheet's
        // Loading place shows only in a spec that holds the open ([holdNextOpenOf]).
        val song = runBlocking { songRepository.getSong(config.documentId).first() }
        val part = song.sheetPartApiId(urlInfoProvider.urlInfoFlow.value.requirePartId())
        if (fromStore) {
            return FlatColourDecoder(pagesFromStore(song.id, SheetFile(song.filename, part, config.isAltSelected)))
        }
        return FlatColourDecoder(song.pageCount(part, config.isAltSelected).coerceAtLeast(1))
    }

    private suspend fun pagesFromStore(songId: Long, file: SheetFile): Int = withContext(Dispatchers.IO) {
        val opened = retention.open(songId, file) {
            if (!network.status.value.allowsApiRequests) throw IOException("No network.")
        }
        ControllableSheetFetcher.pagesIn(FileSystem.SYSTEM.read(opened.path) { readUtf8() })
    }
}

/** [pageCount] Pages in the lead sheets' shape, each region decoded as one flat colour. */
private class FlatColourDecoder(override val pageCount: Int) : DocumentRegionDecoder {
    override val pageAspectRatio: Float = PAGE_WIDTH / PAGE_HEIGHT.toFloat()

    override val imageSize = IntSize(pageCount * PAGE_WIDTH, PAGE_HEIGHT)

    override suspend fun decodeRegion(region: IntRect, sampleSize: Int): ImageBitmap {
        val bitmap = ImageBitmap(maxOf(1, region.width / sampleSize), maxOf(1, region.height / sampleSize))
        Canvas(bitmap).drawRect(
            Rect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat()),
            Paint().apply { color = Color.LightGray },
        )
        return bitmap
    }

    override fun close() = Unit

    private companion object {
        /** US Letter at 4 px per point, the shape of a lead sheet. */
        const val PAGE_WIDTH = 2448
        const val PAGE_HEIGHT = 3168
    }
}

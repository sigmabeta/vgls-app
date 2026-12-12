package com.vgleadsheets.uitest.harness

import com.vgleadsheets.downloader.SheetFetcher
import com.vgleadsheets.downloader.SheetFile
import kotlinx.coroutines.CompletableDeferred
import okio.BufferedSink
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/**
 * The PDF server the UI specs download Sheets from. Every Sheet is a small, real one-page PDF. A spec
 * can [hold] downloads, so they wait until it lets them through one at a time ([releaseOne]) or all
 * at once ([releaseAll]), and can make them [fail].
 */
class ControllableSheetFetcher : SheetFetcher {
    private val lock = Any()
    private var holding = false
    private var failing = false
    private val waiting = ArrayDeque<CompletableDeferred<Unit>>()

    private val requests = AtomicInteger()

    /** Every Sheet served whole, in the order served. */
    val served: MutableList<SheetFile> = CopyOnWriteArrayList()

    /** How many downloads were asked for, including those held, failed or cut off. */
    val requested: Int get() = requests.get()

    /** How many downloads are waiting for the spec to let them through. */
    val heldCount: Int get() = synchronized(lock) { waiting.size }

    override suspend fun fetch(file: SheetFile, sink: BufferedSink) {
        requests.incrementAndGet()
        val gate = synchronized(lock) {
            if (holding) CompletableDeferred<Unit>().also(waiting::addLast) else null
        }
        if (gate != null) {
            try {
                gate.await()
            } finally {
                synchronized(lock) { waiting.remove(gate) }
            }
        }
        if (synchronized(lock) { failing }) throw IOException("The fake PDF server failed $file.")
        sink.write(ONE_PAGE_PDF)
        served += file
    }

    /** From now on, downloads wait for [releaseOne] or [releaseAll]. */
    fun hold() = synchronized(lock) { holding = true }

    /** Lets the oldest waiting download through; false when none is waiting. */
    fun releaseOne(): Boolean = synchronized(lock) { waiting.removeFirstOrNull() }?.complete(Unit) ?: false

    /** Lets every waiting download through, and stops holding new ones. */
    fun releaseAll() {
        val released = synchronized(lock) {
            holding = false
            waiting.toList().also { waiting.clear() }
        }
        released.forEach { it.complete(Unit) }
    }

    /** Makes downloads fail ([failing] true) or succeed again. */
    fun fail(failing: Boolean) = synchronized(lock) { this.failing = failing }

    private companion object {
        /** A minimal one-page PDF: what the store checks for is `%PDF-` at its start and `%%EOF` at its end. */
        val ONE_PAGE_PDF = listOf(
            "%PDF-1.4",
            "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj",
            "2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj",
            "3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 612 792] >> endobj",
            "trailer << /Root 1 0 R >>",
            "%%EOF",
        ).joinToString(separator = "\n", postfix = "\n").encodeToByteArray()
    }
}

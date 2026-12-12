package com.vgleadsheets.downloader

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The shared PDF store's per-file download: a Sheet lands at the path the viewer and ordinary Offline
 * marks read, only once it is whole and readable, and a failed or cancelled download leaves nothing
 * half-written behind.
 */
class VerifiedSheetFileStoreTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val root: Path get() = temp.root.toOkioPath()
    private val fs = FileSystem.SYSTEM
    private val file = SheetFile(fileName = "Game - Song", partApiId = "C", isAlternate = true)
    private val target: Path get() = root / "pdfs" / "Game - Song" / "C [ALT].pdf"

    private var fetches = 0
    private var respond: suspend (okio.BufferedSink) -> Unit = { it.write(PDF) }

    private val store by lazy {
        VerifiedSheetFileStore(
            fileSystem = fs,
            storageDirectoryProvider = object : StorageDirectoryProvider {
                override fun getStorageDirectory() = root
            },
            fetcher = SheetFetcher { _, sink ->
                fetches++
                respond(sink)
            },
        )
    }

    @Test
    fun aSheetIsFetchedIntoTheSharedStorePath() = runBlocking {
        assertTrue(store.ensure(file))

        assertEquals(target, store.pathOf(file))
        assertContentEquals(PDF, fs.read(target) { readByteArray() })
        assertTrue(store.isReadable(file))
        assertEquals(listOf("C [ALT].pdf"), namesIn(target.parent!!))
    }

    @Test
    fun aSheetAlreadyPresentAndReadableIsNotFetchedAgain() = runBlocking {
        writeTarget(PDF)

        assertFalse(store.ensure(file))

        assertEquals(0, fetches)
    }

    @Test
    fun aPresentButUnreadableFileIsFetchedAgain() = runBlocking {
        writeTarget(ByteArray(0))
        assertFalse(store.isReadable(file))

        assertTrue(store.ensure(file))

        assertContentEquals(PDF, fs.read(target) { readByteArray() })
    }

    @Test
    fun aFailedDownloadLeavesNoPartialTarget() = runBlocking {
        respond = { sink ->
            sink.write(PDF.copyOf(PARTIAL))
            sink.flush()
            throw IOException("connection reset")
        }

        assertFailsWith<IOException> { store.ensure(file) }

        assertFalse(fs.exists(target))
        assertEquals(emptyList(), namesIn(target.parent!!))
    }

    @Test
    fun aResponseThatIsNotAPdfIsRejectedAndLeavesNoTarget() = runBlocking {
        respond = { it.writeUtf8("<html>Not found</html>") }

        assertFailsWith<UnreadableSheetException> { store.ensure(file) }

        assertFalse(fs.exists(target))
        assertEquals(emptyList(), namesIn(target.parent!!))
    }

    @Test
    fun anEmptyResponseIsRejected() = runBlocking {
        respond = { }

        assertFailsWith<UnreadableSheetException> { store.ensure(file) }

        assertFalse(fs.exists(target))
    }

    @Test
    fun aCancelledDownloadLeavesNoPartialTarget() = runBlocking {
        val started = CompletableDeferred<Unit>()
        respond = { sink ->
            sink.write(PDF.copyOf(PARTIAL))
            sink.flush()
            started.complete(Unit)
            awaitCancellation()
        }

        val job = launch { store.ensure(file) }
        started.await()
        job.cancelAndJoin()

        assertFalse(fs.exists(target))
        assertEquals(emptyList(), namesIn(target.parent!!))
    }

    @Test
    fun aFailedReplacementKeepsTheFileAlreadyThere() = runBlocking {
        val old = PDF + "old".encodeToByteArray()
        writeTarget(old)
        respond = { throw IOException("offline") }

        assertFailsWith<IOException> { store.download(file) }

        assertContentEquals(old, fs.read(target) { readByteArray() })
    }

    @Test
    fun aSuccessfulReplacementTakesOver() = runBlocking {
        writeTarget(PDF + "old".encodeToByteArray())

        store.download(file)

        assertContentEquals(PDF, fs.read(target) { readByteArray() })
    }

    @Test
    fun clearingInterruptedDownloadsRemovesOnlyTheirLeftovers() = runBlocking {
        writeTarget(PDF)
        val leftover = target.parent!! / "Bb.pdf${VerifiedSheetFileStore.TEMP_SUFFIX}"
        fs.write(leftover) { write(PDF.copyOf(PARTIAL)) }

        store.clearInterruptedDownloads()

        assertEquals(listOf("C [ALT].pdf"), namesIn(target.parent!!))
    }

    @Test
    fun clearingInterruptedDownloadsWithNoStoreYetDoesNothing() {
        store.clearInterruptedDownloads()

        assertFalse(fs.exists(root / "pdfs"))
    }

    private fun writeTarget(bytes: ByteArray) {
        fs.createDirectories(target.parent!!)
        fs.write(target) { write(bytes) }
    }

    private fun namesIn(dir: Path): List<String> =
        if (fs.exists(dir)) fs.list(dir).map { it.name }.sorted() else emptyList()

    private companion object {
        val PDF = listOf("%PDF-1.4", "1 0 obj << /Type /Catalog >> endobj", "trailer << /Root 1 0 R >>", "%%EOF")
            .joinToString(separator = "\n", postfix = "\n")
            .encodeToByteArray()
        const val PARTIAL = 12
    }
}

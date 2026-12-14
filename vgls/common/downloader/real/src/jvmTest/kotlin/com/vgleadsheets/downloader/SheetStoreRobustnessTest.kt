package com.vgleadsheets.downloader

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okio.FileMetadata
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The store when other code works on the same files at the same time: the viewer writing a Sheet
 * directly, a catalog refresh deleting a Song's folder, and other callers downloading the same Sheet.
 */
class SheetStoreRobustnessTest {
    private val fake = FakeFileSystem()
    private val fs = HookedFileSystem(fake)
    private val root = "/store".toPath()
    private val file = SheetFile(fileName = "Game - Song", partApiId = "C", isAlternate = false)
    private val target = root / "pdfs" / "Game - Song" / "C.pdf"

    private var fetches = 0
    private var respond: suspend (okio.BufferedSink) -> Unit = { it.write(PDF) }

    private val store = VerifiedSheetFileStore(
        fileSystem = fs,
        storageDirectoryProvider = object : StorageDirectoryProvider {
            override fun getStorageDirectory() = root
        },
        fetcher = SheetFetcher { _, sink ->
            fetches++
            respond(sink)
        },
    )

    @Test
    fun aFileDeletedWhileItIsCheckedReadsAsNotReadable() {
        writeTarget(PDF)
        fs.afterMetadata = { path -> if (path == target) fake.delete(path) }

        assertFalse(store.isReadable(file))
    }

    @Test
    fun aFolderDeletedDuringTheSweepDoesNotStopIt() {
        val stale = root / "pdfs" / "Other - Song" / "Bb.pdf.1${VerifiedSheetFileStore.TEMP_SUFFIX}"
        writeAt(stale, PDF)
        writeTarget(PDF)
        fs.afterListed = { entry ->
            if (entry == root / "pdfs" / "Game - Song") fake.deleteRecursively(entry)
        }

        store.clearInterruptedDownloads()

        assertFalse(fake.exists(stale))
    }

    @Test
    fun theSweepDeletesFilesOnlyNeverAFolderNamedLikeADownload() {
        val folder = root / "pdfs" / "Odd${VerifiedSheetFileStore.TEMP_SUFFIX}"
        writeAt(folder / "C.pdf", PDF)

        store.clearInterruptedDownloads()

        assertTrue(fake.exists(folder / "C.pdf"))
    }

    @Test
    fun aTruncatedPdfIsNotReadableAndIsFetchedAgain() = runBlocking {
        writeTarget(PDF.copyOf(PDF.size - EOF_LINE))
        assertFalse(store.isReadable(file))

        assertTrue(store.ensure(file))

        assertContentEquals(PDF, fake.read(target) { readByteArray() })
    }

    @Test
    fun aDownloadThatIsCutShortIsRejected() = runBlocking {
        respond = { it.write(PDF.copyOf(PDF.size - EOF_LINE)) }

        val result = runCatching { store.ensure(file) }

        assertTrue(result.exceptionOrNull() is UnreadableSheetException)
        assertFalse(fake.exists(target))
    }

    @Test
    fun aPdfWithTrailingBytesAfterItsEndMarkerIsReadable() {
        writeTarget(PDF + ByteArray(TRAILING_BYTES) { ' '.code.toByte() })

        assertTrue(store.isReadable(file))
    }

    @Test
    fun twoCallersEnsuringOneSheetFetchItOnce() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        respond = { sink ->
            gate.await()
            sink.write(PDF)
        }

        val first = async(start = CoroutineStart.UNDISPATCHED) { store.ensure(file) }
        val second = async(start = CoroutineStart.UNDISPATCHED) { store.ensure(file) }
        gate.complete(Unit)

        assertEquals(setOf(true, false), setOf(first.await(), second.await()))
        assertEquals(1, fetches)
    }

    @Test
    fun theSweepLeavesADownloadInProgressAlone() = runBlocking {
        val writing = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        respond = { sink ->
            sink.write(PDF.copyOf(PARTIAL))
            sink.flush()
            writing.complete(Unit)
            finish.await()
            sink.write(PDF.copyOfRange(PARTIAL, PDF.size))
        }

        val download = async { store.ensure(file) }
        writing.await()
        store.clearInterruptedDownloads()
        finish.complete(Unit)

        assertTrue(download.await())
        assertContentEquals(PDF, fake.read(target) { readByteArray() })
    }

    @Test
    fun eachDownloadWritesItsOwnTemporaryFile() = runBlocking {
        val temps = mutableListOf<String>()
        fs.afterSink = { path -> temps += path.name }

        store.download(file)
        store.download(file)

        assertEquals(2, temps.size)
        assertEquals(2, temps.toSet().size)
        assertTrue(temps.all { it.startsWith("C.pdf") && it.endsWith(VerifiedSheetFileStore.TEMP_SUFFIX) })
    }

    @Test
    fun deletingIfIdleLeavesASheetBeingDownloadedAtOnce() = runBlocking {
        val writing = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        respond = { sink ->
            writing.complete(Unit)
            finish.await()
            sink.write(PDF)
        }

        val download = async { store.download(file) }
        writing.await()
        var asked = false
        val deleted = store.deleteIfIdle(file) { true.also { asked = true } }
        finish.complete(Unit)
        download.await()

        assertFalse(deleted)
        assertFalse(asked, "nothing is decided while the download holds the Sheet")
        assertTrue(store.isReadable(file))
    }

    @Test
    fun theStoreKeepsNothingForSheetsNobodyIsWorkingOn() = runBlocking {
        repeat(MANY_SHEETS) { index ->
            val sheet = SheetFile(fileName = "Game - Song $index", partApiId = "C", isAlternate = false)
            store.ensure(sheet)
            store.deleteIfIdle(sheet) { false }
            store.deleteIf(sheet) { true }
        }
        respond = { throw okio.IOException("offline") }
        assertFailsWith<okio.IOException> { store.download(file) }

        assertEquals(0, store.busyTargets())
    }

    private fun writeTarget(bytes: ByteArray) = writeAt(target, bytes)

    private fun writeAt(path: Path, bytes: ByteArray) {
        fake.createDirectories(checkNotNull(path.parent))
        fake.write(path) { write(bytes) }
    }

    /** A file system that lets a test act right after the store looks at a path. */
    class HookedFileSystem(delegate: FileSystem) : ForwardingFileSystem(delegate) {
        var afterMetadata: (Path) -> Unit = {}

        /** Called with each entry a directory listing yields, before the caller sees it. */
        var afterListed: (Path) -> Unit = {}
        var afterSink: (Path) -> Unit = {}

        override fun metadataOrNull(path: Path): FileMetadata? =
            super.metadataOrNull(path).also { afterMetadata(path) }

        override fun list(dir: Path): List<Path> = super.list(dir).onEach(afterListed)

        override fun listOrNull(dir: Path): List<Path>? = super.listOrNull(dir)?.onEach(afterListed)

        override fun listRecursively(dir: Path, followSymlinks: Boolean): Sequence<Path> =
            super.listRecursively(dir, followSymlinks).onEach(afterListed)

        override fun sink(file: Path, mustCreate: Boolean) = super.sink(file, mustCreate).also { afterSink(file) }
    }

    private companion object {
        val PDF = listOf("%PDF-1.4", "1 0 obj << /Type /Catalog >> endobj", "trailer << /Root 1 0 R >>", "%%EOF")
            .joinToString(separator = "\n", postfix = "\n")
            .encodeToByteArray()

        /** The length of the `%%EOF` line, newline included. */
        const val EOF_LINE = 6
        const val PARTIAL = 12
        const val TRAILING_BYTES = 200
        const val MANY_SHEETS = 200
    }
}

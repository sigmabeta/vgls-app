package com.vgleadsheets.downloader

import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.IOException
import okio.Path
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * The store on a file system that, like Windows, neither replaces nor deletes a file a reader has
 * open: an update lands beside the open copy as a newer version and is the Sheet's copy from then
 * on, and the copy it superseded goes once nothing holds it.
 */
class OpenSheetReplacementTest {
    private val fs = OpenFilesFileSystem(FakeFileSystem())
    private val root = "/store".toPath()
    private val file = SheetFile(fileName = "Game - Song", partApiId = "C", isAlternate = true)
    private val plain = root / "pdfs" / "Game - Song" / "C [ALT].pdf"
    private val second = root / "pdfs" / "Game - Song" / "C [ALT] (1).pdf"
    private val third = root / "pdfs" / "Game - Song" / "C [ALT] (2).pdf"

    private var fetches = 0
    private var serving = OLD

    private val store = VerifiedSheetFileStore(
        fileSystem = fs,
        storageDirectoryProvider = object : StorageDirectoryProvider {
            override fun getStorageDirectory() = root
        },
        fetcher = SheetFetcher { _, sink ->
            fetches++
            sink.write(serving)
        },
    )

    @Test
    fun anUpdateOfAnOpenSheetLandsBesideItAsTheSheetsCopy() = runBlocking {
        store.ensure(file)
        fs.open += plain
        serving = NEW

        store.download(file)

        assertEquals(second, store.pathOf(file))
        assertContentEquals(NEW, fs.read(second) { readByteArray() })
        assertContentEquals(OLD, fs.read(plain) { readByteArray() }, "the open copy stays whole")
        assertTrue(store.isReadable(file))
        assertEquals(listOf(file), store.storedFiles())
        assertEquals(file, store.fileAt(second))
        assertEquals(listOf("C [ALT] (1).pdf", "C [ALT].pdf"), namesIn(plain.parent!!))
    }

    @Test
    fun aCurrentCopyBesideAnOpenOneIsNotFetchedAgain() = runBlocking {
        store.ensure(file)
        fs.open += plain
        store.download(file)
        val fetched = fetches

        assertFalse(store.ensure(file))

        assertEquals(fetched, fetches)
    }

    @Test
    fun theSupersededCopyGoesAtTheSheetsNextEnsureOnceNothingHoldsIt() = runBlocking {
        store.ensure(file)
        fs.open += plain
        serving = NEW
        store.download(file)
        assertFalse(store.ensure(file))
        assertTrue(fs.exists(plain), "still open, so still there")

        fs.open.clear()
        assertFalse(store.ensure(file))

        assertFalse(fs.exists(plain))
        assertEquals(second, store.pathOf(file))
        assertContentEquals(NEW, fs.read(store.pathOf(file)) { readByteArray() })
    }

    @Test
    fun theSweepDeletesASupersededCopyNothingHolds() = runBlocking {
        store.ensure(file)
        fs.open += plain
        serving = NEW
        store.download(file)

        store.clearInterruptedDownloads()
        assertTrue(fs.exists(plain), "still open, so the sweep leaves it")

        fs.open.clear()
        store.clearInterruptedDownloads()

        assertEquals(listOf("C [ALT] (1).pdf"), namesIn(plain.parent!!))
        assertTrue(store.isReadable(file))
    }

    @Test
    fun aLaterUpdateReplacesTheNewestCopyOrLandsBesideItWhileThatIsOpen() = runBlocking {
        store.ensure(file)
        fs.open += plain
        store.download(file)
        fs.open.clear()
        fs.open += second
        serving = NEW

        store.download(file)
        assertEquals(third, store.pathOf(file))
        assertFalse(fs.exists(plain), "nothing held the oldest copy")
        assertTrue(fs.exists(second), "still open")

        fs.open.clear()
        serving = OLD
        store.download(file)

        assertEquals(listOf("C [ALT] (2).pdf"), namesIn(plain.parent!!))
        assertContentEquals(OLD, fs.read(third) { readByteArray() })
    }

    @Test
    fun anOlderCopyStaysWhileTheNewestIsNotReadable() = runBlocking {
        store.ensure(file)
        fs.open += plain
        store.download(file)
        fs.write(second) { writeUtf8("<html>Not found</html>") }
        fs.open.clear()

        store.clearInterruptedDownloads()

        assertTrue(fs.exists(plain), "never the only readable copy")
    }

    @Test
    fun deletingASheetDeletesEveryCopyOrStopsAtAnOpenOneLeavingTheNewest() = runBlocking {
        store.ensure(file)
        fs.open += plain
        store.download(file)

        assertFailsWith<IOException> { store.delete(file) }
        assertTrue(fs.exists(second), "the newer copy is not deleted before the older one")

        fs.open.clear()
        store.delete(file)

        assertEquals(emptyList(), namesIn(plain.parent!!))
        assertEquals(plain, store.pathOf(file))
    }

    @Test
    fun aMoveThatFailsWithNoCopyInTheWayFailsTheDownload() = runBlocking {
        fs.movesFail = true

        assertFailsWith<IOException> { store.download(file) }

        assertEquals(emptyList(), namesIn(plain.parent!!))
    }

    @Test
    fun aVersionedCopysPathIsReadBackOnlyWhenItNamesOne() {
        val directory = plain.parent!!
        assertEquals(file, store.fileAt(directory / "C [ALT] (12).pdf"))
        assertNull(store.fileAt(directory / "C [ALT] (0).pdf"))
        assertNull(store.fileAt(directory / "C [ALT] (01).pdf"))
        assertNull(store.fileAt(directory / "C [ALT] (1).pdf.x${VerifiedSheetFileStore.TEMP_SUFFIX}"))
    }

    private fun namesIn(directory: Path) = fs.listOrNull(directory).orEmpty().map { it.name }.sorted()

    /**
     * Refuses, as Windows does, to move a file onto or from a path in [open] or to delete one; and
     * every move while [movesFail].
     */
    class OpenFilesFileSystem(delegate: FileSystem) : ForwardingFileSystem(delegate) {
        val open: MutableSet<Path> = mutableSetOf()
        var movesFail = false

        override fun atomicMove(source: Path, target: Path) {
            if (movesFail || source in open || target in open) throw IOException("$target is in use.")
            super.atomicMove(source, target)
        }

        override fun delete(path: Path, mustExist: Boolean) {
            if (path in open) throw IOException("$path is in use.")
            super.delete(path, mustExist)
        }
    }

    private companion object {
        val OLD = pdf("old")
        val NEW = pdf("new")

        fun pdf(body: String) = listOf("%PDF-1.4", body, "%%EOF")
            .joinToString(separator = "\n", postfix = "\n")
            .encodeToByteArray()
    }
}

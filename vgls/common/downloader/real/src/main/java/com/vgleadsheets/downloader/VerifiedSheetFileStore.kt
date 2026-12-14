package com.vgleadsheets.downloader

import com.vgleadsheets.downloader.FileUtils.fileReference
import com.vgleadsheets.repository.Turns
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import okio.FileSystem
import okio.IOException
import okio.Path
import okio.buffer
import okio.use
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * The [SheetFileStore] over the app's storage directory, safe for several callers at once.
 *
 * A download streams into a temporary file of its own (`<target>.<unique>`[TEMP_SUFFIX]) beside the
 * target, so the final move stays on one filesystem. The temporary file is checked to be a whole PDF
 * (see [isReadable]) and then atomically moved over the target. Anything that stops it first (an
 * error, an unreadable response, cancellation) deletes the temporary file and leaves the target as
 * it was. Downloads, ensures and deletes of one target take turns, so a Sheet is never fetched twice
 * at once. The turns take no lock: which targets are busy is state only [confined] touches, kept only
 * while a target is busy.
 *
 * A catalog refresh can delete a Song's files while they are read ([deleteAll]), so reading a file
 * that disappears counts as "not readable", never as an error.
 *
 * @param confined keeps the turns, one coroutine at a time (`limitedParallelism(1)`).
 */
class VerifiedSheetFileStore(
    private val fileSystem: FileSystem,
    private val storageDirectoryProvider: StorageDirectoryProvider,
    private val fetcher: SheetFetcher,
    confined: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1),
) : SheetFileStore {
    private val turns = Turns<Path>(confined)

    /** The temporary files of downloads running now, so [clearInterruptedDownloads] leaves them. */
    private val activeTemporaryFiles: MutableSet<Path> = ConcurrentHashMap.newKeySet()

    override fun pathOf(file: SheetFile): Path = fileReference(
        storageDirectoryProvider.getStorageDirectory(),
        file.fileName,
        file.partApiId,
        file.isAlternate,
    )

    /** Read back from the path's Song directory and file name; null unless [pathOf] gives [path] back. */
    override fun fileAt(path: Path): SheetFile? {
        val songDirectory = path.parent?.takeIf { it.parent == storageDirectoryProvider.getStorageDirectory() / PDFS }
        val part = path.name.removeSuffix(PDF_EXTENSION).removeSuffix(true.altSuffix())
        val isAlternate = path.name.removeSuffix(PDF_EXTENSION).endsWith(true.altSuffix())
        return songDirectory?.let { SheetFile(it.name, part, isAlternate) }?.takeIf { pathOf(it) == path }
    }

    @Suppress("SwallowedException") // a directory that vanished or can't be read lists nothing
    override fun storedFiles(): List<SheetFile> = try {
        val pdfs = storageDirectoryProvider.getStorageDirectory() / PDFS
        fileSystem.listOrNull(pdfs).orEmpty().flatMap { fileSystem.listOrNull(it).orEmpty() }.mapNotNull(::fileAt)
    } catch (e: IOException) {
        emptyList()
    }

    /**
     * Whether the Sheet is on disk as a whole PDF: it starts with `%PDF-` and has `%%EOF` within its
     * last [TAIL_BYTES] bytes, which a file cut short by an interrupted write does not.
     */
    override fun isReadable(file: SheetFile) = isReadablePdf(pathOf(file))

    override suspend fun ensure(file: SheetFile): Boolean = turns.take(pathOf(file)) {
        if (isReadable(file)) {
            false
        } else {
            downloadInTurn(file)
            true
        }
    }

    override suspend fun download(file: SheetFile) = turns.take(pathOf(file)) { downloadInTurn(file) }

    override suspend fun delete(file: SheetFile) = turns.take(pathOf(file)) {
        fileSystem.delete(pathOf(file), mustExist = false)
    }

    override suspend fun deleteIf(file: SheetFile, unwanted: suspend () -> Boolean) =
        turns.take(pathOf(file)) { deleteInTurn(file, unwanted) }

    override suspend fun deleteIfIdle(file: SheetFile, unwanted: suspend () -> Boolean): Boolean =
        turns.takeIfFree(pathOf(file)) { deleteInTurn(file, unwanted) } ?: false

    /** How many targets a download or delete holds or waits for now. */
    internal suspend fun busyTargets(): Int = turns.busyKeys()

    private suspend fun deleteInTurn(file: SheetFile, unwanted: suspend () -> Boolean): Boolean =
        unwanted().also { if (it) fileSystem.delete(pathOf(file), mustExist = false) }

    override fun deleteAll(fileName: String) {
        val songDirectory = storageDirectoryProvider.getStorageDirectory() / PDFS / fileName
        fileSystem.deleteRecursively(songDirectory, mustExist = false)
    }

    /**
     * Removes temporary files left by downloads that stopped without cleaning up (the process died).
     * Leaves alone the files of downloads still running, everything that is not a regular file, and
     * any entry that changes underneath it.
     */
    override fun clearInterruptedDownloads() {
        sweep(storageDirectoryProvider.getStorageDirectory() / PDFS)
    }

    @Suppress("TooGenericExceptionCaught") // rethrown: the temporary file goes whatever stopped the download
    private suspend fun downloadInTurn(file: SheetFile) {
        val target = pathOf(file)
        val directory = checkNotNull(target.parent) { "A store path always has a Song directory." }
        fileSystem.createDirectories(directory)
        val partial = directory / "${target.name}.${UUID.randomUUID()}$TEMP_SUFFIX"
        activeTemporaryFiles += partial
        try {
            fileSystem.sink(partial).buffer().use { sink -> fetcher.fetch(file, sink) }
            if (!isReadablePdf(partial)) {
                throw UnreadableSheetException("The download of $file is not a readable PDF.")
            }
            fileSystem.atomicMove(partial, target)
        } catch (e: Throwable) {
            fileSystem.delete(partial, mustExist = false)
            throw e
        } finally {
            activeTemporaryFiles -= partial
        }
    }

    @Suppress("SwallowedException") // a path that vanished or can't be read is simply skipped
    private fun sweep(directory: Path) {
        val entries = try {
            fileSystem.listOrNull(directory)
        } catch (e: IOException) {
            null
        }
        entries.orEmpty().forEach { entry ->
            try {
                val metadata = fileSystem.metadataOrNull(entry)
                when {
                    metadata == null -> Unit
                    metadata.isDirectory -> sweep(entry)
                    metadata.isRegularFile && isAbandoned(entry) -> fileSystem.delete(entry, mustExist = false)
                }
            } catch (e: IOException) {
                // Changed underneath the sweep (deleted, replaced); the next sweep looks again.
            }
        }
    }

    private fun isAbandoned(path: Path) = path.name.endsWith(TEMP_SUFFIX) && path !in activeTemporaryFiles

    @Suppress("SwallowedException") // a file deleted while it is read is not readable
    private fun isReadablePdf(path: Path): Boolean = try {
        val size = fileSystem.metadataOrNull(path)?.size ?: 0L
        size >= PDF_MAGIC.size + PDF_END.size && hasPdfEnds(path, size)
    } catch (e: IOException) {
        false
    }

    private fun hasPdfEnds(path: Path, size: Long): Boolean = fileSystem.source(path).buffer().use { source ->
        val head = source.readByteArray(PDF_MAGIC.size.toLong())
        val tailLength = minOf(TAIL_BYTES, size - PDF_MAGIC.size)
        source.skip(size - PDF_MAGIC.size - tailLength)
        val tail = source.readByteArray(tailLength)
        head.contentEquals(PDF_MAGIC) && tail.contains(PDF_END)
    }

    private fun ByteArray.contains(needle: ByteArray): Boolean =
        (0..size - needle.size).any { start -> needle.indices.all { this[start + it] == needle[it] } }

    companion object {
        /** The suffix of a download that has not been checked and moved into place yet. */
        const val TEMP_SUFFIX = ".download"

        /** How far from the end of a PDF its `%%EOF` marker may be (trailing whitespace, padding). */
        const val TAIL_BYTES = 1024L

        private const val PDFS = "pdfs"
        private const val PDF_EXTENSION = ".pdf"
        private val PDF_MAGIC = "%PDF-".encodeToByteArray()
        private val PDF_END = "%%EOF".encodeToByteArray()
    }
}

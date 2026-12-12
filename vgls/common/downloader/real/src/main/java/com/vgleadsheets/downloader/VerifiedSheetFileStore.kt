package com.vgleadsheets.downloader

import com.vgleadsheets.downloader.FileUtils.fileReference
import okio.FileSystem
import okio.Path
import okio.buffer
import okio.use

/**
 * The [SheetFileStore] over the app's storage directory. A download streams into
 * `<target>`[TEMP_SUFFIX], beside the target so the final move stays on one filesystem; the
 * temporary file is checked to be a non-empty PDF (it starts with `%PDF-`) and then atomically moved
 * over the target. Anything that stops it first (an error, an unreadable response, cancellation)
 * deletes the temporary file and leaves the target as it was.
 */
class VerifiedSheetFileStore(
    private val fileSystem: FileSystem,
    private val storageDirectoryProvider: StorageDirectoryProvider,
    private val fetcher: SheetFetcher,
) : SheetFileStore {
    override fun pathOf(file: SheetFile): Path = fileReference(
        storageDirectoryProvider.getStorageDirectory(),
        file.fileName,
        file.partApiId,
        file.isAlternate,
    )

    override fun isReadable(file: SheetFile) = isReadablePdf(pathOf(file))

    override suspend fun ensure(file: SheetFile): Boolean {
        if (isReadable(file)) return false
        download(file)
        return true
    }

    @Suppress("TooGenericExceptionCaught") // rethrown: the temporary file goes whatever stopped the download
    override suspend fun download(file: SheetFile) {
        val target = pathOf(file)
        val directory = checkNotNull(target.parent) { "A store path always has a Song directory." }
        fileSystem.createDirectories(directory)
        val partial = directory / "${target.name}$TEMP_SUFFIX"
        try {
            fileSystem.sink(partial).buffer().use { sink -> fetcher.fetch(file, sink) }
            if (!isReadablePdf(partial)) {
                throw UnreadableSheetException("The download of $file is not a readable PDF.")
            }
            fileSystem.atomicMove(partial, target)
        } catch (e: Throwable) {
            fileSystem.delete(partial, mustExist = false)
            throw e
        }
    }

    override fun clearInterruptedDownloads() {
        val pdfs = storageDirectoryProvider.getStorageDirectory() / PDFS
        if (!fileSystem.exists(pdfs)) return
        fileSystem.listRecursively(pdfs)
            .filter { it.name.endsWith(TEMP_SUFFIX) }
            .toList()
            .forEach { fileSystem.delete(it, mustExist = false) }
    }

    private fun isReadablePdf(path: Path): Boolean {
        val size = fileSystem.metadataOrNull(path)?.size ?: 0L
        return size >= PDF_MAGIC.size && head(path).contentEquals(PDF_MAGIC)
    }

    private fun head(path: Path): ByteArray =
        fileSystem.source(path).buffer().use { it.readByteArray(PDF_MAGIC.size.toLong()) }

    companion object {
        /** The suffix of a download that has not been checked and moved into place yet. */
        const val TEMP_SUFFIX = ".download"

        private const val PDFS = "pdfs"
        private val PDF_MAGIC = "%PDF-".encodeToByteArray()
    }
}

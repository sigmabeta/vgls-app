package com.vgleadsheets.downloader

import com.vgleadsheets.downloader.FileUtils.fileReference
import com.vgleadsheets.urlinfo.requirePartId
import net.sigmabeta.sage.pdf.PdfConfigById
import com.vgleadsheets.repository.SongRepository
import com.vgleadsheets.urlinfo.UrlInfoProvider
import kotlinx.coroutines.flow.first
import dev.zacsweers.metro.Inject

@Inject
class FakeSheetDownloader(
    private val storageDirectoryProvider: StorageDirectoryProvider,
    private val urlInfoProvider: UrlInfoProvider,
    private val songRepository: SongRepository,
) : SheetDownloader {
    override suspend fun getSheet(config: PdfConfigById): SheetFileResult {
        val song = songRepository.getSong(config.documentId).first()

        val fileName = song.filename
        val partApiId = urlInfoProvider.urlInfoFlow.value.requirePartId()
        val actualPartApiId = song.sheetPartApiId(partApiId)

        val isAlternate = config.isAltSelected

        val targetFile = fileReference(
            storageDirectoryProvider.getStorageDirectory(),
            fileName,
            actualPartApiId,
            isAlternate
        )

        return SheetFileResult(
            targetFile,
            SheetSourceType.DISK
        )
    }

}

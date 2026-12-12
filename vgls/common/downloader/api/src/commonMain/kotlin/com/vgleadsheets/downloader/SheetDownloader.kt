package com.vgleadsheets.downloader

import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.pdf.PdfFile
import net.sigmabeta.sage.pdf.PdfFileSource

/**
 * Finds sheet PDFs for the viewer. As a [PdfFileSource] it is what SAGE's image fetcher reads pages
 * from; [getSheet] picks the part (and its Part C fallback) and finds a readable copy, downloading
 * one when there is none.
 */
interface SheetDownloader : PdfFileSource {
    suspend fun getSheet(config: PdfConfigById): SheetFileResult

    override suspend fun getPdf(config: PdfConfigById): PdfFile {
        val sheet = getSheet(config)
        return PdfFile(sheet.path, fromNetwork = sheet.sourceType == SheetSourceType.NETWORK)
    }

}

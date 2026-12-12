package com.vgleadsheets.downloader

import com.vgleadsheets.network.SheetDownloadApi
import io.ktor.client.statement.readRawBytes
import io.ktor.http.isSuccess
import net.sigmabeta.sage.connectivity.HttpException
import okio.BufferedSink

/** Fetches a Sheet's bytes from the VGLS PDF server, the way [RealSheetDownloader] does. */
class NetworkSheetFetcher(
    private val sheetDownloadApi: SheetDownloadApi,
) : SheetFetcher {
    override suspend fun fetch(file: SheetFile, sink: BufferedSink) {
        val suffixedFileName = "${file.fileName}${file.isAlternate.altSuffix()}.pdf"
        val response = sheetDownloadApi.downloadFile(suffixedFileName, file.partApiId)
        if (!response.status.isSuccess()) {
            throw HttpException(
                response.status.value,
                "Response \"${response.status.value} - ${response.status.description}\" " +
                    "received for filename $suffixedFileName",
            )
        }
        sink.write(response.readRawBytes())
    }
}

package com.vgleadsheets.downloader

import com.vgleadsheets.repository.SheetRetention
import com.vgleadsheets.repository.SongRepository
import com.vgleadsheets.urlinfo.UrlInfoProvider
import com.vgleadsheets.urlinfo.requirePartId
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import net.sigmabeta.sage.connectivity.NetworkStatusProvider
import net.sigmabeta.sage.connectivity.NetworkUnavailableException
import net.sigmabeta.sage.connectivity.allowsApiRequests
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.pdf.PdfConfigById

/**
 * The viewer's Sheets, for the Song and alternate in the config and the selected part: the current
 * file when it is readable, else the last readable copy kept for an offline Song, else a download
 * through the verified store (which never leaves a cut-short file in place). See [SheetRetention.open].
 */
@Inject
class RealSheetDownloader(
    private val urlInfoProvider: UrlInfoProvider,
    private val songRepository: SongRepository,
    private val sheetRetention: SheetRetention,
    private val hatchet: Hatchet,
    private val networkStatusProvider: NetworkStatusProvider,
) : SheetDownloader {
    override suspend fun getSheet(config: PdfConfigById): SheetFileResult {
        val song = songRepository
            .getSong(config.documentId)
            .catch { throw IllegalArgumentException("No song found with id ${config.documentId}.") }
            .first()

        val partApiId = song.sheetPartApiId(urlInfoProvider.urlInfoFlow.value.requirePartId())
        val file = SheetFile(song.filename, partApiId, config.isAltSelected)

        return sheetRetention.open(song.id, file) {
            val status = networkStatusProvider.status.value
            if (!status.allowsApiRequests) {
                throw NetworkUnavailableException(
                    status,
                    "Cannot download PDF for $config: VGLS network unavailable ($status)"
                )
            }
            hatchet.v("Download request for $config")
        }
    }
}

package com.vgleadsheets.pdf

import com.vgleadsheets.model.RetainedSheet
import com.vgleadsheets.urlinfo.UrlInfo
import com.vgleadsheets.urlinfo.UrlInfoProvider
import com.vgleadsheets.urlinfo.requirePartId
import net.sigmabeta.sage.pdf.PdfCacheKeyHook
import net.sigmabeta.sage.pdf.PdfConfigById

/**
 * Folds the selected part into SAGE's image cache key, so each part of a song gets its own cached
 * images. Keying before a part has been chosen in [urlInfo] fails.
 *
 * For a kept Song it also folds in which copy is served: [keptCopies] are the retention's records as
 * last read, without waiting, and the key names when the Song's newest copy was verified. A thumbnail
 * drawn from an older copy kept through a catalog refresh is cached under the catalog's new version;
 * once the update lands, its record changes, and so does the key, so the thumbnail is drawn again.
 */
class PartCacheKeyHook(
    private val keptCopies: () -> List<RetainedSheet> = { emptyList() },
    private val urlInfo: () -> UrlInfo,
) : PdfCacheKeyHook {
    constructor(urlInfoProvider: UrlInfoProvider, keptCopies: () -> List<RetainedSheet>) :
        this(keptCopies, { urlInfoProvider.urlInfoFlow.value })

    override fun extraKey(config: PdfConfigById): String {
        val part = urlInfo().requirePartId()
        val kept = keptCopies()
            .filter { it.songId == config.documentId && it.isAlternate == config.isAltSelected }
            .maxOfOrNull { it.verifiedAt }
        return if (kept == null) part else "$part-kept=$kept"
    }
}

package com.vgleadsheets.pdf

import com.vgleadsheets.downloader.SheetRetention
import kotlinx.coroutines.runBlocking
import net.sigmabeta.sage.pdf.PdfRenderFailureHandler
import net.sigmabeta.sage.logging.Hatchet
import okio.Path

/**
 * A PDF that fails to render may be a corrupt download: [SheetRetention.discardUnrenderable] deletes
 * it, so the next request downloads it again, unless that could lose the only readable copy of a kept
 * Sheet. A Page past the end of the document (a retained copy with fewer Pages than the catalog says)
 * only means there is no image of that Page.
 *
 * The renderer calls this on its decode thread and waits for it, so it blocks on the decision.
 */
class DeletingRenderFailureHandler(
    private val retention: SheetRetention,
    private val hatchet: Hatchet,
) : PdfRenderFailureHandler {
    @Suppress("TooGenericExceptionCaught") // a failed clean-up must not replace the render's own failure
    override fun onRenderFailed(file: Path, cause: Throwable) {
        try {
            if (runBlocking { retention.discardUnrenderable(file, cause) }) hatchet.w("Deleted unrenderable $file.")
        } catch (e: Exception) {
            hatchet.e("Couldn't decide whether to delete unrenderable $file: ${e.message}")
        }
    }
}

package com.vgleadsheets.ui.viewer

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntRect
import com.vgleadsheets.model.SheetColorMode
import com.vgleadsheets.ui.theme.contentColorFilter
import com.vgleadsheets.ui.theme.paperColor
import net.sigmabeta.sage.pdf.DocumentRegionDecoder
import net.sigmabeta.sage.pdf.DocumentRegionDecoderSource
import net.sigmabeta.sage.pdf.PdfConfigById

/**
 * Lays each of [inner]'s tiles on the sheet's paper, in [mode]'s colours. SAGE's decoders leave the
 * paper transparent, and the page strip draws tiles as they come, so this is where a Sheet gets its
 * paper colour and its ink is recoloured (white on black for dark sheets).
 */
internal class PaperDecoder(
    private val inner: DocumentRegionDecoder,
    private val mode: SheetColorMode,
) : DocumentRegionDecoder by inner {
    override suspend fun decodeRegion(region: IntRect, sampleSize: Int): ImageBitmap {
        val ink = inner.decodeRegion(region, sampleSize)
        val tile = ImageBitmap(ink.width, ink.height)
        Canvas(tile).apply {
            drawRect(
                Rect(0f, 0f, ink.width.toFloat(), ink.height.toFloat()),
                Paint().apply { color = mode.paperColor },
            )
            drawImageRect(
                image = ink,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(ink.width, ink.height),
                paint = Paint().apply { colorFilter = mode.contentColorFilter },
            )
        }
        return tile
    }
}

/**
 * Opens Sheets through [inner] and lays each on the sheet's paper in [mode]'s colours, as
 * [PaperDecoder] does: the source a strip that opens its own Sheets draws from. A Sheet that opens
 * with no Pages has nothing to show, so it fails to open, as a broken file would.
 */
internal class PaperSource(
    private val inner: DocumentRegionDecoderSource,
    private val mode: SheetColorMode,
) : DocumentRegionDecoderSource {
    override suspend fun open(config: PdfConfigById): DocumentRegionDecoder {
        val opened = inner.open(config)
        if (opened.pageCount < 1) {
            opened.close()
            throw IllegalStateException("The Sheet has no Pages.")
        }
        return PaperDecoder(opened, mode)
    }
}

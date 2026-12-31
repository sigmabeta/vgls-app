package com.vgleadsheets.composables.subs

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.transformations
import com.vgleadsheets.trace.TraceSections
import net.sigmabeta.sage.images.SourceInfo
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.composables.subs.ErrorImage
import net.sigmabeta.sage.ui.composables.subs.PlaceHolderImage
import net.sigmabeta.sage.ui.composables.subs.TraceSection
import net.sigmabeta.sage.ui.composables.utils.ImageSize
import net.sigmabeta.sage.ui.paper.LocalPagePaper
import net.sigmabeta.sage.ui.paper.PagePaperTransformation
import net.sigmabeta.sage.ui.paper.paperColor
import kotlin.math.roundToInt

/** Draws a [PdfConfigById] source as a paper-coloured, thumbnail-sized page. */
@Composable
fun PdfThumbnail(
    sourceInfo: SourceInfo,
    imagePlaceholder: Icon,
    contentDescription: String?,
    modifier: Modifier,
) {
    ReportFirstContent()
    TraceSection(TraceSections.PDF_THUMBNAIL) {
        PdfThumbnailContent(sourceInfo, imagePlaceholder, contentDescription, modifier)
    }
}

@Composable
private fun PdfThumbnailContent(
    sourceInfo: SourceInfo,
    imagePlaceholder: Icon,
    contentDescription: String?,
    modifier: Modifier,
) {
    val info = sourceInfo.info as PdfConfigById
    val thumbnailPx = with(LocalDensity.current) { ImageSize.THUMBNAIL.size.toPx().roundToInt() }
    val sizedInfo = remember(info, thumbnailPx) {
        info.copy(maxWidth = thumbnailPx, maxHeight = thumbnailPx)
    }
    val paper = LocalPagePaper.current
    val paperModifier = modifier.background(paper.paperColor)

    val asyncPainter = rememberAsyncImagePainter(
        model = ImageRequest.Builder(LocalPlatformContext.current)
            .data(sizedInfo)
            .transformations(PagePaperTransformation(paper))
            .build()
    )
    val state by asyncPainter.state.collectAsState()

    Box(modifier = paperModifier) {
        Crossfade(
            targetState = state,
            label = "Image Crossfade",
            modifier = Modifier.align(Alignment.Center),
        ) { loadingState ->
            when (loadingState) {
                is AsyncImagePainter.State.Success -> Image(
                    painter = asyncPainter,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.None,
                    modifier = Modifier.align(Alignment.Center),
                )

                is AsyncImagePainter.State.Error -> ErrorImage(
                    imagePlaceholder,
                    contentDescription,
                    paperModifier,
                )

                else -> PlaceHolderImage(imagePlaceholder, paperModifier)
            }
        }
    }
}

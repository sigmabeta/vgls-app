package com.vgleadsheets.composables

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.vgleadsheets.composables.subs.CrossfadeSheet
import com.vgleadsheets.images.LoadingIndicatorConfig
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.components.SheetPageListModel
import net.sigmabeta.sage.ui.composables.text

@Composable
fun SheetPageItem(
    model: SheetPageListModel,
    actionSink: ActionSink,
    showDebug: Boolean,
    modifier: Modifier,
    padding: PaddingValues,
) {
    val contentDescription = VglsStringId.ACCY_CDESC_VIEWER_PAGE.text(
        VglsStringId.ACCY_CDESC_VIEWER_SHEET.text(model.title, model.gameName),
        (model.pageNumber + 1).toString(),
    )

    CrossfadeSheet(
        pdfConfigById = model.pdfConfigById,
        contentDescription = contentDescription,
        loadingIndicatorConfig = LoadingIndicatorConfig(
            model.title,
            model.gameName,
            model.composers,
            model.pageNumber,
            model.pdfConfigById.pdfSize,
        ),
        sheetId = model.dataId,
        showDebug = showDebug,
        modifier = modifier
            .padding(padding),
    )
}

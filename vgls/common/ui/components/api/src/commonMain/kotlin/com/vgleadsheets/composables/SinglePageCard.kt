package com.vgleadsheets.composables

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.components.SinglePageListModel

@Composable
@Suppress("MagicNumber")
fun SinglePageCard(
    model: SinglePageListModel,
    actionSink: ActionSink,
    showDebug: Boolean,
    modifier: Modifier,
    padding: PaddingValues,
) {
    Box(
        modifier = modifier
            .padding(padding)
            .fillMaxWidth()
    ) {
        SheetPageCard(
            model = model.sheetPageCardModel.sheetPageModel,
            actionSink = actionSink,
            showDebug = showDebug,
            modifier = Modifier.align(Alignment.Center),
            padding = PaddingValues()
        )
    }
}

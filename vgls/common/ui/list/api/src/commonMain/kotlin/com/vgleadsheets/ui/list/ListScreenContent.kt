package com.vgleadsheets.ui.list

import com.vgleadsheets.composables.Dimensions

import com.vgleadsheets.composables.DeviceBackHandler
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import net.sigmabeta.sage.ui.composables.Content
import com.vgleadsheets.viewmodel.list.VglsListViewModel
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.ui.voyager.ScreenLifecycleEffect
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.list.ListStateActual
import net.sigmabeta.sage.list.WidthClass
import net.sigmabeta.sage.ui.composables.DismissibleListModel
import net.sigmabeta.sage.ui.composables.DraggableListModel
import net.sigmabeta.sage.ui.list.AdaptiveListScreen
import net.sigmabeta.sage.ui.list.ReorderableScreen
import net.sigmabeta.sage.ui.perf.DURATION_THRESHOLD_ERROR_SCREEN_DEVICE
import net.sigmabeta.sage.ui.perf.DURATION_THRESHOLD_WARNING_SCREEN_DEVICE
import net.sigmabeta.sage.ui.perf.WithMeasurementScreen

/**
 * Renders a [VglsListViewModel]'s [VglsListViewModel.uiStateActual] as a list or grid
 * (by column count, via [AdaptiveListScreen]), wiring Resume/Pause/DeviceBack. Shared by every
 * per-feature nav entry — the replacement for the old generic `listScreenEntry` that resolved a
 * single `ListViewModel` shell per destination via `BrainProvider`.
 */
@Composable
fun ListScreenContent(
    viewModel: VglsListViewModel<*>,
    screenName: String,
    displayWidthClass: WidthClass,
    globalModifier: Modifier,
) {
    WithMeasurementScreen(
        screenName,
        DURATION_THRESHOLD_WARNING_SCREEN_DEVICE,
        DURATION_THRESHOLD_ERROR_SCREEN_DEVICE,
    ) {
        ScreenLifecycleEffect(viewModel)

        DeviceBackHandler(true) { viewModel.sendAction(SageAction.DeviceBack) }

        val state by viewModel.uiStateActual.collectAsStateWithLifecycle()
        val showDebug by viewModel.showDebug.collectAsStateWithLifecycle()

        ListScreenLayout(
            state = state,
            actionSink = viewModel,
            showDebug = showDebug,
            widthClass = displayWidthClass,
            modifier = globalModifier,
        )
    }
}

/**
 * Renders [state] as a grid or list for [widthClass], using VGLS's side margin and row content
 * unless [itemContent] says otherwise. A list whose rows carry a drag or swipe wrapper
 * ([DraggableListModel]/[DismissibleListModel]) goes through SAGE's
 * [ReorderableScreen] instead, so those rows can be reordered in place and swiped away; there
 * [itemContent] still renders each unwrapped row, inside the drag handle and swipe wrappers.
 */
@Composable
internal fun ListScreenLayout(
    state: ListStateActual,
    actionSink: ActionSink,
    showDebug: Boolean,
    widthClass: WidthClass,
    modifier: Modifier,
    itemContent: @Composable (ListModel, ActionSink, Boolean, Modifier, PaddingValues) -> Unit = VglsItemContent,
) {
    val reorderable = state.listItems.any { it is DraggableListModel || it is DismissibleListModel }
    if (reorderable) {
        val reorderableContent = remember(itemContent) { reorderableItemContent(itemContent) }
        ReorderableScreen(
            state = state,
            actionSink = actionSink,
            showDebug = showDebug,
            sideMargin = Dimensions.marginSide,
            modifier = modifier,
            itemContent = reorderableContent,
        )
    } else {
        AdaptiveListScreen(
            state = state,
            actionSink = actionSink,
            showDebug = showDebug,
            widthClass = widthClass,
            sideMargin = Dimensions.marginSide,
            modifier = modifier,
            itemContent = itemContent,
        )
    }
}

private val VglsItemContent: @Composable (ListModel, ActionSink, Boolean, Modifier, PaddingValues) -> Unit =
    { model, sink, debug, mod, pad -> model.Content(sink, debug, mod, pad) }

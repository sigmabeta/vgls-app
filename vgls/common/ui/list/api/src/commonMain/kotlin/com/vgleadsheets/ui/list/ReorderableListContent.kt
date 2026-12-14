package com.vgleadsheets.ui.list

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.ui.composables.DismissibleListModel
import net.sigmabeta.sage.ui.composables.DraggableListItem
import net.sigmabeta.sage.ui.composables.DraggableListModel
import net.sigmabeta.sage.ui.composables.SwipeToRemoveBox

/**
 * Builds the row renderer for [net.sigmabeta.sage.ui.list.ReorderableScreen] around [rowContent]:
 * a [DraggableListModel] gets SAGE's drag handle, and a [DismissibleListModel] is wrapped in the
 * right-to-left remove gesture. Peel the wrappers outside-in — swipe (dismiss) outermost, the drag
 * handle within — mirroring how they nest, then hand the unwrapped row to [rowContent], the same
 * renderer a plain list uses. Either wrapper is optional, so an unwrapped row renders plainly.
 */
internal fun reorderableItemContent(
    rowContent: @Composable (ListModel, ActionSink, Boolean, Modifier, PaddingValues) -> Unit,
): @Composable (
    model: ListModel,
    sink: ActionSink,
    debug: Boolean,
    isDragging: Boolean,
    dragHandle: Modifier,
    modifier: Modifier,
    padding: PaddingValues,
) -> Unit = { model, sink, debug, _, dragHandle, modifier, padding ->
    val dismissible = model as? DismissibleListModel
    val inner = dismissible?.content ?: model
    val row = @Composable {
        when (inner) {
            is DraggableListModel -> DraggableListItem(dragHandle = dragHandle, modifier = modifier) {
                rowContent(inner.content, sink, debug, Modifier, padding)
            }

            else -> rowContent(inner, sink, debug, modifier, padding)
        }
    }
    if (dismissible != null) {
        SwipeToRemoveBox(onRemove = { sink.sendAction(dismissible.dismissAction) }) { row() }
    } else {
        row()
    }
}

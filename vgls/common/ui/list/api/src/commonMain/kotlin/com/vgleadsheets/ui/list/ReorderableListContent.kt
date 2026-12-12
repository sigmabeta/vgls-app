package com.vgleadsheets.ui.list

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.ui.composables.Content
import net.sigmabeta.sage.ui.composables.DismissibleListModel
import net.sigmabeta.sage.ui.composables.DraggableListItem
import net.sigmabeta.sage.ui.composables.DraggableListModel
import net.sigmabeta.sage.ui.composables.SwipeToRemoveBox

/**
 * Renders rows for [net.sigmabeta.sage.ui.list.ReorderableScreen]: a [DraggableListModel] gets
 * SAGE's drag handle, and a [DismissibleListModel] is wrapped in the right-to-left remove gesture.
 * Peel the wrappers outside-in — swipe (dismiss) outermost, the drag handle within — mirroring how
 * they nest. Either wrapper is optional, so an unwrapped row renders plainly.
 */
internal val VglsReorderableItemContent:
    @Composable (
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
                    inner.content.Content(sink, debug, Modifier, padding)
                }

                else -> inner.Content(sink, debug, modifier, padding)
            }
        }
        if (dismissible != null) {
            SwipeToRemoveBox(onRemove = { sink.sendAction(dismissible.dismissAction) }) { row() }
        } else {
            row()
        }
    }

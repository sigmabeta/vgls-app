@file:OptIn(ExperimentalTestApi::class)

package com.vgleadsheets.uitest

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import kotlin.math.abs

/** Types [text] into the only inline text field on screen: the Setlist rename row. */
fun VglsUiTest.typeIntoRenameField(text: String) {
    scene.onNode(hasSetTextAction()).performTextInput(text)
    scene.waitForIdle()
}

/** Asserts that the inline rename field holds [text]. */
fun VglsUiTest.assertRenameFieldShows(text: String) {
    scene.onNode(hasSetTextAction()).assert(hasText(text))
}

/**
 * Waits until exactly [count] nodes display [text]. Content arrives off the Compose clock (the fake
 * catalogue, then database flows), so the count is polled rather than asserted at once.
 */
fun VglsUiTest.waitForDisplayedTimes(text: String, count: Int) {
    scene.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
        scene.onAllNodesWithText(text).fetchSemanticsNodes().size == count
    }
    scene.waitForIdle()
}

/**
 * Drags the Setlist entry row at [fromRow] (0-based among the entries, not counting the edit header)
 * down by [rows] rows (negative drags up), by its drag handle, with real touch input.
 */
fun VglsUiTest.dragSetlistEntry(fromRow: Int, rows: Int) {
    val handles = scene.onAllNodes(hasContentDescription(DRAG_HANDLE_DESCRIPTION))
    val handle = handles[fromRow]
    // Row pitch = distance between neighbouring handles (a handle is shorter than its row).
    val neighbour = handles[if (fromRow == 0) 1 else fromRow - 1]
    val rowPitch = abs(
        neighbour.fetchSemanticsNode().positionInRoot.y - handle.fetchSemanticsNode().positionInRoot.y,
    )
    handle.performTouchInput {
        down(center)
        // Move in steps so the reorderable list sees each row boundary crossed; overshoot half a row
        // so the dragged row's centre lands inside the target slot.
        val total = rowPitch * (rows + if (rows > 0) 0.5f else -0.5f)
        repeat(DRAG_STEPS) { moveBy(Offset(0f, total / DRAG_STEPS)) }
        up()
    }
    scene.waitForIdle()
}

/**
 * Swipes the Setlist entry row at [row] (0-based among the entries) right-to-left with real touch
 * input. It acts on the row's drag-handle node, starting the gesture in local coordinates to the
 * handle's left — on the row body — so it follows the row and is not taken for a handle drag.
 */
fun VglsUiTest.swipeSetlistEntryLeft(row: Int) {
    val handle = scene.onAllNodes(hasContentDescription(DRAG_HANDLE_DESCRIPTION))[row]
    // A list that fits on screen has nothing to scroll; the row is already in view then.
    try {
        handle.performScrollTo()
    } catch (_: AssertionError) {
    }
    handle.performTouchInput {
        down(Offset(-width * SWIPE_START_HANDLE_WIDTHS, centerY))
        repeat(DRAG_STEPS) { moveBy(Offset(-width * SWIPE_TRAVEL_HANDLE_WIDTHS / DRAG_STEPS, 0f)) }
        up()
    }
    scene.waitForIdle()
}

/** SAGE's [net.sigmabeta.sage.ui.composables.DraggableListItem] handle description. */
private const val DRAG_HANDLE_DESCRIPTION = "Drag to reorder"

private const val DRAG_STEPS = 10
private const val SWIPE_START_HANDLE_WIDTHS = 2f
private const val SWIPE_TRAVEL_HANDLE_WIDTHS = 8f

/** The harness's own load timeout, for waits on content that arrives off the Compose clock. */
private const val LOAD_TIMEOUT_MS = 10_000L

@file:OptIn(ExperimentalTestApi::class)

package com.vgleadsheets.uitest

import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onAllNodesWithText
import com.vgleadsheets.remaster.home.State

/**
 * Waits until Home's state is one [condition] holds for, and Home has drawn it. Home folds its sections'
 * reports in off the Compose clock, so this polls Home's ViewModel.
 */
fun VglsUiTest.awaitHomeShowing(what: String, condition: (State) -> Boolean) {
    try {
        ui.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            val home = homeViewModel ?: return@waitUntil false
            val state = home.state.value
            condition(state) && home.uiStateActual.value.listItems == state.toActual(graph.stringProvider).listItems
        }
    } catch (timeout: ComposeTimeoutException) {
        throw AssertionError("Timed out waiting for Home to show $what", timeout)
    }
    ui.waitForIdle()
}

/** Asserts that the section header reading [title] is on screen whole, not scrolled above the list's top. */
fun VglsUiTest.assertHomeSectionHeaderShownWhole(title: String) {
    val headers = ui.onAllNodesWithText(title)
    check(headers.fetchSemanticsNodes().isNotEmpty()) {
        "Home doesn't show the \"$title\" header: it is outside the list's viewport"
    }
    val header = headers[0]
    val whole = header.getUnclippedBoundsInRoot()
    val shown = header.getBoundsInRoot()
    check(whole == shown) { "Home shows only part of the \"$title\" header: $shown of $whole" }
}

/** The harness's own load timeout, for waits on content that arrives off the Compose clock. */
private const val LOAD_TIMEOUT_MS = 10_000L

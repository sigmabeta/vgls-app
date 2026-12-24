@file:OptIn(ExperimentalTestApi::class)

package com.vgleadsheets.uitest

import androidx.compose.ui.test.ComposeTimeoutException
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import com.vgleadsheets.model.Song
import com.vgleadsheets.nav.SystemUiVisibility
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.test.assertEquals

/** Waits until [song]'s 0-based [page] shows, without waiting for the app bars to hide. */
fun VglsUiTest.awaitViewerPageShown(song: Song, page: Int) {
    val description = pageDescription(song, page)
    try {
        ui.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            ui.onAllNodes(hasContentDescription(description)).fetchSemanticsNodes().isNotEmpty()
        }
    } catch (timeout: ComposeTimeoutException) {
        throw AssertionError("Timed out waiting until page ${page + 1} shows", timeout)
    }
}

/** Waits until the shell reports the app bars hidden. */
fun VglsUiTest.awaitChromeHidden() {
    try {
        ui.waitUntil(timeoutMillis = LOAD_TIMEOUT_MS) {
            navViewModel?.uiState?.value?.visibility == SystemUiVisibility.HIDDEN
        }
    } catch (timeout: ComposeTimeoutException) {
        val visibility = navViewModel?.uiState?.value?.visibility
        throw AssertionError("Timed out waiting until the app bars hide (visibility: $visibility)", timeout)
    }
}

/** Asserts that the shell's app bars are shown now. */
fun VglsUiTest.assertChromeShown() {
    assertEquals(
        SystemUiVisibility.VISIBLE,
        navViewModel?.uiState?.value?.visibility,
        "The app bars should be shown",
    )
}

/** Waits until [song] is recorded in the app's play history. */
fun VglsUiTest.awaitSongPlayRecorded(song: Song) = awaitSongPlayRecorded(song.id)

/** Waits until the Song with [songId] is recorded in the app's play history. */
fun VglsUiTest.awaitSongPlayRecorded(songId: Long) {
    try {
        ui.waitUntil(timeoutMillis = HISTORY_TIMEOUT_MS) {
            runBlocking { graph.songHistoryRepository.getRecentSongs().first() }
                .any { it.second.id == songId }
        }
    } catch (timeout: ComposeTimeoutException) {
        throw AssertionError("Timed out waiting until Song $songId is recorded in play history", timeout)
    }
}

/** The harness's own load timeout (`waitForContent`). */
private const val LOAD_TIMEOUT_MS = 10_000L

/** How long the viewer's 10 s play-history timer may take before the play is recorded. */
private const val HISTORY_TIMEOUT_MS = 20_000L

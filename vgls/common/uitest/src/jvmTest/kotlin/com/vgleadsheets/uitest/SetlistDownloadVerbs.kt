package com.vgleadsheets.uitest

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.room.execSQL
import androidx.room.useWriterConnection
import com.vgleadsheets.model.Song
import com.vgleadsheets.nav.Destination
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.sigmabeta.sage.appcomm.SageEvent

/*
 * The verbs of the Download Setlist specs: seeding Setlists, the network switch, and the fake PDF
 * server's downloads, which a spec can hold, let through and count.
 */

/** What the Setlist screen's offline section reads and offers. */
internal object SetlistDownloadText {
    const val DOWNLOAD = "Download Setlist"
    const val CANCEL = "Cancel download"
    const val RESUME = "Resume download"
    const val STOP = "Stop keeping offline"
    const val WAITING = "Waiting for connection"
    const val DOWNLOADED = "Downloaded"

    fun downloading(done: Int, of: Int) = "Downloading $done of $of"
    fun paused(done: Int, of: Int) = "Paused · $done of $of downloaded"
    fun incomplete(done: Int, of: Int) = "Downloaded $done of $of · some Sheets failed"
    fun unknownSkipped(count: Int) = if (count == 1) "1 unknown Song skipped" else "$count unknown Songs skipped"
}

/** Sheets a Song rewritten by [songsWithSevenSheets] has: every part but Vocals, no alternates. */
internal const val SHEETS_PER_SONG = 7

/**
 * [count] catalogue Songs with distinct files, rewritten to have no vocals and no alternate, so each
 * is kept offline with exactly [SHEETS_PER_SONG] Sheets.
 */
@OptIn(ExperimentalTestApi::class)
internal fun VglsUiTest.songsWithSevenSheets(count: Int): List<Song> {
    songWith { it.id > 0 }
    val picked = runBlocking { graph.songRepository.getAllSongs().first() }
        .filter { it.id > 0 }
        .distinctBy { it.filename }
        .take(count)
    check(picked.size == count) { "The fake catalogue has fewer than $count Songs." }
    val rewritten = picked.map { it.copy(hasVocals = false, lyricPageCount = 0, altPageCount = 0) }
    runBlocking {
        graph.songDataSource.remove(rewritten.map { it.id })
        graph.songDataSource.insert(rewritten)
    }
    ui.waitUntil(timeoutMillis = WAIT_MS) {
        runBlocking { rewritten.all { graph.songRepository.getSong(it.id).first().altPageCount == 0 } }
    }
    return rewritten
}

/** Saves a new Setlist ("Setlist N") with [songs] as its entries, in order, and returns its id. */
internal fun VglsUiTest.seedSetlist(vararg songs: Song): Long = runBlocking {
    val id = graph.setlistRepository.createSetlist { "Setlist $it" }
    songs.forEach { graph.setlistRepository.addEntry(id, it.id) }
    id
}

/** Appends [song] to the Setlist, as Add to Setlist does. */
internal fun VglsUiTest.appendToSetlist(setlistId: Long, song: Song) = runBlocking {
    graph.setlistRepository.addEntry(setlistId, song.id)
}

/** Reverses the Setlist's running order, as dragging its entries around would. */
internal fun VglsUiTest.reverseSetlist(setlistId: Long) = runBlocking {
    graph.userContentDatabase.useWriterConnection {
        it.execSQL("UPDATE setlist_entry SET position = -position - 1 WHERE setlistId = $setlistId")
    }
}

/** Opens the Setlist's screen by its route and waits for its offline section. */
@OptIn(ExperimentalTestApi::class)
internal fun VglsUiTest.openSetlist(setlistId: Long) {
    waitForContent("Home")
    ui.runOnUiThread {
        graph.eventDispatcher.sendEvent(
            SageEvent.NavigateTo(Destination.SETLIST_DETAIL.forId(setlistId), source = "uitest"),
        )
    }
    ui.waitUntil(timeoutMillis = WAIT_MS) {
        listOf(SetlistDownloadText.DOWNLOAD, SetlistDownloadText.STOP).any { label ->
            ui.onAllNodes(hasText(label), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }
}

/** Waits until exactly [count] nodes show [text]. */
@OptIn(ExperimentalTestApi::class)
internal fun VglsUiTest.awaitDisplayedTimes(text: String, count: Int) = ui.waitUntil(timeoutMillis = WAIT_MS) {
    ui.onAllNodes(hasText(text)).fetchSemanticsNodes().size == count
}

/** Switches the network off ([online] false) or back on. */
internal fun VglsUiTest.setOnline(online: Boolean) = graph.network.setOnline(online)

/** Makes Sheet downloads wait until the spec lets them through. */
internal fun VglsUiTest.holdDownloads() = graph.sheetServer.hold()

/** Lets [count] held downloads through, one at a time, waiting for each to be asked for. */
@OptIn(ExperimentalTestApi::class)
internal fun VglsUiTest.releaseDownloads(count: Int) = repeat(count) {
    awaitHeldDownload()
    graph.sheetServer.releaseOne()
}

/** Waits until a download is waiting on the server. */
@OptIn(ExperimentalTestApi::class)
internal fun VglsUiTest.awaitHeldDownload() = ui.waitUntil(timeoutMillis = WAIT_MS) {
    graph.sheetServer.heldCount > 0
}

/** Lets every held download through and stops holding them. */
internal fun VglsUiTest.releaseAllDownloads() = graph.sheetServer.releaseAll()

/** Makes Sheet downloads fail ([failing] true) or succeed again. */
internal fun VglsUiTest.failDownloads(failing: Boolean) = graph.sheetServer.fail(failing)

/** Waits until the server has served [count] Sheets, each one once. */
@OptIn(ExperimentalTestApi::class)
internal fun VglsUiTest.assertSheetsServed(count: Int) {
    ui.waitUntil(timeoutMillis = WAIT_MS) { graph.sheetServer.served.size >= count }
    assertServedExactly(count)
}

/** Gives the app time to download anything it wrongly would, then asserts [count] Sheets were served. */
@OptIn(ExperimentalTestApi::class)
internal fun VglsUiTest.assertSheetsStillServed(count: Int) {
    ui.waitForIdle()
    Thread.sleep(SETTLE_MS)
    ui.waitForIdle()
    assertServedExactly(count)
}

private fun VglsUiTest.assertServedExactly(count: Int) {
    val served = graph.sheetServer.served.toList()
    check(served.size == count) { "Expected $count Sheets served, but ${served.size} were: $served" }
    check(served.toSet().size == served.size) { "A Sheet was served twice: $served" }
}

private const val WAIT_MS = 10_000L
private const val SETTLE_MS = 1_000L

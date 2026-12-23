package com.vgleadsheets.uitest

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import com.vgleadsheets.downloader.offlineSheetFiles
import com.vgleadsheets.model.Song
import com.vgleadsheets.nav.Destination
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.sigmabeta.sage.appcomm.SageEvent

/*
 * The verbs of the Download Setlist specs: seeding Setlists, the network switch, and the fake PDF
 * server's downloads, which a spec can hold, let through and count.
 */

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

/** Reverses the Setlist's running order, as dragging its entries around in edit mode does. */
internal fun VglsUiTest.reverseSetlist(setlistId: Long) = runBlocking {
    val entries = graph.setlistRepository.getEntries(setlistId).first()
    graph.setlistRepository.reorderEntries(setlistId, entries.map { it.id }.reversed())
}

/** Removes the Setlist's entries, as edit mode's remove does. */
internal fun VglsUiTest.emptySetlist(setlistId: Long) = runBlocking {
    graph.setlistRepository.getEntries(setlistId).first().forEach {
        graph.setlistRepository.removeEntry(setlistId, it.id)
    }
}

/** Deletes the Setlist, as edit mode's Delete does. */
internal fun VglsUiTest.deleteSetlist(setlistId: Long) = runBlocking { graph.setlistRepository.delete(setlistId) }

/**
 * A catalogue Song as the fake API serves it, so a catalog refresh leaves it alone, unless the spec
 * changes its row ([driftFromCatalog]).
 */
internal fun VglsUiTest.catalogSong(): Song {
    songWith { it.id > 0 }
    return runBlocking { graph.songRepository.getAllSongs().first() }.first { it.id > 0 }
}

/** Rewrites the Song's row so it differs from the catalog; the next refresh puts it back and outdates its Sheets. */
internal fun VglsUiTest.driftFromCatalog(song: Song) = runBlocking {
    graph.songDataSource.remove(listOf(song.id))
    graph.songDataSource.insert(listOf(song.copy(pageCount = song.pageCount + 1)))
}

/** Runs a catalog refresh to the end, as the app's update does. */
internal fun VglsUiTest.refreshCatalog() = runBlocking {
    check(graph.dbUpdater.refresh().first()) { "The catalog refresh did not complete." }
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

/**
 * Opens the Setlists index by its route and waits for it.
 *
 * Goes straight to the route; [openSetlistsFromBrowse] goes through the UI as a user does.
 */
@OptIn(ExperimentalTestApi::class)
internal fun VglsUiTest.openSetlists() {
    waitForContent("Home")
    ui.runOnUiThread {
        graph.eventDispatcher.sendEvent(SageEvent.NavigateTo(Destination.SETLISTS.noArgs(), source = "uitest"))
    }
    waitForContent("New Setlist")
}

/** Puts every Sheet of [song] in the store, as an Offline mark would have downloaded them. */
internal fun VglsUiTest.putSheetsOnDevice(song: Song) = runBlocking {
    for (file in song.offlineSheetFiles()) {
        graph.sheetFileStore.download(file)
    }
}

/** Removes the Setlist's entry for [song], as edit mode's remove does. */
internal fun VglsUiTest.removeEntryFor(setlistId: Long, song: Song) = runBlocking {
    val entry = graph.setlistRepository.getEntries(setlistId).first().first { it.songId == song.id }
    graph.setlistRepository.removeEntry(setlistId, entry.id)
}

/** Waits until exactly [count] nodes show [text]. */
@OptIn(ExperimentalTestApi::class)
internal fun VglsUiTest.awaitDisplayedTimes(text: String, count: Int) = ui.waitUntil(timeoutMillis = WAIT_MS) {
    ui.onAllNodes(hasText(text)).fetchSemanticsNodes().size == count
}

/** Waits until every Sheet kept of [song] is its current version: none is an outdated copy. */
@OptIn(ExperimentalTestApi::class)
internal fun VglsUiTest.awaitSheetsCurrent(song: Song) = ui.waitUntil(timeoutMillis = WAIT_MS) {
    val records = runBlocking { graph.sheetRetention.retained.first() }.filter { it.songId == song.id }
    records.isNotEmpty() && records.none { it.outdated }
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

/** Waits until the server has served [count] Sheets in all, a Sheet fetched again counting again. */
@OptIn(ExperimentalTestApi::class)
internal fun VglsUiTest.assertSheetsServedInAll(count: Int) {
    ui.waitUntil(timeoutMillis = WAIT_MS) { graph.sheetServer.served.size >= count }
    val served = graph.sheetServer.served.size
    check(served == count) { "Expected $count Sheets served in all, but $served were." }
}

/** Asserts [count] Sheets were served, each once, as of now; pair it with [awaitUpkeepSettled]. */
internal fun VglsUiTest.assertSheetsServedNow(count: Int) = assertServedExactly(count)

/** Asserts the server was asked for exactly [count] Sheets, including any held, failed or cut off. */
internal fun VglsUiTest.assertSheetsRequested(count: Int) {
    val requested = graph.sheetServer.requested
    check(requested == count) { "Expected $count Sheet requests, but there were $requested." }
}

/** The number of the upkeep's last settled pass, to wait for the next one with [awaitUpkeepSettled]. */
internal fun VglsUiTest.upkeepPasses(): Int = graph.setlistUpkeep.lastRun.value?.number ?: 0

/**
 * Waits until the upkeep has finished a settled pass after pass [after] (no retry pending) in which
 * downloads were [allowed] and the un-paused kept Setlists wanted [wanted] Sheets: by then it has
 * downloaded all it is going to.
 */
@OptIn(ExperimentalTestApi::class)
internal fun VglsUiTest.awaitUpkeepSettled(after: Int, allowed: Boolean, wanted: Int) =
    ui.waitUntil(timeoutMillis = WAIT_MS) {
        val run = graph.setlistUpkeep.lastRun.value
        run != null && run.number > after && run.canDownload == allowed && run.wanted == wanted
    }

private fun VglsUiTest.assertServedExactly(count: Int) {
    val served = graph.sheetServer.served.toList()
    check(served.size == count) { "Expected $count Sheets served, but ${served.size} were: $served" }
    check(served.toSet().size == served.size) { "A Sheet was served twice: $served" }
}

private const val WAIT_MS = 10_000L

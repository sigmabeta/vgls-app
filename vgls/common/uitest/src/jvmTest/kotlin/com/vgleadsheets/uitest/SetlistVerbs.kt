package com.vgleadsheets.uitest

import com.vgleadsheets.model.Song
import com.vgleadsheets.model.setlist.SetlistEntry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.sigmabeta.sage.components.IconNameCaptionListModel
import net.sigmabeta.sage.components.ImageNameCaptionListModel

/**
 * [count] Songs from the catalogue, each with a name no other Song has, so each Setlist entry row
 * can be told apart by its name.
 */
fun VglsUiTest.distinctSongs(count: Int): List<Song> {
    songWith { true }
    val catalogue = runBlocking { graph.songRepository.getAllSongs().first() }
    val names = catalogue.groupingBy { it.name }.eachCount()
    val songs = catalogue.filter { names.getValue(it.name) == 1 }.take(count)
    check(songs.size == count) { "The catalogue has fewer than $count uniquely named Songs." }
    return songs
}

/**
 * Saves a new Setlist holding [songs] in that order, as the musician would build it, and returns its
 * id with its entries in running order.
 */
fun VglsUiTest.saveSetlistWithEntries(vararg songs: Song): Pair<Long, List<SetlistEntry>> = runBlocking {
    val id = graph.setlistRepository.createSetlist { "Setlist $it" }
    songs.forEach { graph.setlistRepository.addEntry(id, it.id) }
    id to graph.setlistRepository.getEntries(id).first()
}

/** Saves a new Setlist holding [songs] in that order, as the musician would build it, and returns its name. */
fun VglsUiTest.saveSetlist(vararg songs: Song): String = runBlocking {
    val id = saveSetlistWithEntries(*songs).first
    checkNotNull(graph.setlistRepository.getSetlist(id).first()).name
}

/**
 * Rewrites [song] in the catalogue with these Page counts for the regular, alternate and lyric
 * Sheets, and returns it as stored.
 */
fun VglsUiTest.withPageCounts(
    song: Song,
    pageCount: Int,
    altPageCount: Int = pageCount,
    lyricPageCount: Int = song.lyricPageCount,
): Song {
    val rewritten = song.copy(pageCount = pageCount, altPageCount = altPageCount, lyricPageCount = lyricPageCount)
    runBlocking {
        graph.songDataSource.remove(listOf(song.id))
        graph.songDataSource.insert(listOf(rewritten))
    }
    return songWith {
        it.id == song.id && it.pageCount == pageCount && it.altPageCount == altPageCount &&
            it.lyricPageCount == lyricPageCount
    }
}

/** Selects the alternate Sheet for [song], as its detail screen's alternate action does. */
fun VglsUiTest.selectAlternate(song: Song) = runBlocking {
    if (!graph.songRepository.isAlternateSelected(song.id).first()) graph.songRepository.toggleAlternate(song.id)
}

/**
 * Opens the Setlists index through Browse's link, which every window width has: the navigation
 * rail's Setlists tab exists only on a wide window.
 *
 * Goes through the UI as a user does; [openSetlists] goes straight to the route.
 */
fun VglsUiTest.openSetlistsFromBrowse() {
    clickWhenShown("Browse")
    clickBrowseLink("Setlists")
    waitForContent("New Setlist")
}

/** Opens the Setlists index, then the Setlist called [name], and waits for its entries. */
fun VglsUiTest.openSetlist(name: String, firstEntry: Song) {
    openSetlists()
    waitForContent(name)
    clickItem<IconNameCaptionListModel>(name)
    waitForContent(firstEntry.name)
}

/** On the Setlist screen: taps [song]'s entry and waits for the reader to show its Page 1. */
fun VglsUiTest.readEntry(song: Song) {
    waitForContent(song.name)
    clickItem<ImageNameCaptionListModel>(song.name)
    awaitViewer(song, page = 0)
}

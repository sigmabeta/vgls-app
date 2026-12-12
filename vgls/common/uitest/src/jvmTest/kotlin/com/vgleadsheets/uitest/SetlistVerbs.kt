package com.vgleadsheets.uitest

import com.vgleadsheets.model.Song
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.sigmabeta.sage.components.IconNameListModel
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

/** Saves a new Setlist holding [songs] in that order, as the musician would build it, and returns its name. */
fun VglsUiTest.saveSetlist(vararg songs: Song): String = runBlocking {
    val id = graph.setlistRepository.createSetlist { "Setlist $it" }
    songs.forEach { graph.setlistRepository.addEntry(id, it.id) }
    checkNotNull(graph.setlistRepository.getSetlist(id).first()).name
}

/** Opens the Setlists index, then the Setlist called [name], and waits for its entries. */
fun VglsUiTest.openSetlist(name: String, firstEntry: Song) {
    clickWhenShown(SETLISTS)
    waitForContent(name)
    clickItem<IconNameListModel>(name)
    waitForContent(firstEntry.name)
}

/** On the Setlist screen: taps [song]'s entry and waits for the reader to show its Page 1. */
fun VglsUiTest.readEntry(song: Song) {
    waitForContent(song.name)
    clickItem<ImageNameCaptionListModel>(song.name)
    awaitViewer(song, page = 0)
}

private const val SETLISTS = "Setlists"

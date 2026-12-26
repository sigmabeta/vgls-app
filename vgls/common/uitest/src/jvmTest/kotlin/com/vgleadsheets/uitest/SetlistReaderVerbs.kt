package com.vgleadsheets.uitest

import androidx.compose.ui.unit.dp
import com.vgleadsheets.model.Song

/** Three uniquely named Songs: the first and last with two Pages, the middle one with three. */
internal fun VglsUiTest.threeSongs(): Triple<Song, Song, Song> {
    val (first, middle, last) = distinctSongs(3)
    return Triple(withPages(first, count = 2), withPages(middle, count = 3), withPages(last, count = 2))
}

/** Saves a Setlist holding [songs] and opens it on the Setlist screen, waiting for the first entry. */
internal fun VglsUiTest.openSetlistOf(vararg songs: Song) {
    val (setlistId, _) = saveSetlistWithEntries(*songs)
    openSetlist(setlistId)
    waitForContent(songs.first().name)
}

/** Reads [song]'s entry, then turns the window to portrait and waits for the Sheet again. */
internal fun VglsUiTest.readInPortrait(song: Song) {
    readEntry(song)
    setWindowSize(width = PORTRAIT_WIDTH, height = PORTRAIT_HEIGHT)
    awaitViewer(song, page = 0)
}

/** Reads [song]'s entry, then turns the window to landscape and waits for the Sheet again. */
internal fun VglsUiTest.readInLandscape(song: Song) {
    readEntry(song)
    setWindowSize(width = LANDSCAPE_WIDTH, height = LANDSCAPE_HEIGHT)
    awaitViewer(song, page = 0)
}

/**
 * Reads [song]'s entry, then turns the window to a taller landscape that still shows the
 * neighbour's edge while Turning a Page at a time, and waits for the Sheet again.
 */
internal fun VglsUiTest.readInLandscapeByPage(song: Song) {
    readEntry(song)
    setWindowSize(width = LANDSCAPE_BY_PAGE_WIDTH, height = LANDSCAPE_BY_PAGE_HEIGHT)
    awaitViewer(song, page = 0)
}

/** A slow swipe, so landscape's free scrolling barely flings. */
internal const val SLOW_SWIPE_MS = 1_000L

internal val PORTRAIT_WIDTH = 480.dp
internal val PORTRAIT_HEIGHT = 700.dp
internal val LANDSCAPE_WIDTH = 1000.dp
internal val LANDSCAPE_HEIGHT = 560.dp
internal val LANDSCAPE_BY_PAGE_WIDTH = 1000.dp
internal val LANDSCAPE_BY_PAGE_HEIGHT = 700.dp

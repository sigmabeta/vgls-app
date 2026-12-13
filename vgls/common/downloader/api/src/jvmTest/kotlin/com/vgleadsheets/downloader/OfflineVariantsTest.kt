package com.vgleadsheets.downloader

import com.vgleadsheets.model.Song
import kotlin.test.Test
import kotlin.test.assertEquals

class OfflineVariantsTest {
    private fun song(hasVocals: Boolean, altPageCount: Int) = Song(
        id = 1L,
        name = "Song",
        filename = "Game - Song",
        gameId = 2L,
        gameName = "Game",
        game = null,
        hasVocals = hasVocals,
        pageCount = 2,
        altPageCount = altPageCount,
        lyricPageCount = if (hasVocals) 2 else 0,
        composers = null,
        playCount = 0,
        isFavorite = false,
        isAvailableOffline = false,
        isAltSelected = false,
        lastModifiedOnServer = 0L,
        lastDownloaded = 0L,
    )

    @Test
    fun aSongWithoutVocalsOrAlternatesNeedsEveryInstrumentalPart() {
        assertEquals(
            listOf("C", "Bb", "Eb", "F", "G", "Alto", "Bass").map { SheetFile("Game - Song", it, false) },
            song(hasVocals = false, altPageCount = 0).offlineSheetFiles(),
        )
    }

    @Test
    fun aSongWithVocalsAndAlternatesNeedsEveryPartPlainAndAlternate() {
        val files = song(hasVocals = true, altPageCount = 1).offlineSheetFiles()

        assertEquals(16, files.size)
        assertEquals(16, files.toSet().size)
        assertEquals(setOf(true, false), files.filter { it.partApiId == "Vocals" }.map { it.isAlternate }.toSet())
    }
}

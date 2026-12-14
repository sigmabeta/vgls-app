package com.vgleadsheets.jvm.di

import com.vgleadsheets.conversion.android.converter.SetlistConverter
import com.vgleadsheets.conversion.android.converter.SongConverter
import com.vgleadsheets.conversion.android.datasource.SetlistAndroidDataSource
import com.vgleadsheets.conversion.android.datasource.SongAndroidDataSource
import com.vgleadsheets.database.android.enitity.GameEntity
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.repository.RealSetlistRepository
import com.vgleadsheets.repository.SongLookup
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * Setlist entries over the real catalog and user-content databases: an entry is resolved against the
 * catalog each time either changes, so a refresh that drops a Song marks it Unknown while the Setlist
 * is open, and one that brings it back resolves it again.
 */
class SetlistCatalogRefreshTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun anEntryTurnsUnknownWhenItsSongLeavesTheCatalogueAndResolvesAgainWhenItReturns() = runBlocking {
        val catalog = JvmDatabaseModule.provideVglsDatabase(temp.newFolder("catalog"))
        UserContentStore.open(File(temp.root, "user-content")).use { userContent ->
            val songs = SongAndroidDataSource(SongConverter(), catalog.songDao())
            val setlists = RealSetlistRepository(
                SetlistAndroidDataSource(userContent.database.setlistDao(), SetlistConverter()),
                SongLookup(songs::getOneByIdOrNull),
                StepClock(),
                songs.getHighestId(),
            )
            catalog.gameDao().insert(listOf(GAME))
            songs.insert(listOf(SONG))
            val id = setlists.createSetlistWithSong(SONG.id) { "Setlist $it" }.id

            val updates = Channel<List<SetlistEntry>>(Channel.UNLIMITED)
            val collector = launch { setlists.getEntries(id).collect { updates.send(it) } }
            try {
                assertEquals(SONG.name, awaitEntry(updates) { !it.isUnknown }.song?.name)

                songs.remove(listOf(SONG.id))
                val unknown = awaitEntry(updates, SetlistEntry::isUnknown)
                assertTrue(unknown.isUnknown)
                assertNull(unknown.song)

                songs.insert(listOf(SONG))
                assertEquals(SONG.name, awaitEntry(updates) { !it.isUnknown }.song?.name)
            } finally {
                collector.cancel()
            }
        }
        catalog.close()
    }

    private suspend fun awaitEntry(
        updates: ReceiveChannel<List<SetlistEntry>>,
        predicate: (SetlistEntry) -> Boolean,
    ): SetlistEntry = withTimeout(AWAIT_TIMEOUT_MS) {
        var entry: SetlistEntry
        do {
            entry = updates.receive().single()
        } while (!predicate(entry))
        entry
    }

    private companion object {
        const val AWAIT_TIMEOUT_MS = 5_000L

        val GAME = GameEntity(
            id = 2L,
            name = "Game",
            hasVocalSongs = false,
            songCount = 1,
            sheetsPlayed = 0,
            isFavorite = false,
            isAvailableOffline = false,
        )

        val SONG = Song(
            id = 7L,
            name = "A Resolvable Song",
            filename = "Game - A Resolvable Song",
            gameId = 2L,
            gameName = "Game",
            game = null,
            hasVocals = false,
            pageCount = 2,
            altPageCount = 0,
            lyricPageCount = 0,
            composers = null,
            playCount = 0,
            isFavorite = false,
            isAvailableOffline = false,
            isAltSelected = false,
            lastModifiedOnServer = 0L,
            lastDownloaded = 0L,
        )
    }
}

package com.vgleadsheets.repository

import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.source.OfflineComposerDataSource
import com.vgleadsheets.database.source.OfflineGameDataSource
import com.vgleadsheets.database.source.OfflineSongDataSource
import com.vgleadsheets.database.source.SetlistUpkeepDataSource
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.history.Offline
import com.vgleadsheets.model.setlist.SetlistUpkeep
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The kept Songs over marks and a catalog in memory: an Offline Game's or Composer's Songs are read
 * from the catalog once, not on each call, while every mark and kept Setlist counts at once.
 */
class KeptSongsTest {
    private val songMarks = MutableStateFlow(emptyList<Offline>())
    private val gameMarks = MutableStateFlow(emptyList<Offline>())
    private val composerMarks = MutableStateFlow(emptyList<Offline>())
    private val keptSetlists = MutableStateFlow(emptyList<SetlistUpkeep>())

    /** Each Game's and each Composer's Song ids, as the catalog has them now. */
    private val gameSongs = HashMap<Long, List<Long>>()
    private val composerSongs = HashMap<Long, List<Long>>()

    /** Each Game and Composer the catalog was asked for the Songs of, in order. */
    private val catalogReads = mutableListOf<String>()

    /** Runs while the catalog answers its next question, once. */
    private var duringRead: suspend () -> Unit = {}

    private val keptSongs = KeptSongs(
        offlineSongs = object : OfflineSongDataSource by stub<OfflineSongDataSource>() {
            override fun getAll() = songMarks
        },
        offlineGames = object : OfflineGameDataSource by stub<OfflineGameDataSource>() {
            override fun getAll() = gameMarks
        },
        offlineComposers = object : OfflineComposerDataSource by stub<OfflineComposerDataSource>() {
            override fun getAll() = composerMarks
        },
        songs = object : SongDataSource by stub<SongDataSource>() {
            override suspend fun getSongsForGameSync(gameId: Long): List<Song> =
                read("game $gameId") { gameSongs[gameId].orEmpty() }

            override suspend fun getSongsForComposerSync(composerId: Long): List<Song> =
                read("composer $composerId") { composerSongs[composerId].orEmpty() }
        },
        setlistUpkeep = object : SetlistUpkeepDataSource by stub<SetlistUpkeepDataSource>() {
            override fun getKept() = keptSetlists
        },
    )

    @Test
    fun repeatedCallsReadAnOfflineGamesAndComposersSongsOnce() = runTest {
        gameSongs[GAME] = listOf(1L, 2L)
        composerSongs[COMPOSER] = listOf(3L)
        gameMarks.value = listOf(Offline(GAME))
        composerMarks.value = listOf(Offline(COMPOSER))

        repeat(CALLS) { assertEquals(setOf(1L, 2L, 3L), keptSongs.songIds()) }

        assertEquals(listOf("game $GAME", "composer $COMPOSER"), catalogReads)
    }

    @Test
    fun aMarkOrAKeptSetlistAddedOrRemovedCountsOnTheVeryNextCall() = runTest {
        gameSongs[GAME] = listOf(1L, 2L)
        gameSongs[OTHER_GAME] = listOf(4L)
        gameMarks.value = listOf(Offline(GAME))
        assertEquals(setOf(1L, 2L), keptSongs.songIds())

        songMarks.value = listOf(Offline(SONG))
        assertEquals(setOf(1L, 2L, SONG), keptSongs.songIds())

        keptSetlists.value = listOf(SetlistUpkeep(setlistId = 1, paused = true, songIds = listOf(SETLIST_SONG)))
        assertEquals(setOf(1L, 2L, SONG, SETLIST_SONG), keptSongs.songIds())

        gameMarks.update { it + Offline(OTHER_GAME) }
        assertEquals(setOf(1L, 2L, 4L, SONG, SETLIST_SONG), keptSongs.songIds())

        gameMarks.value = listOf(Offline(OTHER_GAME))
        songMarks.value = emptyList()
        keptSetlists.value = emptyList()
        assertEquals(setOf(4L), keptSongs.songIds())

        assertEquals(listOf("game $GAME", "game $OTHER_GAME"), catalogReads, "a Game is read once, when marked")
    }

    @Test
    fun aRefreshReadsTheMarkedGamesSongsAgainAndAgainWhileItIsUnderWay() = runTest {
        gameSongs[GAME] = listOf(1L)
        gameMarks.value = listOf(Offline(GAME))
        assertEquals(setOf(1L), keptSongs.songIds())

        keptSongs.catalogChanging {
            gameSongs[GAME] = listOf(1L, 2L)
            assertEquals(setOf(1L, 2L), keptSongs.songIds(), "the refresh's commit counts at once")
            gameSongs[GAME] = listOf(2L)
            assertEquals(setOf(2L), keptSongs.songIds(), "and nothing is kept while it writes")
        }
        repeat(CALLS) { assertEquals(setOf(2L), keptSongs.songIds()) }

        assertEquals(List(READS_ACROSS_A_REFRESH) { "game $GAME" }, catalogReads)
    }

    @Test
    fun songsReadAsARefreshCommitsAreNotKeptForLaterCalls() = runTest {
        gameSongs[GAME] = listOf(1L)
        gameMarks.value = listOf(Offline(GAME))
        duringRead = {
            keptSongs.catalogChanging { gameSongs[GAME] = listOf(2L) }
        }

        assertEquals(setOf(1L), keptSongs.songIds(), "read before the refresh committed")
        assertEquals(setOf(2L), keptSongs.songIds())
    }

    private suspend fun read(what: String, songIds: () -> List<Long>): List<Song> {
        catalogReads += what
        val ids = songIds()
        duringRead().also { duringRead = {} }
        return ids.map(::song)
    }

    private fun song(id: Long) = Song(
        id = id,
        name = "Song $id",
        filename = "Game - Song $id",
        gameId = GAME,
        gameName = "Game",
        game = null,
        hasVocals = false,
        pageCount = 1,
        altPageCount = 0,
        lyricPageCount = 0,
        composers = null,
        playCount = 0,
        isFavorite = false,
        isAvailableOffline = false,
        isAltSelected = false,
        lastModifiedOnServer = 0,
        lastDownloaded = 0,
    )

    private companion object {
        const val GAME = 10L
        const val OTHER_GAME = 11L
        const val COMPOSER = 20L
        const val SONG = 30L
        const val SETLIST_SONG = 40L
        const val CALLS = 3

        /** Once before the refresh, twice while it is under way, once after. */
        const val READS_ACROSS_A_REFRESH = 4
    }
}

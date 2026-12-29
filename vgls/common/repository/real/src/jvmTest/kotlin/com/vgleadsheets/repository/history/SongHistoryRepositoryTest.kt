package com.vgleadsheets.repository.history

import com.vgleadsheets.model.history.ComposerPlayCount
import com.vgleadsheets.model.history.GamePlayCount
import com.vgleadsheets.model.history.SongHistoryEntry
import com.vgleadsheets.model.history.SongPlayCount
import com.vgleadsheets.model.history.TagValuePlayCount
import com.vgleadsheets.model.relation.SongTagValueRelation
import com.vgleadsheets.model.tag.TagValue
import com.vgleadsheets.repository.catalogOf
import com.vgleadsheets.repository.composers
import com.vgleadsheets.repository.games
import com.vgleadsheets.repository.songs
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.testing.RecordingHatchet
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals

class SongHistoryRepositoryTest {
    private val songPlays = MutableStateFlow(emptyList<SongPlayCount>())
    private val tagValues = MutableStateFlow(emptyList<TagValue>())
    private var relations = emptyList<SongTagValueRelation>()

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun playsStayWithTheirTagValueWhenACatalogUpdateRenumbersIt() = runTest(UnconfinedTestDispatcher()) {
        songPlays.value = listOf(SongPlayCount(10, 7, 100), SongPlayCount(20, 2, 200))
        updateCatalog(listOf(tagValue(1, "Funky"), tagValue(2, "Calm")), 10L to 1L, 20L to 2L)
        val seen = mutableListOf<List<Pair<String, Int>>>()
        repository().getMostPlaysTagValues()
            .onEach { list -> seen += list.map { (count, value) -> value.name to count.playCount } }
            .launchIn(backgroundScope)

        updateCatalog(listOf(tagValue(1, "Calm"), tagValue(2, "Funky")), 10L to 2L, 20L to 1L)

        assertEquals(listOf("Funky" to 7, "Calm" to 2), seen.first())
        assertEquals(listOf("Funky" to 7, "Calm" to 2), seen.last())
        assertEquals(2, seen.size)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun aPlayCountedHalfwayThroughARenumberingIsPutRightByTheTagValues() = runTest(UnconfinedTestDispatcher()) {
        songPlays.value = listOf(SongPlayCount(10, 7, 100), SongPlayCount(20, 2, 200))
        updateCatalog(listOf(tagValue(1, "Funky"), tagValue(2, "Calm")), 10L to 1L, 20L to 2L)
        val seen = mutableListOf<List<Pair<TagValuePlayCount, TagValue>>>()
        repository().getMostPlaysTagValues().onEach { seen += it }.launchIn(backgroundScope)

        // The same two ids, swapped: the play is counted with the new relations but the old Tag Values.
        relations = listOf(SongTagValueRelation(10, 2), SongTagValueRelation(20, 1))
        songPlays.value = listOf(SongPlayCount(10, 8, 300), SongPlayCount(20, 2, 200))
        assertEquals(listOf("Calm" to 8, "Funky" to 2), seen.last().map { it.second.name to it.first.playCount })

        tagValues.value = listOf(tagValue(1, "Calm"), tagValue(2, "Funky"))

        assertEquals(
            listOf(
                TagValuePlayCount(2, 8, 300) to tagValue(2, "Funky"),
                TagValuePlayCount(1, 2, 200) to tagValue(1, "Calm"),
            ),
            seen.last(),
        )
    }

    @Test
    fun aCatalogWithFewerTagValuesThanBeforeStillLoads() = runTest {
        songPlays.value = listOf(SongPlayCount(10, 7, 100), SongPlayCount(20, 2, 200))
        updateCatalog(listOf(tagValue(1, "Calm")), 20L to 1L)

        assertEquals(listOf(TagValuePlayCount(1, 2, 200) to tagValue(1, "Calm")), mostPlayedTagValues())
    }

    @Test
    fun aRelationWhoseTagValueIsNotThereYetIsSkipped() = runTest {
        songPlays.value = listOf(SongPlayCount(10, 7, 100))
        updateCatalog(listOf(tagValue(1, "Calm")), 10L to 1L, 10L to 9L)

        assertEquals(listOf(1L), mostPlayedTagValues().map { it.second.id })
    }

    @Test
    fun aTagValueAddsUpItsSongsPlaysAndTakesTheLatest() = runTest {
        songPlays.value = listOf(SongPlayCount(10, 3, 300), SongPlayCount(20, 4, 900), SongPlayCount(30, 5, 500))
        updateCatalog(
            listOf(tagValue(1, "Funky"), tagValue(2, "Calm"), tagValue(3, "Never played")),
            10L to 1L,
            20L to 1L,
            30L to 2L,
            40L to 3L,
        )

        assertEquals(
            listOf(TagValuePlayCount(1, 7, 900), TagValuePlayCount(2, 5, 500)),
            mostPlayedTagValues().map { it.first },
        )
    }

    @Test
    fun tagValuesPlayedEquallyOftenAreOrderedByNameWhateverTheirIds() = runTest {
        songPlays.value = listOf(SongPlayCount(10, 3, 300), SongPlayCount(20, 4, 900))
        updateCatalog(
            listOf(tagValue(1, "Slow"), tagValue(2, "Fast"), tagValue(3, "Calm")),
            10L to 1L,
            10L to 3L,
            20L to 2L,
        )

        assertEquals(listOf("Fast", "Calm", "Slow"), mostPlayedTagValues().map { it.second.name })
    }

    @Test
    fun difficultyValuesAreLeftOut() = runTest {
        songPlays.value = listOf(SongPlayCount(10, 3, 300))
        updateCatalog(listOf(tagValue(1, "4"), tagValue(2, "Calm")), 10L to 1L, 10L to 2L)

        assertEquals(listOf("Calm"), mostPlayedTagValues().map { it.second.name })
    }

    @Test
    fun everyPlayedSongCountsHoweverManyThereAre() = runTest {
        listOf(11, 1500).forEach { songCount ->
            val ids = (1L..songCount)
            songPlays.value = ids.map { SongPlayCount(it, 2, it) }
            updateCatalog(listOf(tagValue(1, "Calm")), *ids.map { it to 1L }.toTypedArray())

            assertEquals(
                listOf(TagValuePlayCount(1, songCount * 2, songCount.toLong())),
                mostPlayedTagValues().map { it.first },
            )
        }
    }

    @Test
    fun mostPlayedGamesSkipOneTheCatalogLost() = runTest {
        assertEquals(listOf(1L, 3L), repository().getMostPlaysGames().first().map { it.second.id })
    }

    @Test
    fun mostPlayedComposersSkipOneTheCatalogLost() = runTest {
        assertEquals(listOf(1L, 3L), repository().getMostPlaysComposers().first().map { it.second.id })
    }

    @Test
    fun mostPlayedSongsSkipOneTheCatalogLost() = runTest {
        songPlays.value = listOf(1L, 2L, 3L).map { SongPlayCount(it, 1, 0) }

        assertEquals(listOf(1L, 3L), repository().getMostPlaysSongs().first().map { it.second.id })
    }

    @Test
    fun recentSongsFillTheGapOfOneTheCatalogLost() = runTest {
        assertEquals(listOf(1L, 3L, 4L, 5L, 6L), repository().getRecentSongs().first().map { it.second.id })
    }

    private suspend fun mostPlayedTagValues() = repository().getMostPlaysTagValues().first()

    private fun updateCatalog(values: List<TagValue>, vararg songToTagValue: Pair<Long, Long>) {
        relations = songToTagValue.map { (songId, tagValueId) -> SongTagValueRelation(songId, tagValueId) }
        tagValues.value = values
    }

    private fun tagValue(id: Long, name: String) = TagValue(id, name, tagKeyId = 1, tagKeyName = "Mood", songs = null)

    /** Its catalog holds every Song, Game and Composer from 1 to 7 except number 2. */
    private fun repository() = RealSongHistoryRepository(
        songHistoryDataSource = stub(
            "getRecentSongs" to { flowOf((1L..7L).map { SongHistoryEntry(it, 0, it) }) },
        ),
        gamePlayCountDataSource = stub(
            "getMostPlays" to { flowOf(listOf(1L, 2L, 3L).map { GamePlayCount(it, 1, 0) }) },
        ),
        composerPlayCountDataSource = stub(
            "getMostPlays" to { flowOf(listOf(1L, 2L, 3L).map { ComposerPlayCount(it, 1, 0) }) },
        ),
        songPlayCountDataSource = stub(
            "getMostPlays" to { songPlays },
            "getAll" to { songPlays },
        ),
        tagValuePlayCountDataSource = stub(),
        gameDataSource = catalogOf(games(1, 3, 4, 5, 6, 7)),
        composerDataSource = catalogOf(composers(1, 3, 4, 5, 6, 7)),
        tagValueDataSource = stub(
            "getAll" to { tagValues },
            "getRelationsForSongs" to { (ids) -> relations.filter { it.songId in (ids as List<*>) } },
        ),
        songDataSource = catalogOf(songs(1, 3, 4, 5, 6, 7)),
        coroutineScope = CoroutineScope(EmptyCoroutineContext),
        dispatchers = SageDispatchers(
            Dispatchers.Unconfined,
            Dispatchers.Unconfined,
            Dispatchers.Unconfined,
            Dispatchers.Unconfined,
        ),
        hatchet = RecordingHatchet(),
        songCatalogChanges = flowOf(0L),
        gameCatalogChanges = flowOf(0L),
        composerCatalogChanges = flowOf(0L),
    )
}

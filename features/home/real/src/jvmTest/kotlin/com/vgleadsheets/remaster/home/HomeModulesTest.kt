package com.vgleadsheets.remaster.home

import com.vgleadsheets.appcomm.ActionDeserializer
import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.dao.TagValueDataSource
import com.vgleadsheets.database.source.ComposerPlayCountDataSource
import com.vgleadsheets.database.source.GamePlayCountDataSource
import com.vgleadsheets.database.source.SongHistoryDataSource
import com.vgleadsheets.database.source.SongPlayCountDataSource
import com.vgleadsheets.database.source.TagValuePlayCountDataSource
import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.history.ComposerPlayCount
import com.vgleadsheets.model.history.GamePlayCount
import com.vgleadsheets.model.history.SongHistoryEntry
import com.vgleadsheets.model.history.SongPlayCount
import com.vgleadsheets.model.history.TagValuePlayCount
import com.vgleadsheets.model.tag.TagValue
import com.vgleadsheets.notif.Notif
import com.vgleadsheets.notif.NotifCategory
import com.vgleadsheets.notif.NotifManager
import com.vgleadsheets.notif.NotifState
import com.vgleadsheets.remaster.home.modules.MostPlaysComposerModule
import com.vgleadsheets.remaster.home.modules.MostPlaysGamesModule
import com.vgleadsheets.remaster.home.modules.MostPlaysSongsModule
import com.vgleadsheets.remaster.home.modules.MostPlaysTagValuesModule
import com.vgleadsheets.remaster.home.modules.MostSongsComposersModule
import com.vgleadsheets.remaster.home.modules.MostSongsGamesModule
import com.vgleadsheets.remaster.home.modules.NeverPlayedSongModule
import com.vgleadsheets.remaster.home.modules.NotifModule
import com.vgleadsheets.remaster.home.modules.RecentSongsModule
import com.vgleadsheets.repository.RealComposerRepository
import com.vgleadsheets.repository.RealGameRepository
import com.vgleadsheets.repository.RealRandomRepository
import com.vgleadsheets.repository.history.RealSongHistoryRepository
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.strings.VglsStringId
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDate
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.NotifListModel
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.time.TimeProvider
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.RecordingHatchet
import net.sigmabeta.sage.testing.single
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

class HomeModulesTest {
    @Test
    fun sameDataClockAndRandomnessGiveTheSameLists() {
        listOf(NOW, LONG_AFTER_PLAYS).forEach { now ->
            assertEquals(combinedOutput(now, SeededRandomProvider(1)), combinedOutput(now, SeededRandomProvider(1)))
        }
    }

    @Test
    fun differentRandomnessChangesTheOrder() {
        // Late enough that every shuffled module has something to show.
        val first = combinedOutput(LONG_AFTER_PLAYS, SeededRandomProvider(1))
        val second = combinedOutput(LONG_AFTER_PLAYS, SeededRandomProvider(2))

        // Every shuffled module reorders, not just one of them.
        SHUFFLED_MODULES.forEach { name ->
            assertNotEquals(name, first.getValue(name), second.getValue(name))
        }
    }

    @Test
    fun listsDoNotDependOnTheOrderModulesDrawRandomness() {
        listOf(NOW, LONG_AFTER_PLAYS).forEach { now ->
            val provider = SeededRandomProvider(1)
            val expected = combinedOutput(now, provider)

            // A module that drew first (and often) must not shift what any other module gets.
            repeat(DRAWS) {
                val _ = provider.randomFor("MostSongsGamesModule").nextInt()
            }

            assertEquals(expected, combinedOutput(now, provider))
        }

        // The modules that hide at NOW have lists to compare at the later time.
        val shownLater = combinedOutput(LONG_AFTER_PLAYS, SeededRandomProvider(1))
        SHUFFLED_MODULES.forEach { name -> assertTrue(name, shownLater.getValue(name).shouldShow) }
    }

    @Test
    fun clockDecidesWhichModulesAreOldEnoughToShow() {
        val recentlyPlayed = combinedOutput(PLAY_TIME + 1.days, SeededRandomProvider(1))
        val longAgo = combinedOutput(LONG_AFTER_PLAYS, SeededRandomProvider(1))

        assertEquals(LCE.Uninitialized, recentlyPlayed.getValue("MostPlaysSongsModule"))
        assertEquals(true, longAgo.getValue("MostPlaysSongsModule").shouldShow)
    }

    @Test
    fun clockDayChangesTheNeverPlayedSelection() {
        val today = combinedOutput(NOW, SeededRandomProvider(1)).getValue("NeverPlayedSongModule")
        val laterDay = combinedOutput(NOW + 3.days, SeededRandomProvider(1)).getValue("NeverPlayedSongModule")

        assertNotEquals(today.items, laterDay.items)
    }

    @Test
    fun seededProviderGivesEachKeyItsOwnSequence() {
        val provider = SeededRandomProvider(7)

        assertEquals(provider.randomFor("a").nextLong(), provider.randomFor("a").nextLong())
        assertNotEquals(provider.randomFor("a").nextLong(), provider.randomFor("b").nextLong())
    }

    @Test
    fun systemProviderVariesBetweenCalls() {
        val provider = SystemRandomProvider()

        assertNotEquals(provider.randomFor("a").nextLong(), provider.randomFor("a").nextLong())
    }

    @Test
    fun recentSongsHideWhenEveryPlayIsJustOutsideTheLastFourDays() {
        val state = recentSongsState(NOW, listOf(NOW - FOUR_DAYS - 1.milliseconds, NOW - FOUR_DAYS - 1.days))

        assertEquals(LCE.Uninitialized, state)
    }

    @Test
    fun recentSongsShowWhenAPlayIsJustInsideTheLastFourDays() {
        val state = recentSongsState(NOW, listOf(NOW - FOUR_DAYS + 1.milliseconds, NOW - FOUR_DAYS + 2.milliseconds))

        assertTrue(state.shouldShow)
    }

    @Test
    fun recentSongsShowWhenTheNewestPlayIsExactlyFourDaysOldAsWithinIncludesTheBoundary() {
        val state = recentSongsState(NOW, listOf(NOW - FOUR_DAYS, NOW - FOUR_DAYS - 1.days))

        assertTrue(state.shouldShow)
    }

    @Test
    fun recentSongsHideWhenNoSongWasEverPlayed() {
        assertEquals(LCE.Uninitialized, recentSongsState(NOW, emptyList()))
    }

    @Test
    fun recentSongsShowWhenOnlyOneOfSeveralPlaysFallsInsideTheLastFourDays() {
        val state = recentSongsState(
            NOW,
            listOf(NOW - 1.days, NOW - FOUR_DAYS - 1.milliseconds, NOW - 30.days),
        )

        assertTrue(state.shouldShow)
    }

    @Test
    fun recentSongsShowWhenAPlayHasAFutureTimestampFromClockSkew() {
        assertTrue(recentSongsState(NOW, listOf(NOW + 1.days, NOW + 2.days)).shouldShow)
    }

    @Test
    fun aFailingRepositoryBecomesThatModulesError() = runBlocking {
        val failure = IllegalStateException("boom")
        val module = MostPlaysTagValuesModule(
            songHistoryRepository = stub<SongHistoryRepository>(
                "getMostPlaysTagValues" to { flow<List<Pair<TagValuePlayCount, TagValue>>> { throw failure } },
            ),
            stringProvider = FakeStringProvider.ids(),
        )

        val states = module.state().toList()

        assertEquals(
            listOf(
                LCE.Loading("home.MostPlaysTagValuesModule.load"),
                LCE.Error("home.MostPlaysTagValuesModule.load", failure),
            ),
            states,
        )
    }

    @Test
    fun `notices announce the dismiss button with the app string`() = runBlocking {
        val strings = FakeStringProvider.ids()
        val notif = Notif(
            id = 1L,
            title = VglsStringId.ERROR_DB_UPDATE,
            description = "Something happened",
            category = NotifCategory.ERROR,
        )
        val notifState = MutableStateFlow(NotifState(mapOf(notif.id to notif)))
        val module = NotifModule(
            notifManager = object : NotifManager {
                override val notifState: StateFlow<NotifState> = notifState
                override fun addNotif(notif: Notif) = Unit
                override fun removeNotif(id: Long) = Unit
            },
            actionDeserializer = ActionDeserializer(RecordingHatchet()),
            stringProvider = strings,
        )

        val state = module.state().first { it is LCE.Content } as LCE.Content<HomeModuleSection>
        val model = state.data.items.filterIsInstance<NotifListModel>().single()

        assertEquals(strings.getString(VglsStringId.ACCY_CDESC_NOTIF_DISMISS), model.dismissDescription)
    }

    private fun recentSongsState(now: Instant, playTimes: List<Instant>): LCE<HomeModuleSection> {
        val songs = SONGS.associateBy { it.id }
        val history = RealSongHistoryRepository(
            songHistoryDataSource = stub<SongHistoryDataSource>(
                "getRecentSongs" to {
                    flowOf(
                        playTimes.mapIndexed { index, playTime ->
                            val song = SONGS[index % SONGS.size]
                            SongHistoryEntry(song.id, playTime.ms(), index.toLong())
                        }
                    )
                },
            ),
            gamePlayCountDataSource = stub(),
            composerPlayCountDataSource = stub(),
            songPlayCountDataSource = stub(),
            tagValuePlayCountDataSource = stub(),
            gameDataSource = stub(),
            composerDataSource = stub(),
            tagValueDataSource = stub(),
            songDataSource = stub("getOneByIdOrNull" to { args -> songs.getValue(args[0] as Long) }),
            coroutineScope = CoroutineScope(EmptyCoroutineContext),
            dispatchers = SageDispatchers.single(Dispatchers.Unconfined),
            hatchet = RecordingHatchet(),
            songCatalogChanges = flowOf(0L),
            gameCatalogChanges = flowOf(0L),
            composerCatalogChanges = flowOf(0L),
        )
        val module = RecentSongsModule(
            history,
            FakeStringProvider.ids(),
            FakeTime(now),
        )

        return runBlocking {
            module.state().toList().last()
        }
    }

    private fun combinedOutput(now: Instant, randomProvider: RandomProvider): Map<String, LCE<HomeModuleSection>> {
        val clock = FakeTime(now)
        val strings = FakeStringProvider.ids()
        val songs = SONGS.associateBy { it.id }

        val songSource = stub<SongDataSource>(
            "getHighestId" to { flowOf(SONGS.size.toLong()) },
            "getOneById" to { args -> flowOf(songs.getValue(args[0] as Long)) },
            "getOneByIdOrNull" to { args -> songs.getValue(args[0] as Long) },
        )
        val gameSource = stub<GameDataSource>(
            "getMostSongsGames" to { flowOf(GAMES) },
            "getOneByIdOrNull" to { args -> GAMES.first { it.id == args[0] as Long } },
        )
        val composerSource = stub<ComposerDataSource>(
            "getMostSongsComposers" to { flowOf(COMPOSERS) },
            "getOneByIdOrNull" to { args -> COMPOSERS.first { it.id == args[0] as Long } },
        )
        val hatchet = RecordingHatchet()

        val history = RealSongHistoryRepository(
            songHistoryDataSource = stub<SongHistoryDataSource>(
                "getRecentSongs" to { flowOf(SONGS.take(3).map { SongHistoryEntry(it.id, PLAY_TIME.ms(), it.id) }) },
            ),
            gamePlayCountDataSource = stub<GamePlayCountDataSource>(
                "getMostPlays" to { flowOf(GAMES.map { GamePlayCount(it.id, 3, PLAY_TIME.ms()) }) },
            ),
            composerPlayCountDataSource = stub<ComposerPlayCountDataSource>(
                "getMostPlays" to { flowOf(COMPOSERS.map { ComposerPlayCount(it.id, 3, PLAY_TIME.ms()) }) },
            ),
            songPlayCountDataSource = stub<SongPlayCountDataSource>(
                "getMostPlays" to { flowOf(SONGS.take(8).map { SongPlayCount(it.id, 3, PLAY_TIME.ms()) }) },
                "getPlayCount" to { args ->
                    // Only the even-numbered songs have ever been played.
                    val id = args[0] as Long
                    flowOf(if (id % 2 == 0L) SongPlayCount(id, 1, PLAY_TIME.ms()) else null)
                },
            ),
            tagValuePlayCountDataSource = stub<TagValuePlayCountDataSource>(),
            gameDataSource = gameSource,
            composerDataSource = composerSource,
            tagValueDataSource = stub<TagValueDataSource>(),
            songDataSource = songSource,
            coroutineScope = CoroutineScope(EmptyCoroutineContext),
            dispatchers = SageDispatchers.single(Dispatchers.Unconfined),
            hatchet = hatchet,
            songCatalogChanges = flowOf(0L),
            gameCatalogChanges = flowOf(0L),
            composerCatalogChanges = flowOf(0L),
        )
        val randomRepository = RealRandomRepository(songSource, composerSource, gameSource, hatchet)

        val modules = listOf(
            RecentSongsModule(history, strings, clock),
            MostPlaysSongsModule(history, strings, randomProvider, clock),
            MostPlaysGamesModule(history, strings, randomProvider, clock),
            MostPlaysComposerModule(history, strings, randomProvider, clock),
            MostSongsGamesModule(RealGameRepository(gameSource), strings, randomProvider),
            MostSongsComposersModule(RealComposerRepository(composerSource), strings, randomProvider),
            NeverPlayedSongModule(randomRepository, history, strings, clock, randomProvider),
        )

        return runBlocking {
            modules.associate { module -> module.id to module.state().toList().last() }
        }
    }

    /** Whether a module that last reported this has something to show. */
    private val LCE<HomeModuleSection>.shouldShow get() = this is LCE.Content && data.items.isNotEmpty()

    private val LCE<HomeModuleSection>.items get() = (this as LCE.Content).data.items

    private fun Instant.ms() = toEpochMilliseconds()

    private class FakeTime(private val now: Instant) : TimeProvider {
        override fun now() = now

        override fun localDateFromString(date: String): LocalDate? = null

        override fun longDateTextFromMillis(timestamp: Long): String? =
            java.time.Instant.ofEpochMilli(timestamp).atZone(java.time.ZoneOffset.UTC).toLocalDate().toString()

        override fun longDateTimeText(instant: Instant) = instant.toString()
    }

    private companion object {
        private const val DRAWS = 5
        private const val CATALOG_SIZE = 30

        private val NOW = Instant.parse("2026-06-15T12:00:00Z")
        private val PLAY_TIME = Instant.parse("2026-06-14T12:00:00Z")
        private val LONG_AFTER_PLAYS = PLAY_TIME + 30.days
        private val FOUR_DAYS = 4.days

        private val SHUFFLED_MODULES = listOf(
            "MostPlaysSongsModule",
            "MostPlaysGamesModule",
            "MostPlaysComposerModule",
            "MostSongsGamesModule",
            "MostSongsComposersModule",
            "NeverPlayedSongModule",
        )

        private val GAMES = (1L..CATALOG_SIZE).map { id ->
            Game(id, "Game $id", null, false, 1, null, 0, false, false)
        }

        private val COMPOSERS = (1L..CATALOG_SIZE).map { id ->
            Composer(id, "Composer $id", null, 1, null, false, 0, false, false)
        }

        private val SONGS = (1L..CATALOG_SIZE).map { id ->
            Song(id, "Song $id", "song$id", id, "Game $id", null, false, 1, 0, 0, null, 0, false, false, false, id, 0)
        }
    }
}

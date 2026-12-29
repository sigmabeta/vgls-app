package com.vgleadsheets.fixture.real

import androidx.room.Room
import androidx.room.useReaderConnection
import androidx.room.useWriterConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import com.vgleadsheets.conversion.android.converter.ComposerConverter
import com.vgleadsheets.conversion.android.converter.ComposerPlayCountConverter
import com.vgleadsheets.conversion.android.converter.GameConverter
import com.vgleadsheets.conversion.android.converter.GamePlayCountConverter
import com.vgleadsheets.conversion.android.converter.SongConverter
import com.vgleadsheets.conversion.android.converter.SongHistoryConverter
import com.vgleadsheets.conversion.android.converter.SongPlayCountConverter
import com.vgleadsheets.conversion.android.converter.TagValueConverter
import com.vgleadsheets.conversion.android.datasource.ComposerAndroidDataSource
import com.vgleadsheets.conversion.android.datasource.ComposerPlayCountAndroidDataSource
import com.vgleadsheets.conversion.android.datasource.GameAndroidDataSource
import com.vgleadsheets.conversion.android.datasource.GamePlayCountAndroidDataSource
import com.vgleadsheets.conversion.android.datasource.SongAndroidDataSource
import com.vgleadsheets.conversion.android.datasource.SongHistoryAndroidDataSource
import com.vgleadsheets.conversion.android.datasource.SongPlayCountAndroidDataSource
import com.vgleadsheets.conversion.android.datasource.TagValueAndroidDataSource
import com.vgleadsheets.conversion.android.datasource.TagValuePlayCountAndroidDataSource
import com.vgleadsheets.database.android.UserContentDatabase
import com.vgleadsheets.database.android.VglsDatabase
import com.vgleadsheets.database.android.dao.TagValueRoomDao
import com.vgleadsheets.database.android.enitity.TagValuePlayCountEntity
import com.vgleadsheets.database.android.join.SongTagValueJoin
import com.vgleadsheets.fixture.FixtureConstants
import com.vgleadsheets.fixture.FixtureGenerator
import com.vgleadsheets.model.history.TagValuePlayCount
import com.vgleadsheets.model.tag.TagValue
import com.vgleadsheets.repository.history.RealSongHistoryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.testing.RecordingHatchet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** What the app's own history repository makes of the Fixture, over the real databases. */
class FixturePlayCountsTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun theFixtureHasEnoughPlayedTagValuesToShowThemOnHome() = withFixture {
        val played = repository(this).getMostPlaysTagValues().first()

        assertTrue(played.count { (count, _) -> count.playCount > 4 } >= 5)
        assertTrue(played.none { (_, tagValue) -> tagValue.isDifficultyValue() })
    }

    @Test
    fun tagValueCountsAreTheSumOfTheirSongsPlays() = withFixture {
        val expected = fixture.plays
            .flatMap { play -> fixture.songsById.getValue(play.songId).tagValueIds.map { it to play.timeMs } }
            .groupBy({ it.first }, { it.second })

        val difficultyIds = catalog.tagValueDao().getAll().first()
            .filter { TagValueConverter().entityToModel(it).isDifficultyValue() }
            .map { it.id }
            .toSet()

        val played = repository(this).getMostPlaysTagValues().first()

        assertTrue(difficultyIds.any { it in expected })
        assertEquals(expected.keys - difficultyIds, played.map { (count, _) -> count.id }.toSet())
        played.forEach { (count, tagValue) ->
            val times = expected.getValue(tagValue.id)
            assertEquals(tagValue.id, count.id)
            assertEquals(times.size, count.playCount)
            assertEquals(times.max(), count.mostRecentPlay)
        }
    }

    @Test
    fun aPlayCountsForItsTagValuesWithoutAStoredTagValueCount() = withFixture {
        val (before, tagValue) = repository(this).getMostPlaysTagValues().first().first()
        val songs = SongAndroidDataSource(SongConverter(), catalog.songDao())
        val song = songs.getSongsForTagValue(tagValue.id).first().first()

        coroutineScope { repository(this).recordSongPlay(song, LATER_MS) }

        val after = repository(this).getMostPlaysTagValues().first().first { it.second.id == tagValue.id }.first
        assertEquals(before.playCount + 1, after.playCount)
        assertEquals(LATER_MS, after.mostRecentPlay)
        assertEquals(0L, storedTagValueCounts())
    }

    @Test
    fun clearingUsageAlsoEmptiesTheTagValueCountsAnOlderVersionStored() = withFixture {
        userContent.useWriterConnection { connection ->
            connection.usePrepared("INSERT INTO ${TagValuePlayCountEntity.TABLE} VALUES (1, 5, 100)") { it.step() }
        }
        assertEquals(1L, storedTagValueCounts())

        repository(this).clearUsage()

        assertEquals(0L, storedTagValueCounts())
        assertTrue(repository(this).getMostPlaysTagValues().first().isEmpty())
    }

    @Test
    fun aRealCatalogUpdateThatRenumbersTheTagValuesReachesAnOpenHome() = withFixture {
        val updates = Channel<List<Pair<TagValuePlayCount, TagValue>>>(Channel.UNLIMITED)
        val collector = launch { repository(this).getMostPlaysTagValues().collect(updates::send) }
        val before = updates.receive()

        // Reversed ids, and none of them left as they were, as when the digest's order changes.
        val renumbered = fixture.tagValues.associate { it.id to HIGHEST_NEW_ID - it.id }
        val values = catalog.tagValueDao().getAll().first()
        catalog.transactionDao().inTransaction {
            catalog.tagValueDao().nukeTable()
            catalog.tagValueDao().insert(values.map { it.copy(id = renumbered.getValue(it.id)) })
            catalog.tagValueDao().insertJoins(
                fixture.songs.flatMap { song ->
                    song.tagValueIds.map { SongTagValueJoin(song.id, renumbered.getValue(it)) }
                }
            )
        }

        val after = withTimeout(UPDATE_TIMEOUT_MS) { updates.receive() }
        collector.cancel()
        val expected = before.map { (count, tagValue) ->
            val newId = renumbered.getValue(tagValue.id)
            count.copy(id = newId) to tagValue.copy(id = newId)
        }
        assertEquals(expected, after)
    }

    @Test
    fun relationsAreReadInQueriesOlderAndroidsCanRun() = withFixture {
        val idsPerQuery = mutableListOf<Int>()
        val dao = object : TagValueRoomDao by catalog.tagValueDao() {
            override suspend fun getJoinsForSongs(songIds: List<Long>): List<SongTagValueJoin> {
                idsPerQuery += songIds.size
                return catalog.tagValueDao().getJoinsForSongs(songIds)
            }
        }

        val relations = TagValueAndroidDataSource(TagValueConverter(), dao)
            .getRelationsForSongs(fixture.songs.map { it.id })

        assertEquals(
            fixture.songs.flatMap { song -> song.tagValueIds.map { song.id to it } }.toSet(),
            relations.map { it.songId to it.tagValueId }.toSet(),
        )
        assertTrue(fixture.songs.size > SQLITE_MAX_VARIABLES)
        assertEquals(fixture.songs.size, idsPerQuery.sum())
        assertTrue("$idsPerQuery", idsPerQuery.all { it <= SQLITE_MAX_VARIABLES })
    }

    private class Databases(
        val catalog: VglsDatabase,
        val userContent: UserContentDatabase,
        scope: CoroutineScope,
    ) : CoroutineScope by scope {
        suspend fun storedTagValueCounts(): Long = userContent.useReaderConnection { connection ->
            connection.usePrepared("SELECT COUNT(*) FROM ${TagValuePlayCountEntity.TABLE}") { statement ->
                statement.step()
                statement.getLong(0)
            }
        }

        fun repository(scope: CoroutineScope): RealSongHistoryRepository {
            val games = GameAndroidDataSource(GameConverter(), catalog.gameDao())
            val composers = ComposerAndroidDataSource(ComposerConverter(), catalog.composerDao())
            val songs = SongAndroidDataSource(SongConverter(), catalog.songDao())
            return RealSongHistoryRepository(
                songHistoryDataSource = SongHistoryAndroidDataSource(
                    userContent.songHistoryEntryDao(),
                    SongHistoryConverter(),
                ),
                gamePlayCountDataSource = GamePlayCountAndroidDataSource(
                    userContent.gamePlayCountDao(),
                    GamePlayCountConverter(),
                ),
                composerPlayCountDataSource = ComposerPlayCountAndroidDataSource(
                    userContent.composerPlayCountDao(),
                    ComposerPlayCountConverter(),
                ),
                songPlayCountDataSource = SongPlayCountAndroidDataSource(
                    userContent.songPlayCountDao(),
                    SongPlayCountConverter(),
                ),
                tagValuePlayCountDataSource = TagValuePlayCountAndroidDataSource(userContent.tagValuePlayCountDao()),
                gameDataSource = games,
                composerDataSource = composers,
                tagValueDataSource = TagValueAndroidDataSource(TagValueConverter(), catalog.tagValueDao()),
                songDataSource = songs,
                coroutineScope = scope,
                dispatchers = SageDispatchers(Dispatchers.IO, Dispatchers.IO, Dispatchers.IO, Dispatchers.IO),
                hatchet = RecordingHatchet(),
                songCatalogChanges = songs.getHighestId(),
                gameCatalogChanges = games.getHighestId(),
                composerCatalogChanges = composers.getHighestId(),
            )
        }
    }

    private fun withFixture(block: suspend Databases.() -> Unit) {
        FixtureDatabaseWriter.write(fixture, temp.root)
        val catalog = Room
            .databaseBuilder<VglsDatabase>(File(temp.root, FixtureConstants.CATALOG_DATABASE_NAME).path)
            .setDriver(BundledSQLiteDriver())
            .build()
        val userContent = Room
            .databaseBuilder<UserContentDatabase>(File(temp.root, FixtureConstants.USER_CONTENT_DATABASE_NAME).path)
            .setDriver(BundledSQLiteDriver())
            .build()
        try {
            runBlocking { Databases(catalog, userContent, this).block() }
        } finally {
            catalog.close()
            userContent.close()
        }
    }

    private companion object {
        val fixture = FixtureGenerator.generate()
        const val LATER_MS = FixtureConstants.CLOCK_MS + 60_000
        const val HIGHEST_NEW_ID = 100_000L
        const val UPDATE_TIMEOUT_MS = 10_000L

        /** SQLite's limit before 3.32, which Android ships from version 12. */
        const val SQLITE_MAX_VARIABLES = 999
    }
}

package com.vgleadsheets.jvm.di

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.vgleadsheets.database.android.UserContentDatabaseVersions
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/**
 * The user-content database on disk, opened the way the desktop app opens it: upgrades keep what the
 * musician already saved, and what they save now is still there after a restart (a fresh database
 * instance on the same file).
 */
class UserContentPersistenceTest {
    @get:Rule
    val temp = TemporaryFolder()

    private val file: File get() = File(temp.root, "user-content-database")

    @Test
    fun upgradingFromOfflineGamesKeepsFavoritesAndOtherSavedData() = runBlocking {
        writeOfflineGamesDatabase(file)

        UserContentStore.open(file).use { store ->
            val db = store.database
            assertEquals(listOf(SEEDED_SONG_ID), db.favoriteSongDao().getAll().first().map { it.id })
            assertEquals(listOf(SEEDED_GAME_ID), db.favoriteGameDao().getAll().first().map { it.id })
            assertEquals(listOf(SEEDED_COMPOSER_ID), db.favoriteComposerDao().getAll().first().map { it.id })
            assertEquals(listOf(SEEDED_SONG_ID), db.offlineSongDao().getAll().first().map { it.id })
            assertEquals(listOf("chrono"), db.searchHistoryDao().getRecentEntries().first().map { it.query })
            assertEquals(true, db.alternateSettingDao().getAlternateSetting(SEEDED_SONG_ID).first()?.isAltSelected)
        }
        assertEquals(UserContentDatabaseVersions.ADDED_SETLISTS, userVersionOf(file))
    }

    @Test
    fun upgradedDatabaseStartsWithNoSetlistsAndSavesNewOnes() = runBlocking {
        writeOfflineGamesDatabase(file)

        val id = UserContentStore.open(file).use { store ->
            assertEquals(emptyList<String>(), store.setlists.getAll().first().map { it.name })
            store.setlists.createSetlist(::defaultName)
        }

        UserContentStore.open(file).use { store ->
            assertEquals(listOf("Setlist 1"), store.setlists.getAll().first().map { it.name })
            assertEquals("Setlist 1", store.setlists.getSetlist(id).first()?.name)
            assertEquals(listOf(SEEDED_SONG_ID), store.database.favoriteSongDao().getAll().first().map { it.id })
        }
    }

    @Test
    fun setlistsSurviveARestartNewestFirstWithUniqueDefaultNames() = runBlocking {
        val clock = StepClock()
        UserContentStore.open(file, clock).use { store ->
            store.setlists.createSetlist(::defaultName)
            store.setlists.createSetlist(::defaultName)
        }

        UserContentStore.open(file, clock).use { store ->
            store.setlists.createSetlist(::defaultName)
            val setlists = store.setlists.getAll().first()
            assertEquals(listOf("Setlist 3", "Setlist 2", "Setlist 1"), setlists.map { it.name })
            assertEquals(setlists.map { it.id }.toSet().size, setlists.size)
        }
    }

    @Test
    fun aMissingSetlistReadsAsNothing() = runBlocking {
        UserContentStore.open(file).use { store ->
            assertNull(store.setlists.getSetlist(MISSING_ID).first())
        }
    }

    @Test
    fun entriesKeepTheirOrderAndRepeatsAcrossARestart() = runBlocking {
        val id = UserContentStore.open(file).use { store -> store.setlists.createSetlist(::defaultName) }

        UserContentStore.open(file).use { store ->
            store.setlists.addEntry(id, REPEATED_SONG_ID)
            store.setlists.addEntry(id, REPEATED_SONG_ID)
            store.setlists.addEntry(id, OTHER_SONG_ID)
        }

        UserContentStore.open(file).use { store ->
            val entries = store.setlists.getEntries(id).first()
            assertEquals(
                listOf(REPEATED_SONG_ID, REPEATED_SONG_ID, OTHER_SONG_ID),
                entries.map { it.songId },
            )
            assertEquals(listOf(0, 1, 2), entries.map { it.position })
            assertEquals(entries.size, entries.map { it.id }.toSet().size)
        }
    }

    @Test
    fun addingToASetlistMakesItTheMostRecentlyUpdated() = runBlocking {
        val clock = StepClock()
        val (first, second) = UserContentStore.open(file, clock).use { store ->
            store.setlists.createSetlist(::defaultName) to store.setlists.createSetlist(::defaultName)
        }

        UserContentStore.open(file, clock).use { store -> store.setlists.addEntry(first, REPEATED_SONG_ID) }

        UserContentStore.open(file, clock).use { store ->
            val ids = store.setlists.getAll().first().map { it.id }
            assertEquals(listOf(first, second), ids)
        }
    }

    @Test
    fun anEntryForASongTheCatalogueNoLongerHasReadsAsUnresolved() = runBlocking {
        val id = UserContentStore.open(file).use { store ->
            store.setlists.createSetlistWithSong(MISSING_ID, ::defaultName).id
        }

        UserContentStore.open(file).use { store ->
            val entry = store.setlists.getEntries(id).first().single()
            assertEquals(MISSING_ID, entry.songId)
            assertNull(entry.song)
        }
    }

    @Test
    fun renamedReorderedAndRemovedEntriesSurviveARestartAndMarkTheSetlistUpdated() = runBlocking {
        val clock = StepClock()
        val id = UserContentStore.open(file, clock).use { store -> store.setlists.createSetlist(::defaultName) }
        UserContentStore.open(file, clock).use { store ->
            store.setlists.addEntry(id, REPEATED_SONG_ID)
            store.setlists.addEntry(id, REPEATED_SONG_ID)
            store.setlists.addEntry(id, OTHER_SONG_ID)
        }

        UserContentStore.open(file, clock).use { store ->
            val before = store.setlists.getSetlist(id).first()!!.updatedAt
            val entries = store.setlists.getEntries(id).first()
            store.setlists.rename(id, RENAMED)
            store.setlists.reorderEntries(id, listOf(entries[2].id, entries[0].id, entries[1].id))
            store.setlists.removeEntry(id, entries[0].id)
            // A later append still lands after the survivors, whatever position gaps the removal left.
            store.setlists.addEntry(id, REPEATED_SONG_ID)
            val after = store.setlists.getSetlist(id).first()!!.updatedAt
            assertTrue("editing should mark the Setlist updated", after > before)
        }

        UserContentStore.open(file, clock).use { store ->
            assertEquals(RENAMED, store.setlists.getSetlist(id).first()?.name)
            val entries = store.setlists.getEntries(id).first()
            assertEquals(listOf(OTHER_SONG_ID, REPEATED_SONG_ID, REPEATED_SONG_ID), entries.map { it.songId })
            assertEquals(entries.size, entries.map { it.id }.toSet().size)
        }
    }

    @Test
    fun deletingASetlistRemovesItAndItsEntries() = runBlocking {
        val id = UserContentStore.open(file).use { store ->
            store.setlists.createSetlistWithSong(REPEATED_SONG_ID, ::defaultName).id
        }

        UserContentStore.open(file).use { store -> store.setlists.delete(id) }

        UserContentStore.open(file).use { store ->
            assertNull(store.setlists.getSetlist(id).first())
            assertEquals(0, store.setlists.getEntries(id).first().size)
        }
        withConnection(file) { connection ->
            assertEquals(0L, connection.countOf("setlist_entry"))
        }
    }

    @Test
    fun entriesRepeatSongsAndGoAwayWithTheirSetlist() = runBlocking {
        val id = UserContentStore.open(file).use { store -> store.setlists.createSetlist(::defaultName) }

        withConnection(file) { connection ->
            connection.execSQL("PRAGMA foreign_keys = ON")
            connection.execSQL(
                "INSERT INTO setlist_entry (setlistId, songId, position) VALUES ($id, 7, 0), ($id, 7, 1)",
            )
            assertEquals(2L, connection.countOf("setlist_entry"))
            connection.execSQL("DELETE FROM setlist WHERE id = $id")
            assertEquals(0L, connection.countOf("setlist_entry"))
        }
    }

    private fun defaultName(number: Int) = "Setlist $number"

    private fun writeOfflineGamesDatabase(file: File) = withConnection(file) { connection ->
        OFFLINE_GAMES_SCHEMA.forEach(connection::execSQL)
        connection.execSQL("INSERT INTO favorite_song (id) VALUES ($SEEDED_SONG_ID)")
        connection.execSQL("INSERT INTO favorite_game (id) VALUES ($SEEDED_GAME_ID)")
        connection.execSQL("INSERT INTO favorite_composer (id) VALUES ($SEEDED_COMPOSER_ID)")
        connection.execSQL("INSERT INTO offline_song (id) VALUES ($SEEDED_SONG_ID)")
        connection.execSQL("INSERT INTO search_history_entry (query, timeMs) VALUES ('chrono', 1)")
        connection.execSQL("INSERT INTO alternate_setting (id, isAltSelected) VALUES ($SEEDED_SONG_ID, 1)")
        connection.execSQL("PRAGMA user_version = ${UserContentDatabaseVersions.ADDED_OFFLINE_GAMES}")
    }

    private fun userVersionOf(file: File): Int = withConnection(file) { connection ->
        connection.prepare("PRAGMA user_version").use {
            it.step()
            it.getLong(0).toInt()
        }
    }

    private fun SQLiteConnection.countOf(table: String): Long =
        prepare("SELECT COUNT(*) FROM $table").use {
            it.step()
            it.getLong(0)
        }

    private fun <T> withConnection(file: File, block: (SQLiteConnection) -> T): T {
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        return try {
            block(connection)
        } finally {
            connection.close()
        }
    }

    private companion object {
        const val SEEDED_SONG_ID = 7L
        const val SEEDED_GAME_ID = 8L
        const val SEEDED_COMPOSER_ID = 9L
        const val MISSING_ID = 404L
        const val REPEATED_SONG_ID = 11L
        const val OTHER_SONG_ID = 12L
        const val RENAMED = "Jazz Night"

        /** The schema Room wrote at [UserContentDatabaseVersions.ADDED_OFFLINE_GAMES], verbatim. */
        @Suppress("MaxLineLength")
        val OFFLINE_GAMES_SCHEMA = listOf(
            "CREATE TABLE IF NOT EXISTS `song_history_entry` (`songId` INTEGER NOT NULL, `timeMs` INTEGER NOT NULL, `id` INTEGER PRIMARY KEY AUTOINCREMENT)",
            "CREATE TABLE IF NOT EXISTS `game_play_count` (`id` INTEGER NOT NULL, `playCount` INTEGER NOT NULL, `mostRecentPlay` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `composer_play_count` (`id` INTEGER NOT NULL, `playCount` INTEGER NOT NULL, `mostRecentPlay` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `tag_value_play_count` (`id` INTEGER NOT NULL, `playCount` INTEGER NOT NULL, `mostRecentPlay` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `song_play_count` (`id` INTEGER NOT NULL, `playCount` INTEGER NOT NULL, `mostRecentPlay` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `search_history_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT, `query` TEXT NOT NULL, `timeMs` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `favorite_song` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `favorite_game` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `favorite_composer` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `offline_song` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `offline_composer` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `offline_game` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `alternate_setting` (`id` INTEGER NOT NULL, `isAltSelected` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'b12cf21065486e033c99c40c2242b037')",
        )
    }
}

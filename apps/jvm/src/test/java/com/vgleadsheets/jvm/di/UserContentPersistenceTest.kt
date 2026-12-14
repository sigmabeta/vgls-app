package com.vgleadsheets.jvm.di

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.vgleadsheets.database.android.UserContentDatabaseVersions
import com.vgleadsheets.model.RetainedSheet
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
        assertEquals(UserContentDatabaseVersions.ADDED_RETAINED_SHEETS, userVersionOf(file))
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
    fun aFailedFirstEntryLeavesNoOrphanSetlist() = runBlocking {
        UserContentStore.open(file).use { it.setlists.getAll().first() }
        withConnection(file) { connection ->
            connection.execSQL(
                "CREATE TRIGGER fail_setlist_entry BEFORE INSERT ON setlist_entry " +
                    "BEGIN SELECT RAISE(ABORT, 'entry write failed'); END",
            )
        }

        UserContentStore.open(file).use { store ->
            val result = runCatching { store.setlists.createSetlistWithSong(REPEATED_SONG_ID, ::defaultName) }
            assertTrue("the first entry write should fail", result.isFailure)
            assertEquals(emptySet<String>(), store.setlists.getAll().first().map { it.name }.toSet())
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

    @Test
    fun upgradingFromSetlistsKeepsSetlistsAndTheirEntriesAndKeepsNoneOffline() = runBlocking {
        writeSetlistsDatabase(file)

        UserContentStore.open(file).use { store ->
            assertEquals(listOf("Jam"), store.setlists.getAll().first().map { it.name })
            assertEquals(
                listOf(REPEATED_SONG_ID, REPEATED_SONG_ID, OTHER_SONG_ID),
                store.setlists.getEntries(SEEDED_SETLIST_ID).first().map { it.songId },
            )
            assertEquals(listOf(SEEDED_SONG_ID), store.database.favoriteSongDao().getAll().first().map { it.id })
            assertEquals(emptyList<Long>(), store.setlistOffline.getKept().first().map { it.setlistId })
        }
        assertEquals(UserContentDatabaseVersions.ADDED_RETAINED_SHEETS, userVersionOf(file))
    }

    @Test
    fun aSetlistKeptOfflineAndItsPausedStateSurviveARestart() = runBlocking {
        val (kept, other) = UserContentStore.open(file).use { store ->
            val kept = store.setlists.createSetlist(::defaultName)
            val other = store.setlists.createSetlist(::defaultName)
            store.setlists.addEntry(kept, REPEATED_SONG_ID)
            store.setlists.addEntry(kept, REPEATED_SONG_ID)
            store.setlistOffline.keep(kept)
            store.setlistOffline.keep(other)
            store.setlistOffline.setPaused(kept, paused = true)
            kept to other
        }

        UserContentStore.open(file).use { store ->
            val byId = store.setlistOffline.getKept().first().associateBy { it.setlistId }
            assertEquals(setOf(kept, other), byId.keys)
            assertEquals(true, byId.getValue(kept).paused)
            assertEquals(false, byId.getValue(other).paused)
            assertEquals(setOf(REPEATED_SONG_ID), byId.getValue(kept).unknownSongIds)
            store.setlistOffline.setPaused(kept, paused = false)
        }

        UserContentStore.open(file).use { store ->
            assertEquals(listOf(false, false), store.setlistOffline.getKept().first().map { it.paused })
        }
    }

    @Test
    fun keepingAKeptSetlistAgainLeavesItPaused() = runBlocking {
        UserContentStore.open(file).use { store ->
            val id = store.setlists.createSetlist(::defaultName)
            store.setlistOffline.keep(id)
            store.setlistOffline.setPaused(id, paused = true)

            store.setlistOffline.keep(id)

            assertEquals(listOf(true), store.setlistOffline.getKept().first().map { it.paused })
        }
    }

    @Test
    fun stoppingKeepingASetlistOfflineReleasesOnlyItsRequest() = runBlocking {
        val (released, kept) = UserContentStore.open(file).use { store ->
            val released = store.setlists.createSetlist(::defaultName)
            val kept = store.setlists.createSetlist(::defaultName)
            store.setlistOffline.keep(released)
            store.setlistOffline.keep(kept)
            store.setlistOffline.release(released)
            released to kept
        }

        UserContentStore.open(file).use { store ->
            assertEquals(listOf(kept), store.setlistOffline.getKept().first().map { it.setlistId })
            assertEquals(setOf(released, kept), store.setlists.getAll().first().map { it.id }.toSet())
        }
    }

    @Test
    fun deletingASetlistReleasesItsOfflineRequest() = runBlocking {
        val id = UserContentStore.open(file).use { store ->
            store.setlists.createSetlist(::defaultName).also { store.setlistOffline.keep(it) }
        }

        withConnection(file) { connection ->
            connection.execSQL("PRAGMA foreign_keys = ON")
            assertEquals(1L, connection.countOf("setlist_upkeep"))
            connection.execSQL("DELETE FROM setlist WHERE id = $id")
            assertEquals(0L, connection.countOf("setlist_upkeep"))
        }
    }

    @Test
    fun keepingASetlistThatWasJustDeletedKeepsNothing() = runBlocking {
        UserContentStore.open(file).use { store ->
            val id = store.setlists.createSetlist(::defaultName)
            store.setlists.delete(id)

            store.setlistOffline.keep(id)

            assertEquals(emptyList<Long>(), store.setlistOffline.getKept().first().map { it.setlistId })
        }
    }

    @Test
    fun upgradingFromSetlistUpkeepKeepsKeptSetlistsAndRetainsNoSheetsYet() = runBlocking {
        writeSetlistUpkeepDatabase(file)

        UserContentStore.open(file).use { store ->
            assertEquals(listOf("Jam"), store.setlists.getAll().first().map { it.name })
            val kept = store.setlistOffline.getKept().first().single()
            assertEquals(SEEDED_SETLIST_ID, kept.setlistId)
            assertEquals(true, kept.paused)
            assertEquals(setOf(REPEATED_SONG_ID, OTHER_SONG_ID), kept.unknownSongIds)
            assertEquals(listOf(SEEDED_SONG_ID), store.database.favoriteSongDao().getAll().first().map { it.id })
            assertEquals(emptyList<RetainedSheet>(), store.retainedSheets.getAll().first())
        }
        assertEquals(UserContentDatabaseVersions.ADDED_RETAINED_SHEETS, userVersionOf(file))
    }

    @Test
    fun theLastVerifiedCopyOfASheetSurvivesARestartOneRowPerPart() = runBlocking {
        val first = RetainedSheet(
            songId = REPEATED_SONG_ID,
            partApiId = "C",
            isAlternate = false,
            fileName = "Old",
            verifiedAt = 1,
            outdated = false,
        )
        UserContentStore.open(file).use { store ->
            store.retainedSheets.record(first)
            store.retainedSheets.record(first.copy(isAlternate = true))
            store.retainedSheets.record(first.copy(fileName = "New", verifiedAt = 2))
            store.retainedSheets.record(first.copy(songId = OTHER_SONG_ID))
            store.retainedSheets.markOutdated(listOf(REPEATED_SONG_ID))
        }

        UserContentStore.open(file).use { store ->
            assertEquals(
                setOf(
                    first.copy(fileName = "New", verifiedAt = 2, outdated = true),
                    first.copy(isAlternate = true, outdated = true),
                    first.copy(songId = OTHER_SONG_ID),
                ),
                store.retainedSheets.getAll().first().toSet(),
            )
            store.retainedSheets.remove(listOf(REPEATED_SONG_ID))
            assertEquals(listOf(OTHER_SONG_ID), store.retainedSheets.getAll().first().map { it.songId })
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

    private fun writeSetlistsDatabase(file: File) = withConnection(file) { connection ->
        OFFLINE_GAMES_SCHEMA.forEach(connection::execSQL)
        UserContentDatabaseVersions.ADD_SETLISTS_SQL.forEach(connection::execSQL)
        connection.execSQL("INSERT INTO favorite_song (id) VALUES ($SEEDED_SONG_ID)")
        connection.execSQL(
            "INSERT INTO setlist (id, name, createdAt, updatedAt) VALUES ($SEEDED_SETLIST_ID, 'Jam', 1, 1)",
        )
        connection.execSQL(
            "INSERT INTO setlist_entry (setlistId, songId, position) VALUES " +
                "($SEEDED_SETLIST_ID, $REPEATED_SONG_ID, 0), ($SEEDED_SETLIST_ID, $REPEATED_SONG_ID, 1), " +
                "($SEEDED_SETLIST_ID, $OTHER_SONG_ID, 2)",
        )
        connection.execSQL("PRAGMA user_version = ${UserContentDatabaseVersions.ADDED_SETLISTS}")
    }

    private fun writeSetlistUpkeepDatabase(file: File) = withConnection(file) { connection ->
        OFFLINE_GAMES_SCHEMA.forEach(connection::execSQL)
        UserContentDatabaseVersions.ADD_SETLISTS_SQL.forEach(connection::execSQL)
        UserContentDatabaseVersions.ADD_SETLIST_UPKEEP_SQL.forEach(connection::execSQL)
        connection.execSQL("INSERT INTO favorite_song (id) VALUES ($SEEDED_SONG_ID)")
        connection.execSQL(
            "INSERT INTO setlist (id, name, createdAt, updatedAt) VALUES ($SEEDED_SETLIST_ID, 'Jam', 1, 1)",
        )
        connection.execSQL(
            "INSERT INTO setlist_entry (setlistId, songId, position) VALUES " +
                "($SEEDED_SETLIST_ID, $REPEATED_SONG_ID, 0), ($SEEDED_SETLIST_ID, $OTHER_SONG_ID, 1)",
        )
        connection.execSQL(
            "INSERT INTO setlist_upkeep (setlistId, paused, requestedAt) VALUES ($SEEDED_SETLIST_ID, 1, 1)",
        )
        connection.execSQL("PRAGMA user_version = ${UserContentDatabaseVersions.ADDED_SETLIST_UPKEEP}")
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
        const val SEEDED_SETLIST_ID = 3L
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

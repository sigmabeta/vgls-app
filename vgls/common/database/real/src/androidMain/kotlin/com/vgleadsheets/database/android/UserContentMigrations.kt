package com.vgleadsheets.database.android

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object UserContentMigrations {
    object AddedOfflineSongs : Migration(
        UserContentDatabaseVersions.ORIGINAL,
        UserContentDatabaseVersions.ADDED_OFFLINE_SONGS
    ) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(AddedOfflineSqlStatements.CREATE_OFFLINE_SONGS)
        }
    }

    object AddedOfflineComposers : Migration(
        UserContentDatabaseVersions.ADDED_OFFLINE_SONGS,
        UserContentDatabaseVersions.ADDED_OFFLINE_COMPOSERS
    ) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(AddedOfflineSqlStatements.CREATE_OFFLINE_COMPOSERS)
        }
    }

    object AddedOfflineGames : Migration(
        UserContentDatabaseVersions.ADDED_OFFLINE_COMPOSERS,
        UserContentDatabaseVersions.ADDED_OFFLINE_GAMES
    ) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(AddedOfflineSqlStatements.CREATE_OFFLINE_GAMES)
        }
    }

    val AddedSetlists: Migration = sqlMigration(
        UserContentDatabaseVersions.ADDED_OFFLINE_GAMES,
        UserContentDatabaseVersions.ADDED_SETLISTS,
        UserContentDatabaseVersions.ADD_SETLISTS_SQL,
    )

    val AddedSetlistUpkeep: Migration = sqlMigration(
        UserContentDatabaseVersions.ADDED_SETLISTS,
        UserContentDatabaseVersions.ADDED_SETLIST_UPKEEP,
        UserContentDatabaseVersions.ADD_SETLIST_UPKEEP_SQL,
    )

    val AddedRetainedSheets: Migration = sqlMigration(
        UserContentDatabaseVersions.ADDED_SETLIST_UPKEEP,
        UserContentDatabaseVersions.ADDED_RETAINED_SHEETS,
        UserContentDatabaseVersions.ADD_RETAINED_SHEETS_SQL,
    )

    /** The migration from [from] to [to] that runs [sql], one statement at a time. */
    private fun sqlMigration(from: Int, to: Int, sql: List<String>): Migration = object : Migration(from, to) {
        override fun migrate(db: SupportSQLiteDatabase) = sql.forEach(db::execSQL)
    }

    @Suppress("MaxLineLength")
    private object AddedOfflineSqlStatements {
        // Copied from generated code in `UserContentDatabase_Impl.kt`
        const val CREATE_OFFLINE_SONGS = "CREATE TABLE IF NOT EXISTS `offline_song` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        const val CREATE_OFFLINE_COMPOSERS = "CREATE TABLE IF NOT EXISTS `offline_composer` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        const val CREATE_OFFLINE_GAMES = "CREATE TABLE IF NOT EXISTS `offline_game` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))"
    }
}

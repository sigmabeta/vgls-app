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

    object AddedSetlists : Migration(
        UserContentDatabaseVersions.ADDED_OFFLINE_GAMES,
        UserContentDatabaseVersions.ADDED_SETLISTS
    ) {
        override fun migrate(db: SupportSQLiteDatabase) {
            UserContentDatabaseVersions.ADD_SETLISTS_SQL.forEach(db::execSQL)
        }
    }

    object AddedSetlistUpkeep : Migration(
        UserContentDatabaseVersions.ADDED_SETLISTS,
        UserContentDatabaseVersions.ADDED_SETLIST_UPKEEP
    ) {
        override fun migrate(db: SupportSQLiteDatabase) {
            UserContentDatabaseVersions.ADD_SETLIST_UPKEEP_SQL.forEach(db::execSQL)
        }
    }

    object AddedRetainedSheets : Migration(
        UserContentDatabaseVersions.ADDED_SETLIST_UPKEEP,
        UserContentDatabaseVersions.ADDED_RETAINED_SHEETS
    ) {
        override fun migrate(db: SupportSQLiteDatabase) {
            UserContentDatabaseVersions.ADD_RETAINED_SHEETS_SQL.forEach(db::execSQL)
        }
    }

    @Suppress("MaxLineLength")
    private object AddedOfflineSqlStatements {
        // Copied from generated code in `UserContentDatabase_Impl.kt`
        const val CREATE_OFFLINE_SONGS = "CREATE TABLE IF NOT EXISTS `offline_song` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        const val CREATE_OFFLINE_COMPOSERS = "CREATE TABLE IF NOT EXISTS `offline_composer` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))"
        const val CREATE_OFFLINE_GAMES = "CREATE TABLE IF NOT EXISTS `offline_game` (`id` INTEGER NOT NULL, PRIMARY KEY(`id`))"
    }
}

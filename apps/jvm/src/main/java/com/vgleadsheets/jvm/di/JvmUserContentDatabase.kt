package com.vgleadsheets.jvm.di

import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.vgleadsheets.database.android.UserContentDatabase
import com.vgleadsheets.database.android.UserContentDatabaseVersions
import kotlinx.coroutines.Dispatchers
import java.io.File

/**
 * The desktop user-content database on the bundled SQLite driver. Desktop builds first created this
 * database at [UserContentDatabaseVersions.ADDED_OFFLINE_GAMES], so its [SQLiteConnection]
 * migrations start there; they run the same SQL as the android ones.
 */
object JvmUserContentDatabase {
    fun build(file: File): UserContentDatabase = Room
        .databaseBuilder<UserContentDatabase>(name = file.absolutePath)
        .setDriver(BundledSQLiteDriver())
        .addMigrations(AddedSetlists, AddedSetlistUpkeep, AddedRetainedSheets)
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()

    private object AddedSetlists : Migration(
        UserContentDatabaseVersions.ADDED_OFFLINE_GAMES,
        UserContentDatabaseVersions.ADDED_SETLISTS,
    ) {
        override fun migrate(connection: SQLiteConnection) {
            UserContentDatabaseVersions.ADD_SETLISTS_SQL.forEach(connection::execSQL)
        }
    }

    private object AddedSetlistUpkeep : Migration(
        UserContentDatabaseVersions.ADDED_SETLISTS,
        UserContentDatabaseVersions.ADDED_SETLIST_UPKEEP,
    ) {
        override fun migrate(connection: SQLiteConnection) {
            UserContentDatabaseVersions.ADD_SETLIST_UPKEEP_SQL.forEach(connection::execSQL)
        }
    }

    private object AddedRetainedSheets : Migration(
        UserContentDatabaseVersions.ADDED_SETLIST_UPKEEP,
        UserContentDatabaseVersions.ADDED_RETAINED_SHEETS,
    ) {
        override fun migrate(connection: SQLiteConnection) {
            UserContentDatabaseVersions.ADD_RETAINED_SHEETS_SQL.forEach(connection::execSQL)
        }
    }
}

package com.vgleadsheets.jvm.di

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import com.vgleadsheets.database.android.DatabaseVersions
import com.vgleadsheets.database.android.enitity.PendingSheetChangeEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The catalog database on disk, opened as the desktop app opens it. */
class CatalogDatabaseMigrationTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun upgradingFromComposerPhotosCreatesThePendingSheetChangeTable() {
        val dir = temp.newFolder("catalog")
        val fresh = JvmDatabaseModule.provideVglsDatabase(dir)
        runBlocking { fresh.songDao().getOneByIdOrNull(0) }
        fresh.close()
        val file = File(dir, "vgls-database")
        withConnection(file) { connection ->
            connection.execSQL("DROP TABLE `${PendingSheetChangeEntity.TABLE}`")
            connection.execSQL("PRAGMA user_version = ${DatabaseVersions.ADDED_COMPOSER_PHOTOS}")
        }

        val migrated = JvmDatabaseModule.provideVglsDatabase(dir)
        try {
            val pending = PendingSheetChangeEntity(
                committedAt = 123L,
                songId = 7L,
                beforeFileName = "Old",
                beforeHasVocals = false,
                beforeAltPageCount = 0,
                afterFileName = "New",
                afterHasVocals = true,
                afterAltPageCount = 2,
            )
            runBlocking { migrated.pendingSheetChangeDao().insert(listOf(pending)) }
            val rows = runBlocking { migrated.pendingSheetChangeDao().getAll() }
            assertEquals(listOf(pending.copy(id = 1)), rows)
        } finally {
            migrated.close()
        }
        assertEquals(DatabaseVersions.ADDED_PENDING_SHEET_CHANGES, userVersionOf(file))
    }

    private fun userVersionOf(file: File): Int = withConnection(file) { connection ->
        connection.prepare("PRAGMA user_version").use {
            it.step()
            it.getLong(0).toInt()
        }
    }

    private fun <T> withConnection(file: File, block: (SQLiteConnection) -> T): T {
        val connection = BundledSQLiteDriver().open(file.absolutePath)
        return try {
            block(connection)
        } finally {
            connection.close()
        }
    }
}

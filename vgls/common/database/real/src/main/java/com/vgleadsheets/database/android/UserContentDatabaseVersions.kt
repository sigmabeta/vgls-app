package com.vgleadsheets.database.android

object UserContentDatabaseVersions {
    const val ORIGINAL = 1
    const val ADDED_OFFLINE_SONGS = 2
    const val ADDED_OFFLINE_COMPOSERS = 3
    const val ADDED_OFFLINE_GAMES = 4

    /**
     *  - Added the "setlist" and "setlist_entry" tables.
     */
    const val ADDED_SETLISTS = 5

    /**
     * The tables added in [ADDED_SETLISTS], shared by the android and desktop migrations. Copied from
     * the generated `UserContentDatabase_Impl`, so a migrated database matches a fresh one.
     */
    @Suppress("MaxLineLength")
    val ADD_SETLISTS_SQL = listOf(
        "CREATE TABLE IF NOT EXISTS `setlist` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
        "CREATE TABLE IF NOT EXISTS `setlist_entry` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `setlistId` INTEGER NOT NULL, `songId` INTEGER NOT NULL, `position` INTEGER NOT NULL, FOREIGN KEY(`setlistId`) REFERENCES `setlist`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        "CREATE INDEX IF NOT EXISTS `index_setlist_entry_setlistId` ON `setlist_entry` (`setlistId`)",
    )

    /**
     *  - Added the "setlist_upkeep" table: the Setlists kept available offline.
     */
    const val ADDED_SETLIST_UPKEEP = 6

    /** The table added in [ADDED_SETLIST_UPKEEP], shared and copied as [ADD_SETLISTS_SQL] is. */
    @Suppress("MaxLineLength")
    val ADD_SETLIST_UPKEEP_SQL = listOf(
        "CREATE TABLE IF NOT EXISTS `setlist_upkeep` (`setlistId` INTEGER NOT NULL, `paused` INTEGER NOT NULL, `requestedAt` INTEGER NOT NULL, PRIMARY KEY(`setlistId`), FOREIGN KEY(`setlistId`) REFERENCES `setlist`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
    )

    /**
     *  - Added the "retained_sheet" table: the last verified copy of each kept Sheet.
     */
    const val ADDED_RETAINED_SHEETS = 7

    /** The table added in [ADDED_RETAINED_SHEETS], shared and copied as [ADD_SETLISTS_SQL] is. */
    @Suppress("MaxLineLength")
    val ADD_RETAINED_SHEETS_SQL = listOf(
        "CREATE TABLE IF NOT EXISTS `retained_sheet` (`songId` INTEGER NOT NULL, `partApiId` TEXT NOT NULL, `isAlternate` INTEGER NOT NULL, `fileName` TEXT NOT NULL, `verifiedAt` INTEGER NOT NULL, `outdated` INTEGER NOT NULL, PRIMARY KEY(`songId`, `partApiId`, `isAlternate`))",
    )
}

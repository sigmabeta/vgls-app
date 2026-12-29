package com.vgleadsheets.database.source

/**
 * The Tag Value play counts older versions stored. Nothing reads or adds to them any more: a catalog
 * update renumbers Tag Values, so counts are derived from the Songs' instead. The table stays, to
 * avoid a schema change, and is still emptied with the rest of the musician's usage.
 */
interface TagValuePlayCountDataSource {
    suspend fun nukeTable()
}

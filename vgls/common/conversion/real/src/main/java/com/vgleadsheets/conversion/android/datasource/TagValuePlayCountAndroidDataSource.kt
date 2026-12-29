package com.vgleadsheets.conversion.android.datasource

import com.vgleadsheets.database.android.dao.TagValuePlayCountRoomDao
import com.vgleadsheets.database.source.TagValuePlayCountDataSource

class TagValuePlayCountAndroidDataSource(
    private val roomImpl: TagValuePlayCountRoomDao,
) : TagValuePlayCountDataSource {
    override suspend fun nukeTable() = roomImpl.nukeTable()
}

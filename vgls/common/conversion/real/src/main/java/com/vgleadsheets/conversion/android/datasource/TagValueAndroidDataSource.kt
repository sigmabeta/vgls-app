package com.vgleadsheets.conversion.android.datasource

import com.vgleadsheets.conversion.android.AndroidDataSource
import com.vgleadsheets.conversion.android.converter.TagValueConverter
import com.vgleadsheets.conversion.mapListTo
import com.vgleadsheets.database.android.dao.TagValueRoomDao
import com.vgleadsheets.database.android.enitity.TagValueEntity
import com.vgleadsheets.database.android.join.SongTagValueJoin
import com.vgleadsheets.database.dao.TagValueDataSource
import com.vgleadsheets.model.relation.SongTagValueRelation
import com.vgleadsheets.model.tag.TagValue

class TagValueAndroidDataSource(
    private val convert: TagValueConverter,
    private val roomImpl: TagValueRoomDao,
) : AndroidDataSource<TagValueRoomDao, TagValue, TagValueEntity, TagValueConverter>(
    convert,
    roomImpl,
),
TagValueDataSource {
    override suspend fun insertRelations(relations: List<SongTagValueRelation>) = roomImpl.insertJoins(
            relations.map {
                SongTagValueJoin(
                    it.songId,
                    it.tagValueId
                )
            }
        )

    override suspend fun getRelationsForSongs(songIds: List<Long>) = songIds
        .chunked(MAX_IDS_PER_QUERY)
        .flatMap { ids -> roomImpl.getJoinsForSongs(ids) }
        .map { SongTagValueRelation(it.songId, it.tagValueId) }

    override fun getTagValuesForTagKey(tagKeyId: Long) = roomImpl
        .getForTagKey(tagKeyId)
        .mapListTo { convert.entityToModel(it) }

    override suspend fun getTagValuesForTagKeySync(tagKeyId: Long) = roomImpl
        .getForTagKeySync(tagKeyId)
        .map { convert.entityToModel(it) }

    override fun getTagValuesForSong(songId: Long) = roomImpl
        .getForSong(songId)
        .mapListTo { convert.entityToModel(it) }

    companion object {
        /** Below the 999 variables SQLite allows in one query on older Androids. */
        private const val MAX_IDS_PER_QUERY = 900
    }
}

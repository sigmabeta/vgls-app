package com.vgleadsheets.database.dao

import com.vgleadsheets.model.relation.SongTagValueRelation
import com.vgleadsheets.model.tag.TagValue
import kotlinx.coroutines.flow.Flow

interface TagValueDataSource : DataSource<TagValue> {
    suspend fun insertRelations(relations: List<SongTagValueRelation>)

    /**
     * Which Tag Values each of the Songs in [songIds] has, for any number of Songs. The ids are only
     * good for the catalog they were read from: an update numbers the Tag Values from 1 again, so the
     * same id then usually means a different one. An update landing during the read can mix the two.
     */
    suspend fun getRelationsForSongs(songIds: List<Long>): List<SongTagValueRelation>

    fun getTagValuesForTagKey(tagKeyId: Long): Flow<List<TagValue>>

    suspend fun getTagValuesForTagKeySync(tagKeyId: Long): List<TagValue>

    fun getTagValuesForSong(songId: Long): Flow<List<TagValue>>
}

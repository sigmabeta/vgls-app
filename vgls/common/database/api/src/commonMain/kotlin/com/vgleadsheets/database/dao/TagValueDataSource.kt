package com.vgleadsheets.database.dao

import com.vgleadsheets.model.relation.SongTagValueRelation
import com.vgleadsheets.model.tag.TagValue
import kotlinx.coroutines.flow.Flow

interface TagValueDataSource : DataSource<TagValue> {
    suspend fun insertRelations(relations: List<SongTagValueRelation>)

    /**
     * Which Tag Values each of the Songs in [songIds] has, for any number of Songs. Read in several
     * steps, so a catalog update landing meanwhile can leave relations to Tag Values from before it.
     */
    suspend fun getRelationsForSongs(songIds: List<Long>): List<SongTagValueRelation>

    fun getTagValuesForTagKey(tagKeyId: Long): Flow<List<TagValue>>

    suspend fun getTagValuesForTagKeySync(tagKeyId: Long): List<TagValue>

    fun getTagValuesForSong(songId: Long): Flow<List<TagValue>>
}

package com.vgleadsheets.repository

import com.vgleadsheets.model.tag.TagKey
import com.vgleadsheets.model.tag.TagValue
import kotlinx.coroutines.flow.Flow

/** The catalog's Tag Keys and their Tag Values. Tag Keys come with their values filled in. */
interface TagRepository {
    fun getAllTagKeys(): Flow<List<TagKey>>

    /** Every Tag Key except the difficulty ones. */
    fun getDetailTagKeys(): Flow<List<TagKey>>

    /** Only the difficulty Tag Keys. */
    fun getDifficultyTagKeys(): Flow<List<TagKey>>

    fun getTagValuesForTagKey(tagKeyId: Long): Flow<List<TagValue>>

    suspend fun getTagValuesForTagKeySync(tagKeyId: Long): List<TagValue>

    fun getTagValuesForSong(songId: Long): Flow<List<TagValue>>

    fun getTagKey(tagKeyId: Long): Flow<TagKey>

    fun getTagValue(tagValueId: Long): Flow<TagValue>

    /** The id of the "Date Published" Tag Key, or null while the catalog has none. */
    fun getIdOfPublishDateTagKey(): Flow<Long?>
}

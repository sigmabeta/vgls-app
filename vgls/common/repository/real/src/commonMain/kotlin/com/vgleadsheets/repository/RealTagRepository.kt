package com.vgleadsheets.repository

import com.vgleadsheets.conversion.mapListTo
import com.vgleadsheets.database.dao.TagKeyDataSource
import com.vgleadsheets.database.dao.TagValueDataSource
import kotlinx.coroutines.flow.map

class RealTagRepository(
    private val tagKeyDataSource: TagKeyDataSource,
    private val tagValueDataSource: TagValueDataSource,
) : TagRepository {
    override fun getAllTagKeys() = tagKeyDataSource
        .getAll()
        .mapListTo { tagKey ->
            tagKey.copy(
                values = getTagValuesForTagKeySync(tagKeyId = tagKey.id)
            )
        }

    override fun getDetailTagKeys() = tagKeyDataSource
        .getAll()
        .mapListTo { tagKey ->
            tagKey.copy(
                values = getTagValuesForTagKeySync(tagKeyId = tagKey.id)
            )
        }
        .map { list ->
            list.filter { !(it.isDifficultyTag() ?: false) }
        }

    override fun getDifficultyTagKeys() = tagKeyDataSource
        .getAll()
        .mapListTo { tagKey ->
            tagKey.copy(
                values = getTagValuesForTagKeySync(tagKeyId = tagKey.id)
            )
        }
        .map { list ->
            list.filter { it.isDifficultyTag() ?: false }
        }

    override fun getTagValuesForTagKey(tagKeyId: Long) = tagValueDataSource
        .getTagValuesForTagKey(tagKeyId)

    override suspend fun getTagValuesForTagKeySync(tagKeyId: Long) = tagValueDataSource
        .getTagValuesForTagKeySync(tagKeyId)

    override fun getTagValuesForSong(songId: Long) = tagValueDataSource
        .getTagValuesForSong(songId)

    override fun getTagKey(tagKeyId: Long) = tagKeyDataSource
        .getOneById(tagKeyId)

    override fun getTagValue(tagValueId: Long) = tagValueDataSource
        .getOneById(tagValueId)

    override fun getIdOfPublishDateTagKey() = tagKeyDataSource
        .getAll()
        .map { list ->
            list.firstOrNull {
                it.name == TAG_NAME_DATE_PUBLISHED
            }
        }
        .map { it?.id }

    companion object {
        const val TAG_NAME_DATE_PUBLISHED = "Date Published"
    }
}

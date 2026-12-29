package com.vgleadsheets.repository

import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.DataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongDataSource
import net.sigmabeta.sage.logging.Hatchet
import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import java.util.Random
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.take

class RealRandomRepository(
    private val songDataSource: SongDataSource,
    private val composerDataSource: ComposerDataSource,
    private val gameDataSource: GameDataSource,
    private val hatchet: Hatchet,
) : RandomRepository {
    private val random = Random()

    override fun getRandomSong(seed: Long?) = songDataSource
        .getHighestId()
        .take(1)
        .map { limit -> if (limit <= 0) null else randomSongHelper(limit, seed) }
        .filterNotNull()

    override fun getRandomSongs(count: Int, seed: Long?) = songDataSource
        .getHighestId()
        .map { limit ->
            if (limit <= 0) {
                return@map emptyList()
            }

            List(count) { index ->
                randomSongHelper(limit, seed?.plus(index.toLong()))
            }.distinctBy { it.id }
        }

    override fun getRandomComposer(seed: Long?) = composerDataSource
        .getHighestId()
        .take(1)
        .map { limit ->
            if (limit <= 0) {
                return@map null
            }
            var randomComposer: Composer? = null
            val rng = getRng(seed)
            while (randomComposer == null) {
                val randomId = rng
                    .nextInt(limit.toInt())
                    .toLong()

                randomComposer = composerDataSource.getItem(TYPE_COMPOSER, randomId)
            }
            randomComposer
        }
        .filterNotNull()

    override fun getRandomGame(seed: Long?) = gameDataSource
        .getHighestId()
        .take(1)
        .map { limit ->
            if (limit <= 0) {
                return@map null
            }
            var randomGame: Game? = null
            val rng = getRng(seed)

            while (randomGame == null) {
                val randomId = rng
                    .nextInt(limit.toInt())
                    .toLong()

                randomGame = gameDataSource.getItem(TYPE_GAME, randomId)
            }
            randomGame
        }
        .filterNotNull()

    private suspend fun randomSongHelper(limit: Long, seed: Long?): Song {
        val rng = getRng(seed)
        var randomSong: Song? = null
        while (randomSong == null) {
            val randomId = rng
                .nextInt(limit.toInt())
                .toLong()

            randomSong = songDataSource.getItem(TYPE_SONG, randomId)
        }
        return randomSong
    }

    private suspend fun <ModelType> DataSource<ModelType>.getItem(type: String, id: Long) = getOneById(id)
        .catch { ex -> hatchet.w("Error retrieving random $type with id $id; ${ex.message}") }
        .firstOrNull()

    private fun getRng(seed: Long?) = if (seed != null) {
        Random(seed)
    } else {
        random
    }

    companion object {
        private const val TYPE_SONG = "song"
        private const val TYPE_GAME = "game"
        private const val TYPE_COMPOSER = "composer"
    }
}

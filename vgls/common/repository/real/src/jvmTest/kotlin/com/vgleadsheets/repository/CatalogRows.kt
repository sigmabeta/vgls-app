package com.vgleadsheets.repository

import com.vgleadsheets.database.dao.DataSource
import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import com.vgleadsheets.testing.stub

/** A catalog table holding only [rows]: like Room, it fails a lookup that must find a row and doesn't. */
internal inline fun <reified SourceType : DataSource<ModelType>, ModelType> catalogOf(
    rows: Map<Long, ModelType>,
    vararg handlers: Pair<String, (Array<Any?>) -> Any?>,
): SourceType = stub(
    "getOneByIdOrNull" to { args -> rows[args[0] as Long] },
    "getOneByIdSync" to { args -> rows[args[0] as Long] ?: error("The query result was empty") },
    *handlers,
)

internal fun songs(vararg ids: Long) = ids.associateWith { id ->
    Song(
        id = id,
        name = "Song $id",
        filename = "Game - Song $id",
        gameId = 1L,
        gameName = "Game",
        game = null,
        hasVocals = false,
        pageCount = 1,
        altPageCount = 0,
        lyricPageCount = 0,
        composers = null,
        playCount = 0,
        isFavorite = false,
        isAvailableOffline = false,
        isAltSelected = false,
        lastModifiedOnServer = 0L,
        lastDownloaded = 0L,
    )
}

internal fun games(vararg ids: Long) = ids.associateWith { id ->
    Game(
        id = id,
        name = "Game $id",
        songs = null,
        hasVocalSongs = false,
        songCount = 1,
        photoUrl = null,
        sheetsPlayed = 0,
        isFavorite = false,
        isAvailableOffline = false,
    )
}

internal fun composers(vararg ids: Long) = ids.associateWith { id ->
    Composer(
        id = id,
        name = "Composer $id",
        songs = null,
        songCount = 1,
        photoUrl = null,
        hasVocalSongs = false,
        sheetsPlayed = 0,
        isFavorite = false,
        isAvailableOffline = false,
    )
}

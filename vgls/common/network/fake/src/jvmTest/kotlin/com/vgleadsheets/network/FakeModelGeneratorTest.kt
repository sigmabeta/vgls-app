package com.vgleadsheets.network

import net.sigmabeta.sage.logging.BasicHatchet
import net.sigmabeta.sage.ui.StringGenerator
import java.util.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FakeModelGeneratorTest {
    @Test
    fun everyFakeItemHasAnIdFromOneAndItsReferencesResolve() {
        val seed = 12345L
        val generator = FakeModelGenerator(
            random = Random(seed),
            seed = seed,
            stringGenerator = StringGenerator(Random(seed)),
            hatchet = BasicHatchet(),
        )
        val games = generator.possibleGames.orEmpty()
        val songs = generator.possibleSongs.orEmpty()
        val composers = generator.possibleComposers.orEmpty()

        assertTrue(games.isNotEmpty(), "no games generated")
        assertTrue(songs.isNotEmpty(), "no songs generated")
        assertTrue(composers.isNotEmpty(), "no composers generated")

        assertTrue(games.all { it.game_id >= 1 }, "game ids: ${games.map { it.game_id }}")
        assertTrue(songs.all { it.id >= 1 }, "song ids: ${songs.map { it.id }}")
        assertTrue(composers.all { it.composer_id >= 1 }, "composer ids: ${composers.map { it.composer_id }}")
        assertEquals(games.size, games.map { it.game_id }.distinct().size, "duplicate game ids")
        assertEquals(songs.size, songs.map { it.id }.distinct().size, "duplicate song ids")
        assertEquals(composers.size, composers.map { it.composer_id }.distinct().size, "duplicate composer ids")

        val songsById = songs.associateBy { it.id }
        val composersById = composers.associateBy { it.composer_id }
        games.flatMap { it.songs }.forEach { song ->
            assertEquals(song, songsById[song.id], "game song ${song.id} is not one of the generated songs")
        }
        songs.forEach { song ->
            song.composers.forEach { composer ->
                assertEquals(
                    composer,
                    composersById[composer.composer_id],
                    "song ${song.id} references unknown composer ${composer.composer_id}",
                )
            }
        }
    }
}

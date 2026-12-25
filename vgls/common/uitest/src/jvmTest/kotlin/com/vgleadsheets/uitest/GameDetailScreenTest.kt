package com.vgleadsheets.uitest

import com.vgleadsheets.uitest.harness.createTestAppGraph
import kotlin.test.Test

/** A game's detail screen, opened straight from an app link naming the game. */
class GameDetailScreenTest {
    @Test
    fun gameDetailScreen_doesntCrash() {
        val graph = createTestAppGraph()
        val game = graph.fakeDigest().games.first { it.game_name == GAME }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://games/${game.game_id}") {
            awaitRoute("games/${game.game_id}")
            assertExistsWhenShown(GAME)
        }
    }

    private companion object {
        const val GAME = "A Curabitur Hendrerit"
    }
}

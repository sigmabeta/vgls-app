package com.vgleadsheets.uitest

import com.vgleadsheets.uitest.harness.createTestAppGraph
import kotlin.test.Test

/** A song's detail screen, opened straight from an app link naming the song. */
class SongDetailScreenTest {
    @Test
    fun songDetailScreen_doesntCrash() {
        val graph = createTestAppGraph()
        val song = graph.fakeSongs().first { it.name == SONG }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://songs/${song.id}") {
            awaitRoute("songs/${song.id}")
            assertExistsWhenShown(SONG)
        }
    }

    private companion object {
        const val SONG = "Amet"
    }
}

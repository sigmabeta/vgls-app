package com.vgleadsheets.uitest

import com.vgleadsheets.uitest.harness.createTestAppGraph
import kotlin.test.Test

/** A composer's detail screen, opened straight from an app link naming the composer. */
class ComposerDetailScreenTest {
    @Test
    fun composerDetailScreen_doesntCrash() {
        val graph = createTestAppGraph()
        val composer = graph.fakeDigest().composers.first { it.composer_name == COMPOSER }
        runVglsUiTest(graph = graph, launchLink = "vgleadsheets://composers/${composer.composer_id}") {
            awaitRoute("composers/${composer.composer_id}")
            assertExistsWhenShown(COMPOSER)
        }
    }

    private companion object {
        const val COMPOSER = "Alona Franco"
    }
}

package com.vgleadsheets.ui.viewer

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import com.vgleadsheets.model.Song
import com.vgleadsheets.model.setlist.SetlistEntry
import com.vgleadsheets.pdf.LocalSheetDecoderSource
import kotlinx.collections.immutable.persistentMapOf
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.pdf.DocumentRegionDecoder
import net.sigmabeta.sage.pdf.DocumentRegionDecoderSource
import net.sigmabeta.sage.ui.MapStringProvider
import net.sigmabeta.sage.ui.composables.LocalSageStringProvider
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Setlist reader's strip saves its Focused page; restored after the process was killed, it tells
 * the new reader where it is, whose place in the Setlist is back on the tapped entry.
 */
@OptIn(ExperimentalTestApi::class)
class SetlistStripRestoreTest {
    private fun song(id: Long) = Song(
        id = id,
        name = "Song $id",
        filename = "Game - Song $id",
        gameId = 2L,
        gameName = "Game",
        game = null,
        hasVocals = false,
        pageCount = 1,
        altPageCount = 1,
        lyricPageCount = 1,
        composers = null,
        playCount = 0,
        isFavorite = false,
        isAvailableOffline = false,
        isAltSelected = false,
        lastModifiedOnServer = 0L,
        lastDownloaded = 0L,
    )

    @Test
    fun aRestoredStripReportsTheEntryItWasOn() = runComposeUiTest {
        val entries = listOf(1L, 2L).mapIndexed { index, id ->
            SetlistEntry(id = id * 10, songId = id, position = index, song = song(id))
        }
        // The reader as a new view-model has it: on the tapped entry, wherever the strip goes.
        val state = ViewerState(
            song = LCE.Content(song(1)),
            partApiId = "C",
            isAltSelected = LCE.Content(false),
            setlist = SetlistCursor.over(entries, entryId = 10L),
            alternates = persistentMapOf(1L to false, 2L to false),
        )
        val sent = mutableListOf<SageAction>()
        val sink = object : ActionSink {
            override fun sendAction(action: SageAction) {
                sent += action
            }
        }
        var registry by mutableStateOf(SaveableStateRegistry(null) { true })
        var shown by mutableStateOf(true)
        setContent {
            CompositionLocalProvider(
                LocalSaveableStateRegistry provides registry,
                LocalSheetDecoderSource provides FlatSource,
                LocalSageStringProvider provides MapStringProvider(emptyMap()) { it.toString() },
            ) {
                if (shown) ViewerScreen(state, sink, showDebug = false, modifier = Modifier)
            }
        }
        val strip = onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange))
        waitUntil { sent.contains(Action.EntryFocused(10L, 0)) || canTurnForward() }
        strip.performKeyInput { pressKey(Key.DirectionRight) }
        waitUntil { sent.contains(Action.EntryFocused(20L, 0)) }
        sent.clear()

        // What a killed process leaves: the saved state, then the screen built again over it.
        runOnIdle {
            registry = SaveableStateRegistry(registry.performSave()) { true }
            shown = false
        }
        waitForIdle()
        runOnIdle { shown = true }

        waitUntil { sent.filterIsInstance<Action.EntryFocused>().isNotEmpty() }
        assertEquals(listOf(Action.EntryFocused(20L, 0)), sent.filterIsInstance<Action.EntryFocused>())
    }

    /** True once the strip is laid out with somewhere to Turn to. */
    private fun androidx.compose.ui.test.ComposeUiTest.canTurnForward(): Boolean {
        val range = onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange))
            .fetchSemanticsNodes().singleOrNull()?.config?.get(SemanticsProperties.HorizontalScrollAxisRange)
        return range != null && range.maxValue() > 0f
    }

    /** Every Sheet as one flat-colour letter-size Page. */
    private object FlatSource : DocumentRegionDecoderSource {
        override suspend fun open(config: net.sigmabeta.sage.pdf.PdfConfigById): DocumentRegionDecoder = object :
            DocumentRegionDecoder {
            override val pageCount = 1
            override val pageAspectRatio = PAGE_WIDTH / PAGE_HEIGHT.toFloat()
            override val imageSize = IntSize(PAGE_WIDTH, PAGE_HEIGHT)

            override suspend fun decodeRegion(region: IntRect, sampleSize: Int): ImageBitmap {
                val bitmap = ImageBitmap(maxOf(1, region.width / sampleSize), maxOf(1, region.height / sampleSize))
                Canvas(bitmap).drawRect(
                    Rect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat()),
                    Paint().apply { color = Color.LightGray },
                )
                return bitmap
            }

            override fun close() = Unit
        }

        private const val PAGE_WIDTH = 612
        private const val PAGE_HEIGHT = 792
    }
}

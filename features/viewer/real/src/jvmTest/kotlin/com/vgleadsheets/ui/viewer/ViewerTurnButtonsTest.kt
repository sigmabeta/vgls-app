package com.vgleadsheets.ui.viewer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.v2.runComposeUiTest
import com.vgleadsheets.strings.loadVglsStrings
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.runBlocking
import net.sigmabeta.sage.images.PdfSize
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.ui.MapStringProvider
import net.sigmabeta.sage.ui.composables.LocalSageStringProvider
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class ViewerTurnButtonsTest {
    @Test
    fun `both turn buttons have their descriptions`() = runComposeUiTest {
        val strings = runBlocking { loadVglsStrings() }
        val sheet = ViewerSheet(
            config = PdfConfigById(documentId = 1, pageNumber = null, isAltSelected = false, pdfSize = PdfSize.FILL),
            partApiId = "C",
            title = "Song",
            gameName = "Game",
            composers = persistentListOf(),
            pageCount = 2,
        )

        setContent {
            CompositionLocalProvider(LocalSageStringProvider provides MapStringProvider(strings)) {
                Box { PreviewStrip(sheet, ViewerState(), Modifier.fillMaxSize()) }
            }
        }

        onNodeWithContentDescription("Previous page").assertExists()
        onNodeWithContentDescription("Next page").assertExists()
    }
}

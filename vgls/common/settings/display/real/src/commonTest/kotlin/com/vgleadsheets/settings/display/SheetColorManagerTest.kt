package com.vgleadsheets.settings.display

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.testing.FakeStorage
import net.sigmabeta.sage.ui.paper.PagePaper
import kotlin.test.Test
import kotlin.test.assertEquals

class SheetColorManagerTest {
    private val key = "setting.display.sheet_color"

    // The texts every released version wrote, spelled out so that renaming a PagePaper entry fails here.
    private val stored = mapOf("LIGHT" to PagePaper.LIGHT, "DARK" to PagePaper.DARK, "GENTLE" to PagePaper.GENTLE)

    @Test
    fun `every colour an older version stored is still the colour`() = runTest {
        stored.forEach { (text, paper) ->
            val manager = SheetColorManager(FakeStorage(mapOf(key to text)))
            assertEquals(paper, manager.sheetColorModeFlow().first(), text)
        }
    }

    @Test
    fun `a chosen colour is stored under the original key and text`() = runTest {
        stored.forEach { (text, paper) ->
            val storage = FakeStorage()
            SheetColorManager(storage).setSheetColorMode(paper)
            assertEquals(text, storage.raw(key))
        }
    }

    @Test
    fun `a missing or unknown value reads as light`() = runTest {
        assertEquals(PagePaper.LIGHT, SheetColorManager(FakeStorage()).sheetColorModeFlow().first())
        listOf("", "dark", "SEPIA").forEach { text ->
            val manager = SheetColorManager(FakeStorage(mapOf(key to text)))
            assertEquals(PagePaper.LIGHT, manager.sheetColorModeFlow().first(), "'$text'")
        }
    }
}

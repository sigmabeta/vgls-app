package com.vgleadsheets.settings.display

import kotlinx.coroutines.flow.map
import net.sigmabeta.sage.storage.common.Storage
import net.sigmabeta.sage.ui.paper.PagePaper

class SheetColorManager(
    private val storage: Storage
) {
    fun setSheetColorMode(mode: PagePaper) {
        storage.saveString(SETTING_SHEET_COLOR, mode.name)
    }

    fun sheetColorModeFlow() = storage.savedStringFlow(SETTING_SHEET_COLOR)
        .map { stored ->
            PagePaper.entries.firstOrNull { it.name == stored } ?: PagePaper.LIGHT
        }

    companion object {
        private const val SETTING_SHEET_COLOR = "setting.display.sheet_color"
    }
}

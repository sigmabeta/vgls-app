package com.vgleadsheets.settings.display

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.settings.ThemeMode
import net.sigmabeta.sage.testing.FakeStorage
import kotlin.test.Test
import kotlin.test.assertEquals

class VglsGeneralSettingsTest {
    @Test
    fun `every theme an older version stored is still the theme`() = runTest {
        // The texts older versions wrote, spelled out so that renaming a ThemeMode entry fails here.
        val stored = mapOf("LIGHT" to ThemeMode.LIGHT, "DARK" to ThemeMode.DARK, "SYSTEM" to ThemeMode.SYSTEM)

        stored.forEach { (text, mode) ->
            val storage = FakeStorage(mapOf("setting.display.theme" to text))

            assertEquals(mode, vglsGeneralSettingsManager(storage).getThemeMode().first(), text)
            assertEquals(text, storage.raw("setting.general.theme"), text)
        }
    }
}

package com.vgleadsheets.settings.display

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.settings.ThemeMode
import net.sigmabeta.sage.testing.FakeStorage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ThemeSettingsMigrationTest {
    @Test
    fun `a legacy choice is copied once to the shared theme setting`() = runTest {
        ThemeMode.entries.forEach { mode ->
            val storage = FakeStorage(mapOf("setting.display.theme" to mode.name))
            ThemeSettingsMigration(storage, GeneralSettingsManager(storage)).migrateIfNeeded()
            assertEquals(mode.name, storage.raw("setting.general.theme"), mode.name)
            assertEquals(mode, GeneralSettingsManager(storage).getThemeMode().first(), mode.name)
        }
    }

    @Test
    fun `the shared theme setting is not overwritten when already set`() = runTest {
        val storage = FakeStorage(
            mapOf(
                "setting.display.theme" to "DARK",
                "setting.general.theme" to "LIGHT",
            ),
        )

        ThemeSettingsMigration(storage, GeneralSettingsManager(storage)).migrateIfNeeded()

        assertEquals("LIGHT", storage.raw("setting.general.theme"))
    }

    @Test
    fun `a blank shared theme setting counts as unset and receives the legacy choice`() = runTest {
        val storage = FakeStorage(
            mapOf(
                "setting.display.theme" to "DARK",
                "setting.general.theme" to " ",
            ),
        )

        ThemeSettingsMigration(storage, GeneralSettingsManager(storage)).migrateIfNeeded()

        assertEquals("DARK", storage.raw("setting.general.theme"))
    }

    @Test
    fun `a missing legacy choice or unrecognised legacy text is not copied`() = runTest {
        listOf(null, "", "light", "Dark", "AUTO").forEach { legacy ->
            val storage = if (legacy == null) {
                FakeStorage()
            } else {
                FakeStorage(mapOf("setting.display.theme" to legacy))
            }

            ThemeSettingsMigration(storage, GeneralSettingsManager(storage)).migrateIfNeeded()

            assertNull(storage.raw("setting.general.theme"), "'$legacy'")
        }
    }
}

package com.vgleadsheets.settings.display

import kotlinx.coroutines.flow.first
import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.settings.ThemeMode
import net.sigmabeta.sage.storage.common.Storage

/**
 * Copies the app's legacy theme choice (`setting.display.theme`) into SAGE's shared theme setting
 * (`setting.general.theme`) once, when the shared setting has not been written yet.
 */
class ThemeSettingsMigration(
    private val storage: Storage,
    private val generalSettingsManager: GeneralSettingsManager,
) {
    suspend fun migrateIfNeeded() {
        val current = storage.savedStringFlow(SETTING_THEME_MODE).first()
        if (!current.isNullOrBlank()) return

        val legacy = storage.savedStringFlow(LEGACY_SETTING_THEME_MODE).first()
        val mode = ThemeMode.entries.firstOrNull { it.name == legacy } ?: return
        generalSettingsManager.setThemeMode(mode)
    }

    private companion object {
        // Must match GeneralSettingsManager's private theme key; a shared migration helper is planned in SAGE.
        const val SETTING_THEME_MODE = "setting.general.theme"
        const val LEGACY_SETTING_THEME_MODE = "setting.display.theme"
    }
}

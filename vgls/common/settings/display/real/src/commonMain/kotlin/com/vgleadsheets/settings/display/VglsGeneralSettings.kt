package com.vgleadsheets.settings.display

import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.settings.migratedGeneralSettingsManager
import net.sigmabeta.sage.storage.common.Storage

private const val LEGACY_SETTING_THEME_MODE = "setting.display.theme"

/**
 * The app's [GeneralSettingsManager]: SAGE's, which copies the theme chosen in an app version that stored it under
 * `setting.display.theme` into the shared theme setting when it is first read. Every graph provides this one, so
 * no reader misses the old choice.
 */
fun vglsGeneralSettingsManager(storage: Storage): GeneralSettingsManager =
    migratedGeneralSettingsManager(storage, legacyThemeKey = LEGACY_SETTING_THEME_MODE)

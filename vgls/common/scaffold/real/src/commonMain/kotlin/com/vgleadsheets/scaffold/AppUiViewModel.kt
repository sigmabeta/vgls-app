package com.vgleadsheets.scaffold

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vgleadsheets.model.SheetColorMode
import com.vgleadsheets.settings.display.SheetColorManager
import com.vgleadsheets.settings.display.ThemeSettingsMigration
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.settings.ThemeMode
import net.sigmabeta.sage.storage.common.Storage

/**
 * Exposes the shell-wide display settings as hot [StateFlow]s for the app root to apply: the shared
 * SAGE theme drives `AppTheme`, and the sheet color scheme is provided via
 * [com.vgleadsheets.ui.theme.LocalSheetColorMode]. Lives at the shell (not a feature) because every
 * screen reads them.
 */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
class AppUiViewModel(
    sheetColorManager: SheetColorManager,
    generalSettingsManager: GeneralSettingsManager,
    storage: Storage,
    dispatchers: SageDispatchers,
) : ViewModel() {
    val themeMode: StateFlow<ThemeMode> = generalSettingsManager.getThemeMode()
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.DEFAULT)

    val sheetColorMode: StateFlow<SheetColorMode> = sheetColorManager.sheetColorModeFlow()
        .stateIn(viewModelScope, SharingStarted.Eagerly, SheetColorMode.LIGHT)

    init {
        viewModelScope.launch(dispatchers.disk) {
            ThemeSettingsMigration(storage, generalSettingsManager).migrateIfNeeded()
        }
    }
}

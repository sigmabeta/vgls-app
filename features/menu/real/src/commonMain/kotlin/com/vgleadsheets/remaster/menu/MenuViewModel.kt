package com.vgleadsheets.remaster.menu

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.vgleadsheets.appcomm.VglsEvent
import com.vgleadsheets.model.SheetColorMode
import com.vgleadsheets.nav.Destination
import com.vgleadsheets.offline.OfflineWorkScheduler
import com.vgleadsheets.repository.DbUpdater
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.repository.history.UserContentGenerator
import com.vgleadsheets.repository.history.UserContentMigrator
import com.vgleadsheets.settings.display.SheetColorManager
import com.vgleadsheets.settings.display.SheetScrollManager
import com.vgleadsheets.strings.VglsStringId
import com.vgleadsheets.telemetry.VglsSetting
import com.vgleadsheets.telemetry.VglsTelemetryAction
import com.vgleadsheets.viewmodel.VglsScreenEvents
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import net.sigmabeta.sage.analytics.Analytics
import net.sigmabeta.sage.analytics.AnalyticsScreen
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.EventSink
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.settings.DebugSettingsManager
import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.telemetry.Telemetry
import net.sigmabeta.sage.telemetry.TelemetryConsent
import net.sigmabeta.sage.telemetry.TelemetryDetail
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.ui.settings.SageSettingsAction
import net.sigmabeta.sage.ui.settings.SageSettingsState
import net.sigmabeta.sage.ui.settings.SageSettingsViewModel
import net.sigmabeta.sage.ui.settings.SageTelemetrySetting

@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
class MenuViewModel(
    stringProvider: StringProvider,
    override val analytics: Analytics,
    private val hatchet: Hatchet,
    dispatchers: SageDispatchers,
    private val eventDispatcher: EventDispatcher,
    private val dbUpdater: DbUpdater,
    private val songHistoryRepository: SongHistoryRepository,
    private val generalSettingsManager: GeneralSettingsManager,
    private val debugSettingsManager: DebugSettingsManager,
    private val sheetColorManager: SheetColorManager,
    private val sheetScrollManager: SheetScrollManager,
    private val userContentGenerator: UserContentGenerator,
    private val userContentMigrator: UserContentMigrator,
    private val appInfo: AppInfo,
    private val offlineWorkScheduler: OfflineWorkScheduler,
    private val telemetry: Telemetry,
    telemetryConsent: TelemetryConsent,
) : SageSettingsViewModel<State>(
    stringProvider = stringProvider,
    dispatchers = dispatchers,
    generalSettingsManager = generalSettingsManager,
    debugSettingsManager = debugSettingsManager,
    appInfo = appInfo,
    contributionOf = menuContributionOf,
    initialAppState = State(appInfo = appInfo),
    telemetrySetting = SageTelemetrySetting(telemetryConsent, VglsStringId.SETTINGS_CAPTION_TELEMETRY),
),
    EventSink {
    override val screenIdentifier = AnalyticsScreen.SETTINGS

    /** Each setting as last loaded or picked: a second tap on the same value is no change. */
    private val currentSettings = mutableMapOf<VglsSetting, Any>()

    private val screenEvents by lazy {
        VglsScreenEvents(
            owner = this,
            dispatchers = dispatchers,
            eventDispatcher = eventDispatcher,
            hatchet = hatchet,
            sink = this,
            uiEvents = { uiEvents },
        )
    }

    init {
        screenEvents.ensureForwarding()
        observeApp(generalSettingsManager.getKeepScreenOn()) { current, value ->
            if (current.keepScreenOn == value) current else current.copy(keepScreenOn = value)
        }
        observeApp(sheetColorManager.sheetColorModeFlow()) { current, value ->
            if (current.sheetColorMode == value) current else current.copy(sheetColorMode = value)
        }
        observeApp(sheetScrollManager.scrollFreelyInPortraitFlow()) { current, value ->
            if (current.scrollFreelyInPortrait == value) current else current.copy(scrollFreelyInPortrait = value)
        }
        observeApp(debugSettingsManager.getShouldUseFakeApi()) { current, value ->
            if (current.debugShouldUseFakeApi == value) current else current.copy(debugShouldUseFakeApi = value)
        }
        observeApp(debugSettingsManager.getShouldDelay()) { current, value ->
            if (current.debugShouldDelay == value) current else current.copy(debugShouldDelay = value)
        }
        observeApp(debugSettingsManager.getShouldShowSnackbars()) { current, value ->
            if (current.debugShouldShowNavSnackbars == value) {
                current
            } else {
                current.copy(debugShouldShowNavSnackbars = value)
            }
        }
        observeApp(debugSettingsManager.getShouldShowRenderOverlay()) { current, value ->
            if (current.debugShouldShowRenderOverlay == value) {
                current
            } else {
                current.copy(debugShouldShowRenderOverlay = value)
            }
        }
        followSetting(VglsSetting.THEME) { it.themeMode }
        followSetting(VglsSetting.SHEET_COLORS) { it.appState.sheetColorMode }
        followSetting(VglsSetting.KEEP_SCREEN_ON) { it.appState.keepScreenOn }
        followSetting(VglsSetting.SCROLL_FREELY) { it.appState.scrollFreelyInPortrait }
        sendAction(SageAction.InitNoArgs)
    }

    private fun followSetting(setting: VglsSetting, valueIn: (SageSettingsState<State>) -> Any?) {
        state
            .map(valueIn)
            .distinctUntilChanged()
            .onEach { value -> if (value != null) currentSettings[setting] = value }
            .launchIn(viewModelScope)
    }

    private fun <T> observeApp(flow: Flow<T>, transform: (State, T) -> State) {
        flow
            .onEach { value -> updateAppState { current -> transform(current, value) } }
            .flowOn(dispatchers.disk)
            .launchIn(viewModelScope)
    }

    override fun sendAction(action: SageAction) {
        if (screenEvents.handleAction(action, this.javaClass.simpleName, ::emitEvent)) return
        // SAGE handles the Theme row itself, so its change is recorded on the way there.
        if (action is SageSettingsAction.ThemeSelected) {
            val detail = TelemetryDetail.of(VglsSetting.THEME, action.mode)
            recordChange(VglsSetting.THEME, action.mode, detail)
        }
        super.sendAction(action)
    }

    override fun sendEvent(event: SageEvent) = Unit

    override fun emitEvent(event: SageEvent) {
        screenEvents.emit({ super.emitEvent(it) }, event)
    }

    override fun onCleared() {
        screenEvents.onCleared()
        super.onCleared()
    }

    override fun handleAppAction(action: SageAction) {
        when (action) {
            is Action.SheetColorModeSelected -> onSheetColorModeSelected(action.mode)
            is Action.CheckUpdatesClicked -> onCheckUpdatesClicked()
            is Action.ClearUsageClicked -> onClearUsageClicked()
            is Action.ClearSheetsClicked -> onClearSheetsClicked()
            is Action.KeepScreenOnClicked -> onKeepScreenOnClicked()
            is Action.ScrollFreelyInPortraitClicked -> onScrollFreelyInPortraitClicked()
            is Action.WebsiteLinkClicked -> onWebsiteLinkClicked()
            is Action.IgdbClicked -> onIgdbClicked()
            is Action.PrivacyLinkClicked -> onPrivacyLinkClicked()
            is Action.WhatsNewClicked -> onWhatsNewClicked()
            is Action.LicensesLinkClicked -> onLicensesLinkClicked()
            is Action.FakeApiClicked -> onFakeApiClicked()
            is Action.DebugDelayClicked -> onDebugDelayClicked()
            is Action.DebugShowNavSnackbarsClicked -> onDebugShowNavSnackbarsClicked()
            is Action.DebugRenderOverlayClicked -> onDebugRenderOverlayClicked()
            is Action.GenerateUserContentClicked -> onGenerateUserContentClicked()
            is Action.GenerateUserContentLegacyClicked -> onGenerateUserContentLegacyClicked()
            is Action.MigrateUserContentLegacyClicked -> onMigrateUserContentLegacyClicked()
            is Action.RestartAppClicked -> onRestartAppClicked()
            is Action.RunOfflineDownloadClicked -> onRunOfflineDownloadClicked()
            is Action.OfflineUpdatesClicked -> onOfflineUpdatesClicked()
            else -> Unit
        }
    }

    private fun onCheckUpdatesClicked() {
        offlineWorkScheduler.scheduleDownload()
        updateAppState { it.copy(refreshCheckStatus = LCE.Content(Unit)) }
        emitEvent(
            SageEvent.ShowSnackbar(
                stringProvider.getString(VglsStringId.SNACKBAR_UPDATE_ENQUEUED),
                false,
                source = "DebugMenu"
            )
        )
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun onClearUsageClicked() {
        updateAppState { it.copy(usageDbClearStatus = LCE.Loading("clearUsage")) }

        viewModelScope.launch(dispatchers.disk) {
            try {
                songHistoryRepository.clearUsage()

                updateAppState { it.copy(usageDbClearStatus = LCE.Content(Unit)) }
                emitEvent(
                    SageEvent.ShowSnackbar(
                        stringProvider.getString(VglsStringId.SNACKBAR_USAGE_CLEARED),
                        false,
                        source = "DebugMenu"
                    )
                )
            } catch (error: Throwable) {
                showError("An error occurred clearing usage history.")
            }
        }
    }

    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun onClearSheetsClicked() {
        updateAppState { it.copy(sheetDbClearStatus = LCE.Loading("clearSheets")) }

        viewModelScope.launch(dispatchers.disk) {
            try {
                dbUpdater.clearSheets()

                updateAppState { it.copy(sheetDbClearStatus = LCE.Content(Unit)) }
                emitEvent(
                    SageEvent.ShowSnackbar(
                        stringProvider.getString(VglsStringId.SNACKBAR_SHEETS_CLEARED),
                        false,
                        source = "DebugMenu"
                    )
                )
            } catch (error: Throwable) {
                showError("An error occurred clearing sheet database.")
            }
        }
    }

    private fun onKeepScreenOnClicked() {
        val oldValue = state.value.appState.keepScreenOn ?: return
        generalSettingsManager.setKeepScreenOn(!oldValue)
        val detail = TelemetryDetail.of(VglsSetting.KEEP_SCREEN_ON, !oldValue)
        recordChange(VglsSetting.KEEP_SCREEN_ON, !oldValue, detail)
    }

    private fun onScrollFreelyInPortraitClicked() {
        val oldValue = state.value.appState.scrollFreelyInPortrait ?: return
        sheetScrollManager.setScrollFreelyInPortrait(!oldValue)
        val detail = TelemetryDetail.of(VglsSetting.SCROLL_FREELY, !oldValue)
        recordChange(VglsSetting.SCROLL_FREELY, !oldValue, detail)
    }

    private fun onSheetColorModeSelected(mode: SheetColorMode) {
        sheetColorManager.setSheetColorMode(mode)
        recordChange(VglsSetting.SHEET_COLORS, mode, TelemetryDetail.of(VglsSetting.SHEET_COLORS, mode))
        collapseExpandedDropdown()
    }

    /**
     * Records that [setting] became [new], unless it already was or hasn't loaded yet. The state can't tell: a second
     * tap can come before the first one's value has been read back.
     */
    private fun recordChange(setting: VglsSetting, new: Any, detail: TelemetryDetail) {
        val old = currentSettings.put(setting, new)
        if (old != null && old != new) telemetry.recordAction(VglsTelemetryAction.SETTING_CHANGED, detail)
    }

    private fun onLicensesLinkClicked() {
        navigateTo(Destination.LICENSES.noArgs())
    }

    private fun onWebsiteLinkClicked() {
        emitEvent(VglsEvent.WebsiteLinkClicked)
    }

    private fun onPrivacyLinkClicked() {
        emitEvent(VglsEvent.PrivacyLinkClicked)
    }

    private fun onIgdbClicked() {
        emitEvent(VglsEvent.IgdbLinkClicked)
    }

    private fun onWhatsNewClicked() {
        navigateTo(Destination.UPDATES.noArgs())
    }

    private fun onOfflineUpdatesClicked() {
        navigateTo(Destination.OFFLINE_UPDATES.noArgs())
    }

    private fun onFakeApiClicked() {
        val oldValue = state.value.appState.debugShouldUseFakeApi ?: return
        updateAppState { it.copy(debugShouldUseFakeApi = null) }
        debugSettingsManager.setShouldUseFakeApi(!oldValue)
    }

    private fun onDebugDelayClicked() {
        val oldValue = state.value.appState.debugShouldDelay ?: return
        updateAppState { it.copy(debugShouldDelay = null) }
        debugSettingsManager.setShouldDelay(!oldValue)
    }

    private fun onDebugShowNavSnackbarsClicked() {
        val oldValue = state.value.appState.debugShouldShowNavSnackbars ?: return
        updateAppState { it.copy(debugShouldShowNavSnackbars = null) }
        debugSettingsManager.setShouldShowSnackbars(!oldValue)
    }

    private fun onDebugRenderOverlayClicked() {
        val oldValue = state.value.appState.debugShouldShowRenderOverlay ?: return
        updateAppState { it.copy(debugShouldShowRenderOverlay = null) }
        debugSettingsManager.setShouldShowRenderOverlay(!oldValue)
    }

    private fun onGenerateUserContentClicked() {
        updateAppState { it.copy(songRecordsGenerated = null) }
        userContentGenerator
            .generateRandomUserData()
            .onEach { songsAdded ->
                emitEvent(
                    SageEvent.ShowSnackbar(
                        stringProvider.getStringOneInt(VglsStringId.SNACKBAR_SONGS_ADDED, songsAdded),
                        false,
                        source = "DebugMenu"
                    )
                )
                updateAppState { it.copy(songRecordsGenerated = songsAdded) }
            }
            .runInBackground()
    }

    private fun onGenerateUserContentLegacyClicked() {
        updateAppState { it.copy(songRecordsGeneratedLegacy = null) }
        userContentGenerator
            .generateRandomUserDataLegacy()
            .onEach { songsAdded ->
                emitEvent(
                    SageEvent.ShowSnackbar(
                        stringProvider.getStringOneInt(
                            VglsStringId.SNACKBAR_SONGS_ADDED_LEGACY,
                            songsAdded
                        ),
                        false,
                        source = "DebugMenu"
                    )
                )
                updateAppState { it.copy(songRecordsGeneratedLegacy = songsAdded) }
            }
            .runInBackground()
    }

    private fun onMigrateUserContentLegacyClicked() {
        updateAppState { it.copy(songRecordsMigrated = null) }
        userContentMigrator
            .migrateUserData()
            .onEach { songsAdded ->
                emitEvent(
                    SageEvent.ShowSnackbar(
                        stringProvider.getStringOneInt(
                            VglsStringId.SNACKBAR_SONGS_MIGRATED,
                            songsAdded
                        ),
                        false,
                        source = "DebugMenu"
                    )
                )
                updateAppState { it.copy(songRecordsMigrated = songsAdded) }
            }
            .runInBackground()
    }

    private fun showError(message: String) {
        hatchet.e("Error occurred: $message")
        emitEvent(
            SageEvent.ShowSnackbar(
                message = stringProvider.getString(VglsStringId.SNACKBAR_ERROR_GENERIC),
                withDismissAction = false,
                actionDetails = null,
                source = Destination.HOME.destName
            )
        )
    }

    private fun onRunOfflineDownloadClicked() {
        updateAppState { it.copy(offlineDownloadStatus = LCE.Loading("offlineDownload")) }
        offlineWorkScheduler.scheduleDownload()
        updateAppState { it.copy(offlineDownloadStatus = LCE.Content(Unit)) }
        emitEvent(
            SageEvent.ShowSnackbar(
                stringProvider.getString(VglsStringId.SNACKBAR_OFFLINE_DOWNLOAD_ENQUEUED),
                false,
                source = "DebugMenu"
            )
        )
    }

    private fun onRestartAppClicked() {
        emitEvent(
            VglsEvent.RestartApp
        )
    }

    private fun navigateTo(destinationString: String) {
        emitEvent(
            SageEvent.NavigateTo(
                destinationString,
                Destination.MENU.destName
            )
        )
    }
}

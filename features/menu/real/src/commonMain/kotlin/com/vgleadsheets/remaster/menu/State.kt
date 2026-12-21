package com.vgleadsheets.remaster.menu

import com.vgleadsheets.model.SheetColorMode
import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.components.CheckableListModel
import net.sigmabeta.sage.components.DropdownSettingListModel
import net.sigmabeta.sage.components.LabelValueListModel
import net.sigmabeta.sage.components.ListModel
import net.sigmabeta.sage.components.LoadingItemListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.NameCaptionListModel
import net.sigmabeta.sage.components.SingleTextListModel
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.ui.settings.SageSettingsContribution
import net.sigmabeta.sage.ui.settings.SageSettingsContext
import net.sigmabeta.sage.ui.settings.SageSettingsSection

/** The app-specific state the shared settings screen renders into the menu's contributed rows. */
data class State(
    val refreshCheckStatus: LCE<Unit> = LCE.Uninitialized,
    val sheetDbClearStatus: LCE<Unit> = LCE.Uninitialized,
    val usageDbClearStatus: LCE<Unit> = LCE.Uninitialized,
    val keepScreenOn: Boolean? = null,
    val scrollFreelyInPortrait: Boolean? = null,
    val sheetColorMode: SheetColorMode = SheetColorMode.LIGHT,
    val appInfo: AppInfo? = null,
    val debugShouldUseFakeApi: Boolean? = null,
    val debugShouldDelay: Boolean? = null,
    val debugShouldShowNavSnackbars: Boolean? = null,
    val debugShouldShowRenderOverlay: Boolean? = null,
    val songRecordsGenerated: Int? = 0,
    val songRecordsGeneratedLegacy: Int? = 0,
    val songRecordsMigrated: Int? = 0,
    val offlineDownloadStatus: LCE<Unit> = LCE.Uninitialized,
)

/** The one contribution instance the settings screen reads; SAGE compares it by reference. */
val menuContributionOf: (SageSettingsContext, State) -> SageSettingsContribution = { context, state ->
    menuContribution(context, state)
}

private fun menuContribution(
    context: SageSettingsContext,
    state: State,
): SageSettingsContribution {
    val strings = context.stringProvider
    return SageSettingsContribution(
        appearanceRows = appearanceRows(context, state),
        sections = listOf(
            SageSettingsSection(
                title = strings.getString(VglsStringId.SECTION_HEADER_SETTINGS_DATA),
                rows = dataRows(strings, state),
            ),
        ),
        aboutRows = aboutRows(context, state),
        developerRows = developerRows(strings, state),
        componentLibrary = false,
    )
}

private fun appearanceRows(
    context: SageSettingsContext,
    state: State,
): List<ListModel> {
    val strings = context.stringProvider
    return listOf(
        sheetColorsDropdown(strings, state, context),
        keepScreenOn(strings, state),
        sheetsScrollFreelyInPortrait(strings, state),
    )
}

private fun dataRows(stringProvider: StringProvider, state: State): List<ListModel> = listOf(
    checkVglsForUpdates(stringProvider, state),
    clearUsageHistory(stringProvider, state),
    clearSheetDb(stringProvider, state),
    offlineUpdateHistory(stringProvider),
)

private fun aboutRows(context: SageSettingsContext, state: State): List<ListModel> = buildList {
    val strings = context.stringProvider
    add(appWhatsNew(strings))
    add(website(strings))
    add(igdb(strings))
    add(privacy(strings))
    if (context.isDeveloperVisible) {
        add(appVersionCode(strings, state))
        add(appBuildBranch(strings, state))
    }
    add(licenses(strings))
}

private fun developerRows(stringProvider: StringProvider, state: State): List<ListModel> = listOf(
    shouldUseFakeApi(stringProvider, state),
    shouldDelay(stringProvider, state),
    shouldShowNavSnackbars(stringProvider, state),
    shouldShowRenderOverlay(stringProvider, state),
    generateUserRecords(stringProvider, state),
    generateUserRecordsLegacy(stringProvider, state),
    migrateUserRecordsLegacy(stringProvider, state),
    runOfflineDownload(stringProvider, state),
    restartApp(stringProvider),
)

private fun sheetColorsDropdown(
    stringProvider: StringProvider,
    state: State,
    context: SageSettingsContext,
): DropdownSettingListModel {
    val settingId = VglsStringId.SETTINGS_LABEL_SHEET_COLORS.name
    return DropdownSettingListModel.ofEnum(
        settingId = settingId,
        name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_SHEET_COLORS),
        selected = state.sheetColorMode,
        label = { stringProvider.getString(it.labelId()) },
        onSelected = { Action.SheetColorModeSelected(it) },
        expanded = context.expandedDropdownId == settingId,
        onExpandClicked = context.expandAction(settingId),
    )
}

private fun SheetColorMode.labelId(): VglsStringId = when (this) {
    SheetColorMode.LIGHT -> VglsStringId.SETTINGS_SHEET_COLOR_LIGHT
    SheetColorMode.DARK -> VglsStringId.SETTINGS_SHEET_COLOR_DARK
    SheetColorMode.GENTLE -> VglsStringId.SETTINGS_SHEET_COLOR_GENTLE
}

private fun keepScreenOn(stringProvider: StringProvider, state: State) = CheckableListModel(
    name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_KEEP_SCREEN_ON),
    clickAction = Action.KeepScreenOnClicked,
    settingId = VglsStringId.SETTINGS_LABEL_KEEP_SCREEN_ON.name,
    checked = state.keepScreenOn,
)

private fun sheetsScrollFreelyInPortrait(stringProvider: StringProvider, state: State) = CheckableListModel(
    name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_SHEETS_SCROLL_FREELY),
    clickAction = Action.ScrollFreelyInPortraitClicked,
    settingId = VglsStringId.SETTINGS_LABEL_SHEETS_SCROLL_FREELY.name,
    checked = state.scrollFreelyInPortrait,
)

private fun checkVglsForUpdates(stringProvider: StringProvider, state: State) = when (state.refreshCheckStatus) {
    is LCE.Loading -> LoadingItemListModel(
        loadingType = LoadingType.SINGLE_TEXT,
        loadOperationName = state.refreshCheckStatus.operationName,
        loadPositionOffset = 0,
    )

    else -> SingleTextListModel(
        name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_CHECK_FOR_UPDATES),
        clickAction = Action.CheckUpdatesClicked
    )
}

private fun clearUsageHistory(stringProvider: StringProvider, state: State) = when (state.usageDbClearStatus) {
    is LCE.Loading -> LoadingItemListModel(
        loadingType = LoadingType.SINGLE_TEXT,
        loadOperationName = state.usageDbClearStatus.operationName,
        loadPositionOffset = 0,
    )

    else -> NameCaptionListModel(
        name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_CLEAR_USAGE),
        caption = stringProvider.getString(VglsStringId.SETTINGS_CAPTION_CLEAR_USAGE),
        clickAction = Action.ClearUsageClicked,
        dataId = VglsStringId.SETTINGS_LABEL_CLEAR_USAGE.hashCode().toLong()
    )
}

private fun clearSheetDb(stringProvider: StringProvider, state: State) = when (state.sheetDbClearStatus) {
    is LCE.Loading -> LoadingItemListModel(
        loadingType = LoadingType.SINGLE_TEXT,
        loadOperationName = state.sheetDbClearStatus.operationName,
        loadPositionOffset = 0,
    )

    else -> NameCaptionListModel(
        name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_CLEAR_SHEETS),
        caption = stringProvider.getString(VglsStringId.SETTINGS_CAPTION_CLEAR_SHEETS),
        clickAction = Action.ClearSheetsClicked,
        dataId = VglsStringId.SETTINGS_LABEL_CLEAR_SHEETS.hashCode().toLong()
    )
}

private fun offlineUpdateHistory(stringProvider: StringProvider) = NameCaptionListModel(
    name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_OFFLINE_UPDATES),
    caption = stringProvider.getString(VglsStringId.SETTINGS_CAPTION_OFFLINE_UPDATES),
    clickAction = Action.OfflineUpdatesClicked,
    dataId = VglsStringId.SETTINGS_LABEL_OFFLINE_UPDATES.hashCode().toLong(),
)

private fun licenses(stringProvider: StringProvider) = SingleTextListModel(
    name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_LICENSES),
    clickAction = Action.LicensesLinkClicked
)

private fun website(stringProvider: StringProvider) = SingleTextListModel(
    name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_WEBSITE),
    clickAction = Action.WebsiteLinkClicked
)

private fun igdb(stringProvider: StringProvider) = SingleTextListModel(
    name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_IGDB),
    clickAction = Action.IgdbClicked
)

private fun privacy(stringProvider: StringProvider) = SingleTextListModel(
    name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_PRIVACY),
    clickAction = Action.PrivacyLinkClicked
)

private fun appWhatsNew(stringProvider: StringProvider) = SingleTextListModel(
    name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_APP_WHATS_NEW),
    clickAction = Action.WhatsNewClicked
)

private fun appVersionCode(stringProvider: StringProvider, state: State) = LabelValueListModel(
    label = stringProvider.getString(VglsStringId.SETTINGS_LABEL_APP_VERSION_CODE),
    value = state.appInfo?.versionCode?.toString(),
    clickAction = SageAction.Noop
)

private fun appBuildBranch(stringProvider: StringProvider, state: State) = LabelValueListModel(
    label = stringProvider.getString(VglsStringId.SETTINGS_LABEL_APP_BRANCH),
    value = state.appInfo?.buildBranch,
    clickAction = SageAction.Noop
)

private fun shouldUseFakeApi(stringProvider: StringProvider, state: State) = CheckableListModel(
    name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_DEBUG_FAKE_API),
    clickAction = Action.FakeApiClicked,
    settingId = VglsStringId.SETTINGS_LABEL_DEBUG_FAKE_API.name,
    checked = state.debugShouldUseFakeApi,
)

private fun shouldDelay(stringProvider: StringProvider, state: State) = CheckableListModel(
    name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_DEBUG_DELAY),
    clickAction = Action.DebugDelayClicked,
    settingId = VglsStringId.SETTINGS_LABEL_DEBUG_DELAY.name,
    checked = state.debugShouldDelay,
)

private fun shouldShowNavSnackbars(stringProvider: StringProvider, state: State) = CheckableListModel(
    name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_DEBUG_NAV_SNACKBARS),
    clickAction = Action.DebugShowNavSnackbarsClicked,
    settingId = VglsStringId.SETTINGS_LABEL_DEBUG_NAV_SNACKBARS.name,
    checked = state.debugShouldShowNavSnackbars,
)

private fun shouldShowRenderOverlay(stringProvider: StringProvider, state: State) = CheckableListModel(
    name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_DEBUG_RENDER_OVERLAY),
    clickAction = Action.DebugRenderOverlayClicked,
    settingId = VglsStringId.SETTINGS_LABEL_DEBUG_RENDER_OVERLAY.name,
    checked = state.debugShouldShowRenderOverlay,
)

private fun generateUserRecords(stringProvider: StringProvider, state: State) =
    if (state.songRecordsGenerated == null) {
        LoadingItemListModel(
            loadingType = LoadingType.SINGLE_TEXT,
            loadOperationName = "userRecordGeneration",
            loadPositionOffset = 0,
        )
    } else {
        SingleTextListModel(
            name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_DEBUG_GENERATE_RECORDS),
            clickAction = Action.GenerateUserContentClicked
        )
    }

private fun generateUserRecordsLegacy(stringProvider: StringProvider, state: State) =
    if (state.songRecordsGeneratedLegacy == null) {
        LoadingItemListModel(
            loadingType = LoadingType.SINGLE_TEXT,
            loadOperationName = "userRecordGenerationLegacy",
            loadPositionOffset = 0,
        )
    } else {
        SingleTextListModel(
            name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_DEBUG_GENERATE_RECORDS_LEGACY),
            clickAction = Action.GenerateUserContentLegacyClicked
        )
    }

private fun migrateUserRecordsLegacy(stringProvider: StringProvider, state: State) =
    if (state.songRecordsMigrated == null) {
        LoadingItemListModel(
            loadingType = LoadingType.SINGLE_TEXT,
            loadOperationName = "userRecordMigrate",
            loadPositionOffset = 0,
        )
    } else {
        SingleTextListModel(
            name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_DEBUG_MIGRATE_RECORDS),
            clickAction = Action.MigrateUserContentLegacyClicked
        )
    }

private fun runOfflineDownload(stringProvider: StringProvider, state: State) =
    if (state.offlineDownloadStatus is LCE.Loading) {
        LoadingItemListModel(
            loadingType = LoadingType.SINGLE_TEXT,
            loadOperationName = "offlineDownload",
            loadPositionOffset = 0,
        )
    } else {
        SingleTextListModel(
            name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_DEBUG_RUN_OFFLINE_DOWNLOAD),
            clickAction = Action.RunOfflineDownloadClicked,
        )
    }

private fun restartApp(stringProvider: StringProvider) = SingleTextListModel(
    name = stringProvider.getString(VglsStringId.SETTINGS_LABEL_DEBUG_RESTART),
    clickAction = Action.RestartAppClicked
)

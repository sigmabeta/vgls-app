package com.vgleadsheets.composables.previews.screens

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.vgleadsheets.composables.previews.ListScreenPreview
import com.vgleadsheets.remaster.menu.State
import com.vgleadsheets.remaster.menu.menuContributionOf
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.list.WidthClass
import net.sigmabeta.sage.settings.ThemeMode
import net.sigmabeta.sage.testing.screenshot.DevicePreviews
import net.sigmabeta.sage.ui.list.currentWindowWidthClass
import net.sigmabeta.sage.ui.settings.SageSettingsState

@DevicePreviews
@Composable
internal fun MenuScreen(
    darkTheme: Boolean = isSystemInDarkTheme(),
    syntheticWidthClass: WidthClass = currentWindowWidthClass(),
) {
    ListScreenPreview(
        screenState = menuScreenState(),
        syntheticWidthClass = syntheticWidthClass,
        darkTheme = darkTheme
    )
}

@DevicePreviews
@Composable
internal fun MenuScreenLoading(
    darkTheme: Boolean = isSystemInDarkTheme(),
    syntheticWidthClass: WidthClass = currentWindowWidthClass(),
) {
    ListScreenPreview(
        screenState = menuScreenLoadingState(),
        syntheticWidthClass = syntheticWidthClass,
        darkTheme = darkTheme
    )
}

@Suppress("MagicNumber")
private fun menuScreenState() = SageSettingsState(
    appState = State(
        keepScreenOn = true,
        scrollFreelyInPortrait = true,
        appInfo = appInfo(),
        debugShouldUseFakeApi = false,
        debugShouldDelay = true,
        debugShouldShowNavSnackbars = true,
        debugShouldShowRenderOverlay = false,
        songRecordsGenerated = 0,
        songRecordsGeneratedLegacy = 0,
        songRecordsMigrated = 0,
    ),
    contributionOf = menuContributionOf,
    themeMode = ThemeMode.SYSTEM,
    listItemOverlay = false,
    developerVisible = true,
    appInfo = appInfo(),
)

@Suppress("MagicNumber")
private fun menuScreenLoadingState() = SageSettingsState(
    appState = State(
        refreshCheckStatus = LCE.Loading("updateCheck"),
        usageDbClearStatus = LCE.Loading("clearUsage"),
        sheetDbClearStatus = LCE.Loading("clearSheets"),
        songRecordsGenerated = null,
        songRecordsGeneratedLegacy = null,
        songRecordsMigrated = null,
        offlineDownloadStatus = LCE.Loading("offlineDownload"),
    ),
    contributionOf = menuContributionOf,
    themeMode = ThemeMode.SYSTEM,
    listItemOverlay = false,
    developerVisible = true,
)

private fun appInfo() = AppInfo(
    isDebug = true,
    versionName = "2.1.1",
    versionCode = 20101,
    buildTimeMs = null,
    buildBranch = "beta"
)

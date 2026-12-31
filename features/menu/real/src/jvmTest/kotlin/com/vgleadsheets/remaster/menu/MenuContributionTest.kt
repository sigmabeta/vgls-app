package com.vgleadsheets.remaster.menu

import com.vgleadsheets.strings.VglsStringId
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appinfo.AppInfo
import net.sigmabeta.sage.components.CheckableListModel
import net.sigmabeta.sage.components.DropdownSettingListModel
import net.sigmabeta.sage.components.ErrorStateListModel
import net.sigmabeta.sage.components.LabelValueListModel
import net.sigmabeta.sage.components.LoadingItemListModel
import net.sigmabeta.sage.components.NameCaptionListModel
import net.sigmabeta.sage.components.SectionHeaderListModel
import net.sigmabeta.sage.components.SingleTextListModel
import net.sigmabeta.sage.settings.ThemeMode
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.ui.SageSettingsStringId
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.ui.paper.PagePaper as SheetColorMode
import net.sigmabeta.sage.ui.settings.SageSettingsAction
import net.sigmabeta.sage.ui.settings.SageSettingsContext
import net.sigmabeta.sage.ui.settings.SageSettingsState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MenuContributionTest {
    private val strings: StringProvider = FakeStringProvider.ids()
    private val appInfo = AppInfo(
        isDebug = true,
        versionName = "2.1.1",
        versionCode = 20101,
        buildTimeMs = null,
        buildBranch = "beta",
    )
    private val state = State(
        keepScreenOn = true,
        scrollFreelyInPortrait = false,
        sheetColorMode = SheetColorMode.DARK,
        appInfo = appInfo,
        debugShouldUseFakeApi = true,
        debugShouldDelay = false,
        debugShouldShowNavSnackbars = true,
        debugShouldShowRenderOverlay = false,
    )

    private fun context(expandedDropdownId: String? = null, developer: Boolean = false) = SageSettingsContext(
        stringProvider = strings,
        expandedDropdownId = expandedDropdownId,
        isDeveloperVisible = developer,
    )

    private fun contribution(expandedDropdownId: String? = null, developer: Boolean = false) =
        menuContributionOf(context(expandedDropdownId, developer), state)

    @Test
    fun `appearance rows hold sheet colors and sheet viewer toggles but no app theme row`() {
        val rows = contribution().appearanceRows

        val dropdown = rows.filterIsInstance<DropdownSettingListModel>().single()
        assertEquals(VglsStringId.SETTINGS_LABEL_SHEET_COLORS.name, dropdown.settingId)
        assertEquals(VglsStringId.SETTINGS_LABEL_SHEET_COLORS.toString(), dropdown.name)
        assertEquals(
            listOf(
                VglsStringId.SETTINGS_SHEET_COLOR_LIGHT.toString(),
                VglsStringId.SETTINGS_SHEET_COLOR_DARK.toString(),
                VglsStringId.SETTINGS_SHEET_COLOR_GENTLE.toString(),
            ),
            dropdown.options.map { it.first },
        )
        assertEquals(SheetColorMode.entries.indexOf(SheetColorMode.DARK), dropdown.selectedPosition)
        assertEquals(
            SageSettingsAction.DropdownExpandClicked(dropdown.settingId),
            dropdown.onExpandClicked,
        )
        assertFalse(dropdown.expanded)
        assertTrue(
            contribution(expandedDropdownId = dropdown.settingId)
                .appearanceRows
                .filterIsInstance<DropdownSettingListModel>()
                .single()
                .expanded,
        )

        val checkboxes = rows.filterIsInstance<CheckableListModel>()
        assertEquals(
            listOf(
                VglsStringId.SETTINGS_LABEL_KEEP_SCREEN_ON.name,
                VglsStringId.SETTINGS_LABEL_SHEETS_SCROLL_FREELY.name,
            ),
            checkboxes.map { it.settingId },
        )
        assertEquals(listOf(true, false), checkboxes.map { it.checked })
        assertEquals(
            listOf<Any>(Action.KeepScreenOnClicked, Action.ScrollFreelyInPortraitClicked),
            checkboxes.map { it.clickAction },
        )
    }

    @Test
    fun `about rows hold app links and only show app diagnostics when developer options are visible`() {
        val links = listOf(
            VglsStringId.SETTINGS_LABEL_APP_WHATS_NEW,
            VglsStringId.SETTINGS_LABEL_WEBSITE,
            VglsStringId.SETTINGS_LABEL_IGDB,
            VglsStringId.SETTINGS_LABEL_PRIVACY,
            VglsStringId.SETTINGS_LABEL_LICENSES,
        ).map { it.toString() }

        val hidden = contribution(developer = false).aboutRows
        assertEquals(links, hidden.filterIsInstance<SingleTextListModel>().map { it.name })
        assertTrue(hidden.none { it is LabelValueListModel })

        val shown = contribution(developer = true).aboutRows
        val diagnostics = shown.filterIsInstance<LabelValueListModel>()
        assertEquals(
            listOf(
                VglsStringId.SETTINGS_LABEL_APP_VERSION_CODE.toString(),
                VglsStringId.SETTINGS_LABEL_APP_BRANCH.toString(),
            ),
            diagnostics.map { it.label },
        )
        assertEquals(listOf("20101", "beta"), diagnostics.map { it.value })
        assertTrue(diagnostics.all { it.clickAction == SageAction.Noop })
    }

    @Test
    fun `developer rows hold app toggles and actions and no component library`() {
        val contribution = contribution(developer = true)

        assertFalse(contribution.componentLibrary)
        val checkboxes = contribution.developerRows.filterIsInstance<CheckableListModel>()
        assertEquals(
            listOf(
                VglsStringId.SETTINGS_LABEL_DEBUG_FAKE_API.name,
                VglsStringId.SETTINGS_LABEL_DEBUG_DELAY.name,
                VglsStringId.SETTINGS_LABEL_DEBUG_NAV_SNACKBARS.name,
                VglsStringId.SETTINGS_LABEL_DEBUG_RENDER_OVERLAY.name,
            ),
            checkboxes.map { it.settingId },
        )
        assertEquals(listOf(true, false, true, false), checkboxes.map { it.checked })

        val actions = contribution.developerRows.filterIsInstance<SingleTextListModel>().map { it.clickAction }
        assertEquals(
            listOf<Any>(
                Action.GenerateUserContentClicked,
                Action.GenerateUserContentLegacyClicked,
                Action.MigrateUserContentLegacyClicked,
                Action.RunOfflineDownloadClicked,
                Action.RestartAppClicked,
            ),
            actions,
        )
    }

    @Test
    fun `app data section holds update and data rows`() {
        val section = contribution().sections.single()

        assertEquals(VglsStringId.SECTION_HEADER_SETTINGS_DATA.toString(), section.title)
        assertEquals(
            listOf(
                VglsStringId.SETTINGS_LABEL_CHECK_FOR_UPDATES.toString(),
                VglsStringId.SETTINGS_LABEL_CLEAR_USAGE.toString(),
                VglsStringId.SETTINGS_LABEL_CLEAR_SHEETS.toString(),
                VglsStringId.SETTINGS_LABEL_OFFLINE_UPDATES.toString(),
            ),
            section.rows.mapNotNull { row ->
                when (row) {
                    is SingleTextListModel -> row.name
                    is NameCaptionListModel -> row.name
                    else -> null
                }
            },
        )
    }

    @Test
    fun `loading states render loading rows`() {
        val loadingState = state.copy(
            refreshCheckStatus = LCE.Loading("updateCheck"),
            usageDbClearStatus = LCE.Loading("clearUsage"),
            sheetDbClearStatus = LCE.Loading("clearSheets"),
            songRecordsGenerated = null,
            songRecordsGeneratedLegacy = null,
            songRecordsMigrated = null,
            offlineDownloadStatus = LCE.Loading("offlineDownload"),
        )

        val contribution = menuContributionOf(context(developer = true), loadingState)
        val dataLoaders = contribution.sections.single().rows.filterIsInstance<LoadingItemListModel>()
        assertEquals(3, dataLoaders.size)
        val developerLoaders = contribution.developerRows.filterIsInstance<LoadingItemListModel>()
        assertEquals(4, developerLoaders.size)
        assertEquals(
            listOf(
                "userRecordGeneration",
                "userRecordGenerationLegacy",
                "userRecordMigrate",
                "offlineDownload",
            ),
            developerLoaders.map { it.loadOperationName },
        )
    }

    @Test
    fun `shared settings state renders the contribution with no duplicate or reserved ids`() {
        val actual = SageSettingsState(
            appState = state,
            contributionOf = menuContributionOf,
            themeMode = ThemeMode.DARK,
            listItemOverlay = false,
            developerVisible = true,
            appInfo = appInfo,
        ).toActual(strings)

        assertTrue(actual.listItems.none { it is ErrorStateListModel }, actual.listItems.toString())
        val headers = actual.listItems.filterIsInstance<SectionHeaderListModel>().map { it.title }
        assertEquals(
            listOf(
                SageSettingsStringId.SECTION_APPEARANCE.toString(),
                VglsStringId.SECTION_HEADER_SETTINGS_DATA.toString(),
                SageSettingsStringId.SECTION_ABOUT.toString(),
                SageSettingsStringId.SECTION_DEVELOPER.toString(),
            ),
            headers,
        )
        val themeRows = actual.listItems.filterIsInstance<DropdownSettingListModel>()
            .filter { it.settingId == "sage.settings.theme" }
        assertEquals(1, themeRows.size)
        val versionRows = actual.listItems.filterIsInstance<LabelValueListModel>()
            .filter { it.label == SageSettingsStringId.LABEL_VERSION.toString() }
        assertEquals(1, versionRows.size)
    }
}

package com.vgleadsheets.remaster.menu

import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.ui.paper.PagePaper

sealed class Action : SageAction() {
    data class SheetColorModeSelected(val mode: PagePaper) : Action()
    data object CheckUpdatesClicked : Action()
    data object ClearUsageClicked : Action()
    data object ClearSheetsClicked : Action()
    data object KeepScreenOnClicked : Action()
    data object ScrollFreelyInPortraitClicked : Action()
    data object LicensesLinkClicked : Action()
    data object WebsiteLinkClicked : Action()
    data object IgdbClicked : Action()
    data object PrivacyLinkClicked : Action()
    data object WhatsNewClicked : Action()

    data object FakeApiClicked : Action()
    data object DebugDelayClicked : Action()
    data object DebugShowNavSnackbarsClicked : Action()
    data object DebugRenderOverlayClicked : Action()
    data object GenerateUserContentClicked : Action()
    data object GenerateUserContentLegacyClicked : Action()
    data object MigrateUserContentLegacyClicked : Action()
    data object RestartAppClicked : Action()
    data object RunOfflineDownloadClicked : Action()
    data object OfflineUpdatesClicked : Action()
}

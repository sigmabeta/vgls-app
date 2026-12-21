package com.vgleadsheets.composables.previews

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.vgleadsheets.composables.Dimensions
import com.vgleadsheets.composables.ProvideVglsRenderers
import com.vgleadsheets.scaffold.rememberVglsNavItems
import com.vgleadsheets.strings.VglsStringId
import com.vgleadsheets.topbar.PartPickerAction
import com.vgleadsheets.topbar.TopBarTitle
import com.vgleadsheets.topbar.vglsTopBarColors
import com.vgleadsheets.ui.theme.AppTheme
import net.sigmabeta.sage.components.TitleBarModel
import net.sigmabeta.sage.list.ListState
import net.sigmabeta.sage.list.WidthClass
import net.sigmabeta.sage.logging.BasicHatchet
import net.sigmabeta.sage.testing.screenshot.ChromePadding
import net.sigmabeta.sage.testing.screenshot.PreviewChrome
import net.sigmabeta.sage.testing.screenshot.PreviewTheme
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.ui.composables.SageTopBar
import net.sigmabeta.sage.ui.composables.TopBarLeading
import net.sigmabeta.sage.ui.composables.rememberTopBarScroll
import net.sigmabeta.sage.ui.composables.text
import net.sigmabeta.sage.ui.navscaffold.SageNavScaffold
import net.sigmabeta.sage.ui.navscaffold.ShellChrome
import net.sigmabeta.sage.ui.navscaffold.TopBarCollapse
import net.sigmabeta.sage.ui.perf.LocalLogger
import net.sigmabeta.sage.testing.screenshot.ListScreenPreview as SageListScreenPreview
import net.sigmabeta.sage.testing.screenshot.ScreenPreview as SageScreenPreview

/**
 * A list screen as the app's navigation entry would show it: VGLS's theme, renderers and app shell
 * around SAGE's list preview.
 */
@Composable
internal fun ListScreenPreview(
    screenState: ListState,
    darkTheme: Boolean,
    syntheticWidthClass: WidthClass,
    chrome: ShellChrome = ShellChrome.Default,
) {
    val stringProvider = rememberVglsStringProvider()

    SageListScreenPreview(
        screenState = screenState,
        stringProvider = stringProvider,
        syntheticWidthClass = syntheticWidthClass,
        theme = vglsTheme(darkTheme, stringProvider),
        chrome = vglsChrome(chrome),
        sideMargin = Dimensions.marginSide,
        chromePadding = ChromePadding.OnList,
    )
}

/**
 * A screen that draws its own rows, inside the same theme and shell as [ListScreenPreview]. Pass
 * [title] when the screen reports one to the shell's top bar; without it the bar shows the app name.
 */
@Composable
internal fun ScreenPreview(
    darkTheme: Boolean,
    chrome: ShellChrome = ShellChrome.Default,
    syntheticWidthClass: WidthClass,
    title: TitleBarModel? = null,
    content: @Composable (StringProvider) -> Unit,
) {
    val stringProvider = rememberVglsStringProvider()

    SageScreenPreview(
        stringProvider = stringProvider,
        theme = vglsTheme(darkTheme, stringProvider),
        syntheticWidthClass = syntheticWidthClass,
        chrome = vglsChrome(chrome, title),
        fillScreen = false,
        content = content,
    )
}

private fun vglsTheme(darkTheme: Boolean, stringProvider: StringProvider): PreviewTheme = { content ->
    AppTheme(darkTheme = darkTheme) {
        CompositionLocalProvider(LocalLogger provides BasicHatchet()) {
            ProvideVglsRenderers(
                stringProvider = stringProvider,
                showListItemDebugOverlay = false,
                content = content,
            )
        }
    }
}

/**
 * The app's shell as [com.vgleadsheets.scaffold.RemasterAppUi] draws it: SAGE's navigation scaffold
 * with the app's tabs (none selected) and top bar, showing the parts of [chrome] the screen keeps.
 * Previews have no navigator, so this draws the Voyager-free scaffold the tab shell is built on.
 */
private fun vglsChrome(
    chrome: ShellChrome,
    titleOverride: TitleBarModel? = null,
): PreviewChrome = { title, syntheticWidthClass, content ->
    val topBarScroll = rememberTopBarScroll()
    val shownTitle = titleOverride ?: title

    SageNavScaffold(
        navItems = rememberVglsNavItems(),
        selectedKey = null,
        onSelect = { },
        widthClass = syntheticWidthClass,
        chrome = chrome,
        topBarScroll = topBarScroll,
        topBar = {
            SageTopBar(
                titleContent = { TopBarTitle(shownTitle) },
                scroll = topBarScroll,
                leading = previewLeading(shownTitle),
                centered = true,
                colors = vglsTopBarColors(),
                actions = { PartPickerAction(selectedPart = null, onClick = { }) },
            )
        },
        topBarCollapse = TopBarCollapse.ShortWindowsOnly(),
    ) {
        // The scaffold has already applied the bars' padding.
        content(PaddingValues(), syntheticWidthClass)
    }
}

/** Back when the screen asks for it, as the shell's top bar shows on a pushed screen; else the menu. */
@Composable
private fun previewLeading(title: TitleBarModel): TopBarLeading = if (title.shouldShowBack) {
    TopBarLeading.Back(description = VglsStringId.ACCY_CDESC_TOPBAR_BACK.text(), onClick = { })
} else {
    TopBarLeading.Menu(description = VglsStringId.ACCY_CDESC_TOPBAR_MENU.text(), onClick = { })
}

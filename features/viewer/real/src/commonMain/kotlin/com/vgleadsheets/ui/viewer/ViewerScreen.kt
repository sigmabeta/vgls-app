package com.vgleadsheets.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.vgleadsheets.bitmaps.SheetConstants
import com.vgleadsheets.pdf.LocalSheetDecoderSource
import com.vgleadsheets.strings.VglsStringId
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlin.math.ceil
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.components.EmptyStateListModel
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider
import net.sigmabeta.sage.ui.composables.EmptyListIndicator
import net.sigmabeta.sage.ui.composables.LocalSageStringProvider
import net.sigmabeta.sage.ui.composables.text
import net.sigmabeta.sage.ui.list.LocalListSideInsets
import net.sigmabeta.sage.ui.pagestrip.DecoderState
import net.sigmabeta.sage.ui.pagestrip.DocumentStripState
import net.sigmabeta.sage.ui.pagestrip.StripDocument
import net.sigmabeta.sage.ui.pagestrip.decoderOrNull
import net.sigmabeta.sage.ui.pagestrip.rememberDocumentRegionDecoder
import net.sigmabeta.sage.ui.pagestrip.rememberDocumentStripState
import net.sigmabeta.sage.ui.pagestrip.rememberPageStripState
import net.sigmabeta.sage.ui.paper.LocalPagePaper
import net.sigmabeta.sage.ui.paper.PagePaperDecoder
import net.sigmabeta.sage.ui.paper.PagePaperSource
import net.sigmabeta.sage.ui.vector
import net.sigmabeta.sage.ui.viewer.TurnButtonOptions
import net.sigmabeta.sage.ui.viewer.ViewerControlsState
import net.sigmabeta.sage.ui.viewer.ViewerDocumentStrip
import net.sigmabeta.sage.ui.viewer.ViewerError
import net.sigmabeta.sage.ui.viewer.ViewerPageStrip
import net.sigmabeta.sage.ui.viewer.ViewerPlaceholder
import net.sigmabeta.sage.ui.viewer.ViewerSurface

/**
 * The sheet viewer, the same on Android and desktop: every Page of the Sheet in SAGE's page strip,
 * under SAGE's viewer controls.
 *
 * - The strip pans, zooms, and Turns on the arrow and page keys; in portrait it pages one Page per
 *   swipe unless [ViewerState.scrollFreelyInPortrait] is on, when it scrolls freely. Its Focused page
 *   is recorded in [ViewerState.focusedPage], and it opens on that Page.
 * - Tapping the Sheet shows the app bars. Back and Escape leave the viewer.
 * - The Turn buttons respond to taps only, so a drag that starts on one still scrolls the strip. They
 *   fade on the view-model's timer, look disabled when no Turn is possible that way, and are hidden
 *   while the strip is zoomed.
 * - In a Setlist ([ViewerState.setlist]), the strip holds the Sheet of every entry the reader can
 *   open, in running order, with a small gap between them ([SetlistStrip]): Turns, swipes and scrolls
 *   carry on from one Sheet into the next, and stop at the Setlist's ends.
 * - A Sheet that cannot be opened shows the error with Retry, and in a Setlist a Skip that leaves
 *   that entry out of the rest of the reading pass. A lone Sheet's error page also retries on a
 *   tap; in a Setlist only Retry and Skip do, so a tap aimed at Skip as the app bars hide can't
 *   retry by landing where Skip was. In a Setlist, R and S retry and skip the failed Sheet the
 *   reader is on, which the strip also offers as accessibility actions.
 * - Under inspection mode (previews and screenshots) there is no decoder, so the Pages are drawn as
 *   placeholder sheets.
 */
@Composable
fun ViewerScreen(
    state: ViewerState,
    actionSink: ActionSink,
    showDebug: Boolean,
    modifier: Modifier,
) {
    val error = state.error(LocalSageStringProvider.current)
    if (error.isNotEmpty()) {
        EmptyListIndicator(
            model = error.first(),
            modifier = modifier,
            showDebug = showDebug,
            onBlack = true,
        )
        return
    }

    ViewerSurface(actionSink, modifier) {
        if (state.setlist != null) {
            SetlistContent(state, actionSink, showDebug)
        } else {
            val sheet = state.sheet() ?: return@ViewerSurface
            if (LocalInspectionMode.current) {
                PreviewStrip(sheet, state, Modifier.fillMaxSize())
            } else {
                SheetStrip(sheet, state, actionSink, showDebug)
            }
        }

        if (state.shouldShowLyricsWarning()) {
            LyricsWarning()
        }
    }
}

/**
 * A Setlist in the reader: one strip of every readable entry's Sheet, or, once none is left, the
 * end of the Setlist. Under inspection mode, the shown entry's Sheet as placeholder sheets.
 */
@Composable
private fun BoxScope.SetlistContent(state: ViewerState, actionSink: ActionSink, showDebug: Boolean) {
    val sheets = state.setlistSheets() ?: return
    when {
        LocalInspectionMode.current -> state.sheet()?.let { PreviewStrip(it, state, Modifier.fillMaxSize()) }
        sheets.isEmpty() -> SetlistEnded()
        else -> SetlistStrip(sheets, state, actionSink, showDebug)
    }
}

/**
 * Tells the reader once where [strip] first focuses. The strip reports only changes of its Focused
 * page, so a strip restored on another entry than the reader's (after the process was killed) would
 * otherwise leave the reader on the tapped entry until the next Turn.
 */
@Composable
private fun ReportFirstFocus(strip: DocumentStripState, actionSink: ActionSink) {
    LaunchedEffect(strip) {
        val focused = snapshotFlow { strip.focused }.filterNotNull().first()
        actionSink.sendAction(Action.EntryFocused(focused.key as Long, focused.page))
    }
}

/**
 * Every readable entry's Sheet in one [ViewerDocumentStrip], keyed by entry id, so a repeated Song has a
 * place of its own each time. The strip opens the Sheets itself, a few at a time around the Focused
 * page, through the app's decoder source on the sheet's paper; a change of part opens them again.
 * Its Focused page drives the reader's place in the Setlist, and its size how many Pages it shows
 * at once, so a landed update waits until its Sheet is off screen. A Sheet still opening, or one
 * that failed to, shows a [ViewerPlaceholder] in its place.
 */
@Composable
private fun BoxScope.SetlistStrip(
    sheets: List<SetlistSheet>,
    state: ViewerState,
    actionSink: ActionSink,
    showDebug: Boolean,
) {
    val setlist = checkNotNull(state.setlist)
    val strings = LocalSageStringProvider.current
    val paper = LocalPagePaper.current
    val decoderSource = LocalSheetDecoderSource.current
    // The config doesn't name the part, so a new source for a new part makes the strip open every
    // Sheet again.
    val source = remember(decoderSource, paper, state.partApiId) { PagePaperSource(decoderSource, paper) }
    val strip = rememberDocumentStripState(
        initialKey = setlist.entryId,
        initialPage = state.focusedPage,
        onFocusedChange = { key, page -> actionSink.sendAction(Action.EntryFocused(key as Long, page)) },
    )
    ReportFirstFocus(strip, actionSink)
    val byEntry = remember(sheets) { sheets.associate { it.entryId to it.sheet } }
    val documents = remember(sheets) {
        sheets.map { (entryId, sheet) ->
            StripDocument(
                key = entryId,
                config = sheet.config,
                pageCount = sheet.pageCount.coerceAtLeast(1),
                pageAspectHint = SheetConstants.ASPECT_RATIO,
            )
        }
    }
    val failures = remember { mutableStateMapOf<Any, DecoderState.Failed>() }

    ViewerDocumentStrip(
        state = strip,
        documents = documents,
        source = source,
        controls = state.controls(),
        actionSink = actionSink,
        modifier = Modifier
            .onSizeChanged(rememberPagesInViewReporter(actionSink))
            .failedSheetActions(failedSheetActions(failures, strip.focused?.key, actionSink), strings),
        pageDescription = { key, page -> byEntry[key]?.pageDescription(page, strings).orEmpty() },
        scrollFreelyInPortrait = state.scrollFreelyInPortrait,
        turnButtons = turnButtonOptions(),
        placeholder = { key, decoderState ->
            val failed = decoderState as? DecoderState.Failed ?: return@ViewerDocumentStrip
            RecordFailure(failures, key, failed)
            ViewerPlaceholder(key, strip, documents) {
                SheetError(
                    failed,
                    onSkip = { actionSink.sendAction(Action.SkipEntry(key as Long)) },
                    actionSink,
                    showDebug,
                )
            }
        },
    )
}

/** Retry and Skip for the failed Sheet the reader is on. */
private class FailedSheetActions(val retry: () -> Unit, val skip: () -> Unit)

/** Records in [failures], while the strip shows it, that the Sheet of entry [key] failed to open. */
@Composable
private fun RecordFailure(failures: MutableMap<Any, DecoderState.Failed>, key: Any, failed: DecoderState.Failed) {
    DisposableEffect(failures, key, failed) {
        failures[key] = failed
        onDispose { if (failures[key] === failed) failures.remove(key) }
    }
}

/** Retry and Skip for the entry [focusedKey] the reader is on, when its Sheet is among [failures]. */
private fun failedSheetActions(
    failures: Map<Any, DecoderState.Failed>,
    focusedKey: Any?,
    actionSink: ActionSink,
): FailedSheetActions? {
    val key = focusedKey ?: return null
    return failures[key]?.let { failed ->
        FailedSheetActions(retry = failed.retry, skip = { actionSink.sendAction(Action.SkipEntry(key as Long)) })
    }
}

/**
 * Offers [actions], when the reader is on a failed Sheet, without taking the keyboard focus from the
 * strip: R retries and S skips (without Ctrl, Alt or Meta, so app shortcuts are left alone), and the
 * strip carries both as accessibility actions, labelled as the Retry and Skip buttons are. The keys
 * are taken before the strip sees them; every other key, the Turn keys among them, goes on to the strip.
 */
private fun Modifier.failedSheetActions(actions: FailedSheetActions?, strings: StringProvider): Modifier {
    if (actions == null) return this
    val retryLabel = strings.getString(VglsStringId.CTA_VIEWER_RETRY)
    val skipLabel = strings.getString(VglsStringId.CTA_VIEWER_SKIP)
    return this
        .onPreviewKeyEvent { event ->
            val withModifiers = event.isCtrlPressed || event.isAltPressed || event.isMetaPressed
            val action = when {
                withModifiers -> null
                event.key == Key.R -> actions.retry
                event.key == Key.S -> actions.skip
                else -> null
            } ?: return@onPreviewKeyEvent false
            if (event.type == KeyEventType.KeyDown) action()
            true
        }
        .semantics {
            customActions = listOf(
                CustomAccessibilityAction(retryLabel) {
                    actions.retry()
                    true
                },
                CustomAccessibilityAction(skipLabel) {
                    actions.skip()
                    true
                },
            )
        }
}

/**
 * What the strip's size goes to, so the reader hears how many Pages its viewport holds side by side
 * whenever that changes.
 */
@Composable
private fun rememberPagesInViewReporter(actionSink: ActionSink): (IntSize) -> Unit {
    var pagesShown by remember { mutableIntStateOf(1) }
    LaunchedEffect(pagesShown) { actionSink.sendAction(Action.PagesInView(pagesShown)) }
    return remember { { size -> pagesShown = pagesInView(size) } }
}

/** How many lead-sheet Pages a viewport of [size] holds side by side at the fitted size, rounded up. */
private fun pagesInView(size: IntSize): Int {
    if (size.width <= 0 || size.height <= 0) return 1
    val pageWidth = size.height * SheetConstants.ASPECT_RATIO
    return ceil(size.width / pageWidth).toInt().coerceAtLeast(1)
}

/** No entry is left that the reader can open: the Setlist has ended. */
@Composable
private fun SetlistEnded() {
    EmptyListIndicator(
        model = EmptyStateListModel(
            icon = Icon.Warning,
            explanation = VglsStringId.VIEWER_SETLIST_ENDED.text(),
            showCrossOut = false,
        ),
        modifier = Modifier.fillMaxSize(),
        onBlack = true,
    )
}

/** A Sheet opened on its own, in a [ViewerPageStrip]. */
@Composable
private fun BoxScope.SheetStrip(
    sheet: ViewerSheet,
    state: ViewerState,
    actionSink: ActionSink,
    showDebug: Boolean,
) {
    // The config doesn't name the part, so a change of part opens the Sheet again; so does a Retry
    // after it opened with no Pages.
    var opening by remember { mutableIntStateOf(0) }
    val decoder = key(sheet.partApiId, opening) {
        rememberDocumentRegionDecoder(LocalSheetDecoderSource.current, sheet.config)
    }
    // A document with no Pages has nothing to show: it failed to open like a broken file.
    val failed = decoder as? DecoderState.Failed
        ?: decoder.decoderOrNull?.takeIf { it.pageCount < 1 }?.let {
            DecoderState.Failed(IllegalStateException("The Sheet has no Pages."), retry = { opening++ })
        }
    if (failed != null) {
        SheetError(failed, onSkip = null, actionSink, showDebug)
        return
    }

    val opened = decoder.decoderOrNull
    // The opened document's Pages, not the catalog's: a copy kept from before a catalog change can
    // have other Pages than the catalog now says (ADR 0004).
    val pageCount = opened?.pageCount ?: sheet.pageCount
    val initialPage = state.focusedPage.coerceIn(0, pageCount - 1)
    // A new strip state once the document's Page count is known, so a Sheet opened on its last Page
    // starts on the document's last Page.
    val strip = key(pageCount) {
        rememberPageStripState(
            initialPage = initialPage,
            onFocusedPageChange = { actionSink.sendAction(Action.FocusedPageChanged(it)) },
        )
    }
    // A link past the Sheet opens on its last Page: once the document is open, the state records the
    // Page actually shown.
    LaunchedEffect(opened, initialPage, state.focusedPage) {
        if (opened != null && initialPage != state.focusedPage) {
            actionSink.sendAction(Action.FocusedPageChanged(initialPage))
        }
    }

    val strings = LocalSageStringProvider.current
    val paper = LocalPagePaper.current
    val onPaper = remember(opened, paper) { opened?.let { PagePaperDecoder(it, paper) } }
    ViewerPageStrip(
        state = strip,
        decoder = onPaper,
        controls = state.controls(),
        actionSink = actionSink,
        scrollFreelyInPortrait = state.scrollFreelyInPortrait,
        pageDescription = { page -> sheet.pageDescription(page, strings) },
        turnButtons = turnButtonOptions(),
    )
}

/**
 * The Sheet could not be opened: SAGE's error page, with Retry and, when [onSkip] is given (in a
 * Setlist), Skip, which leaves this entry out of the rest of the reading pass.
 *
 * Opened on its own, a tap anywhere on the page also retries. In a Setlist only Retry and Skip act, so
 * a tap aimed at Skip as the app bars hide can't retry the Sheet by landing where Skip was. There the
 * buttons also never take the keyboard focus from the strip, so the Turn keys and a pedal still Turn
 * after a Retry or a Skip has removed them; the keyboard and accessibility services reach both
 * through the strip instead ([failedSheetActions]).
 */
@Composable
private fun BoxScope.SheetError(
    decoder: DecoderState.Failed,
    onSkip: (() -> Unit)?,
    actionSink: ActionSink,
    showDebug: Boolean,
) {
    val isAlone = onSkip == null
    ViewerError(
        failed = decoder,
        message = VglsStringId.ERROR_VIEWER_SHEET_NOT_LOADED.text(),
        retryLabel = VglsStringId.CTA_VIEWER_RETRY.text(),
        actionSink = actionSink,
        showDebug = showDebug,
        retryOnPageTap = isAlone,
        controlsTakeFocus = isAlone,
    ) { focus ->
        if (onSkip != null) {
            Button(onClick = onSkip, modifier = focus) {
                Text(VglsStringId.CTA_VIEWER_SKIP.text())
            }
        }
    }
}

/** What SAGE's strips draw their Turn buttons from. */
private fun ViewerState.controls() = ViewerControlsState(buttonsVisible, isZoomedIn, keepScreenOn)

/** What SAGE's strips draw their Turn buttons from: their test tags and what screen readers announce. */
@Composable
internal fun turnButtonOptions() = TurnButtonOptions(
    previousTag = ViewerTags.BUTTON_PREVIOUS,
    nextTag = ViewerTags.BUTTON_NEXT,
    previousDescription = VglsStringId.ACCY_CDESC_VIEWER_PREVIOUS.text(),
    nextDescription = VglsStringId.ACCY_CDESC_VIEWER_NEXT.text(),
)

@Composable
@Suppress("MagicNumber")
private fun BoxScope.LyricsWarning() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .background(Color(0, 0, 0, 160))
            // The banner is full-bleed; its content isn't.
            .windowInsetsPadding(LocalListSideInsets.current)
            .padding(horizontal = 8.dp),
    ) {
        Icon(
            imageVector = Icon.Warning.vector(),
            tint = Color.White,
            contentDescription = null,
        )

        Text(
            text = VglsStringId.VIEWER_WARNING_NO_LYRICS.text(),
            color = Color.White,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .padding(start = 8.dp)
                .padding(vertical = 32.dp),
        )
    }
}

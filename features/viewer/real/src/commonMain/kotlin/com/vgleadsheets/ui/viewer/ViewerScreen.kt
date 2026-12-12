package com.vgleadsheets.ui.viewer

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import com.vgleadsheets.appcomm.VglsAction
import com.vgleadsheets.pdf.LocalSheetDecoderSource
import com.vgleadsheets.strings.VglsStringId
import com.vgleadsheets.ui.theme.LocalSheetColorMode
import kotlinx.coroutines.launch
import net.sigmabeta.sage.appcomm.ActionSink
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.components.ErrorStateListModel
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.composables.EmptyListIndicator
import net.sigmabeta.sage.ui.composables.LocalSageStringProvider
import net.sigmabeta.sage.ui.composables.text
import net.sigmabeta.sage.ui.list.LocalListSideInsets
import net.sigmabeta.sage.ui.pagestrip.DecoderState
import net.sigmabeta.sage.ui.pagestrip.PageStrip
import net.sigmabeta.sage.ui.pagestrip.PageStripState
import net.sigmabeta.sage.ui.pagestrip.TurnDirection
import net.sigmabeta.sage.ui.pagestrip.decoderOrNull
import net.sigmabeta.sage.ui.pagestrip.rememberDocumentRegionDecoder
import net.sigmabeta.sage.ui.pagestrip.rememberPageStripState
import net.sigmabeta.sage.ui.vector

/**
 * The sheet viewer, the same on Android and desktop: every Page of the Sheet in SAGE's page strip,
 * with the previous/next Turn buttons over it.
 *
 * - The strip pans, zooms, and Turns on the arrow and page keys; in portrait it pages one Page per
 *   swipe unless [ViewerState.scrollFreelyInPortrait] is on, when it scrolls freely. Its Focused page
 *   is recorded in [ViewerState.focusedPage], and it opens on that Page.
 * - Tapping the Sheet shows the app bars. Back and Escape leave the viewer.
 * - The Turn buttons respond to taps only, so a drag that starts on one still scrolls the strip. They
 *   fade on the view-model's timer, look disabled when no Turn is possible that way, and are hidden
 *   while the strip is zoomed.
 * - In a Setlist ([ViewerState.setlist]), a Turn past either end of the Sheet, by button, key or
 *   pedal, opens the neighbouring entry instead: the next one on its first Page, the previous one on
 *   its last. That happens only while unzoomed, once the Sheet has opened and the strip is laid out;
 *   at the Setlist's ends the controls stop as they do at a Sheet's ends. Each Turn names the entry
 *   it came from, so a second one sent before the reader moved on does nothing. Each entry gets a
 *   strip of its own.
 * - A Sheet that cannot be opened shows the error with Retry, and in a Setlist a Skip that leaves
 *   that entry out of the rest of the reading pass and moves on.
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

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .viewerKeys(actionSink),
    ) {
        val sheet = state.sheet() ?: return@Box

        if (LocalInspectionMode.current) {
            PreviewStrip(sheet, state, Modifier.fillMaxSize())
        } else {
            // A new strip for every entry, so another entry opens on its own first or last Page.
            key(state.setlist?.entryId) { SheetStrip(sheet, state, actionSink, showDebug) }
        }

        if (state.shouldShowLyricsWarning()) {
            LyricsWarning()
        }
    }
}

/**
 * The keys the strip leaves to the viewer: Back and Escape leave it, and the Turn keys (which the
 * strip handles itself) restart the button timer.
 */
private fun Modifier.viewerKeys(actionSink: ActionSink) = this
    .onPreviewKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown) {
            when (event.key) {
                Key.DirectionLeft, Key.PageUp -> actionSink.sendAction(Action.LeftArrowPressed)
                Key.DirectionRight, Key.PageDown -> actionSink.sendAction(Action.RightArrowPressed)
            }
        }
        false
    }
    .onKeyEvent { event ->
        val isBack = event.key == Key.Back || event.key == Key.Escape
        if (isBack && event.type == KeyEventType.KeyDown) {
            actionSink.sendAction(SageAction.DeviceBack)
        }
        isBack
    }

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
        SheetError(failed, state, actionSink, showDebug)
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
    LaunchedEffect(strip) {
        snapshotFlow { strip.isZoomed }.collect { isZoomed ->
            actionSink.sendAction(if (isZoomed) VglsAction.PageZoomedIn else VglsAction.PageZoomedOutMax)
        }
    }

    val strings = LocalSageStringProvider.current
    val sheetColorMode = LocalSheetColorMode.current
    val onPaper = remember(opened, sheetColorMode) { opened?.let { PaperDecoder(it, sheetColorMode) } }
    var isPlaced by remember { mutableStateOf(false) }
    // Only at the Sheet's edge: the strip can't Turn that way, though it is laid out and can Turn the
    // other way (a one-Page Sheet can't Turn at all). Before it is laid out, or while a resize holds
    // it, it can't Turn either way, and that is no edge.
    val canTurnPastSheet = { direction: TurnDirection ->
        val isLaidOut = strip.canTurnForward || strip.canTurnBackward || pageCount == 1
        opened != null && isPlaced && isLaidOut && !strip.isZoomed && !strip.canTurn(direction) &&
            state.canTurnPastSheet(direction)
    }
    val turnsPastSheet = if (state.setlist == null) {
        Modifier
    } else {
        Modifier
            .onPlaced { isPlaced = opened != null }
            .turnsPastSheet(canTurnPastSheet, state.setlist.entryId, actionSink)
    }
    PageStrip(
        state = strip,
        decoder = onPaper,
        onTap = { actionSink.sendAction(Action.ScreenClicked) },
        modifier = Modifier.fillMaxSize().then(turnsPastSheet),
        pageDescription = { page -> sheet.pageDescription(page, strings) },
        snapToPages = !state.scrollFreelyInPortrait,
    )

    TurnButtons(strip, state, actionSink, canTurnPastSheet)
}

/**
 * The Sheet could not be opened: the viewer's error, with Retry beside it and, in a Setlist, Skip,
 * which leaves this entry out of the rest of the reading pass. Tapping anywhere also retries.
 */
@Composable
private fun BoxScope.SheetError(
    decoder: DecoderState.Failed,
    state: ViewerState,
    actionSink: ActionSink,
    showDebug: Boolean,
) {
    EmptyListIndicator(
        model = ErrorStateListModel(
            failedOperationName = OPERATION_OPEN_SHEET,
            errorString = VglsStringId.ERROR_VIEWER_SHEET_NOT_LOADED.text(),
            error = decoder.cause,
        ),
        modifier = Modifier.fillMaxSize().clickable(onClick = decoder.retry),
        showDebug = showDebug,
        onBlack = true,
    )
    val entryId = state.setlist?.takeIf { it.current != null }?.entryId
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 32.dp),
    ) {
        Button(onClick = decoder.retry) {
            Text(VglsStringId.CTA_VIEWER_RETRY.text())
        }
        if (entryId != null) {
            Button(onClick = { actionSink.sendAction(Action.SkipEntry(entryId)) }) {
                Text(VglsStringId.CTA_VIEWER_SKIP.text())
            }
        }
    }
}

/**
 * Takes the Turn keys (a pedal sends the same keys) ahead of the strip when [canTurnPastSheet] says
 * they go past the Sheet, and asks for the neighbouring entry. Otherwise the strip has them as usual,
 * which while zoomed only resets the zoom.
 */
private fun Modifier.turnsPastSheet(
    canTurnPastSheet: (TurnDirection) -> Boolean,
    fromEntryId: Long?,
    actionSink: ActionSink,
) = onPreviewKeyEvent { event ->
    val direction = event.turnDirection() ?: return@onPreviewKeyEvent false
    if (!canTurnPastSheet(direction)) return@onPreviewKeyEvent false
    if (event.type == KeyEventType.KeyDown) actionSink.sendAction(Action.TurnPastSheet(direction, fromEntryId))
    true
}

private fun KeyEvent.turnDirection(): TurnDirection? = when (key) {
    Key.DirectionRight, Key.PageDown -> TurnDirection.FORWARD
    Key.DirectionLeft, Key.PageUp -> TurnDirection.BACKWARD
    else -> null
}

private fun PageStripState.canTurn(direction: TurnDirection) = when (direction) {
    TurnDirection.FORWARD -> canTurnForward
    TurnDirection.BACKWARD -> canTurnBackward
}

@Composable
private fun BoxScope.TurnButtons(
    strip: PageStripState,
    state: ViewerState,
    actionSink: ActionSink,
    canTurnPastSheet: (TurnDirection) -> Boolean,
) {
    if (state.isZoomedIn || strip.isZoomed) {
        return
    }
    val scope = rememberCoroutineScope()
    val fromEntryId = state.setlist?.entryId
    TurnButton(
        direction = TurnDirection.BACKWARD,
        canTurn = strip.canTurnBackward || canTurnPastSheet(TurnDirection.BACKWARD),
        visible = state.buttonsVisible,
        onClick = {
            actionSink.sendAction(Action.PrevButtonClicked)
            if (canTurnPastSheet(TurnDirection.BACKWARD)) {
                actionSink.sendAction(Action.TurnPastSheet(TurnDirection.BACKWARD, fromEntryId))
            } else {
                scope.launch { strip.turn(TurnDirection.BACKWARD) }
            }
        },
    )
    TurnButton(
        direction = TurnDirection.FORWARD,
        canTurn = strip.canTurnForward || canTurnPastSheet(TurnDirection.FORWARD),
        visible = state.buttonsVisible,
        onClick = {
            actionSink.sendAction(Action.NextButtonClicked)
            if (canTurnPastSheet(TurnDirection.FORWARD)) {
                actionSink.sendAction(Action.TurnPastSheet(TurnDirection.FORWARD, fromEntryId))
            } else {
                scope.launch { strip.turn(TurnDirection.FORWARD) }
            }
        },
    )
}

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

private const val OPERATION_OPEN_SHEET = "viewer.openSheet"

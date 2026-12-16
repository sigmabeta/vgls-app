package com.vgleadsheets.uitest

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.isSpecified

/**
 * The window the shell is hosted in. It fills the test's scene until a spec sets a size, so a spec
 * can turn the app between portrait and landscape as a rotation or a desktop resize would.
 */
class TestWindow {
    /** The window's size, or unspecified to fill the scene. */
    var size: DpSize by mutableStateOf(DpSize.Unspecified)

    /**
     * Whether the app reads [size] as its window's size through `LocalWindowInfo`, as it reads a real
     * window's, so its width class and short-window rules follow it. Off, the app reads the scene's.
     */
    var reportsSize: Boolean by mutableStateOf(false)

    /** Hosts [content] at [size], tagged [TAG] so a spec can measure against the window, not the scene. */
    @Composable
    fun Host(content: @Composable () -> Unit) {
        val sized = if (size.isSpecified) Modifier.requiredSize(size) else Modifier.fillMaxSize()
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
            Box(sized.testTag(TAG)) {
                if (reportsSize && size.isSpecified) {
                    val scene = LocalWindowInfo.current
                    val pixels = with(LocalDensity.current) { IntSize(size.width.roundToPx(), size.height.roundToPx()) }
                    val window = remember(scene, pixels) { SizedWindowInfo(scene, pixels) }
                    CompositionLocalProvider(LocalWindowInfo provides window, content = content)
                } else {
                    content()
                }
            }
        }
    }

    companion object {
        const val TAG = "uitest.window"
    }
}

/** The scene's window, but [containerSize] big. */
@OptIn(ExperimentalComposeUiApi::class)
private class SizedWindowInfo(scene: WindowInfo, override val containerSize: IntSize) : WindowInfo by scene

/**
 * Resizes the app's window to [width] by [height]: taller than wide reads as portrait, wider than
 * tall as landscape. The scene stays the same size, so pick sizes that fit inside it. With
 * [reportToApp] the app also reads this size as its window's (see [TestWindow.reportsSize]).
 */
fun VglsUiTest.setWindowSize(width: Dp, height: Dp, reportToApp: Boolean = false) {
    window.size = DpSize(width, height)
    window.reportsSize = reportToApp
}

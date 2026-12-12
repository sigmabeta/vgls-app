package com.vgleadsheets.uitest

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.isSpecified

/**
 * The window the shell is hosted in. It fills the test's scene until a spec sets a size, so a spec
 * can turn the app between portrait and landscape as a rotation or a desktop resize would.
 */
class TestWindow {
    /** The window's size, or unspecified to fill the scene. */
    var size: DpSize by mutableStateOf(DpSize.Unspecified)

    /** Hosts [content] at [size], tagged [TAG] so a spec can measure against the window, not the scene. */
    @Composable
    fun Host(content: @Composable () -> Unit) {
        val sized = if (size.isSpecified) Modifier.requiredSize(size) else Modifier.fillMaxSize()
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart) {
            Box(sized.testTag(TAG)) { content() }
        }
    }

    companion object {
        const val TAG = "uitest.window"
    }
}

/**
 * Resizes the app's window to [width] by [height]: taller than wide reads as portrait, wider than
 * tall as landscape. The scene stays the same size, so pick sizes that fit inside it.
 */
fun VglsUiTest.setWindowSize(width: Dp, height: Dp) {
    window.size = DpSize(width, height)
}

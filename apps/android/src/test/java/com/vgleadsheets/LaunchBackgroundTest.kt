package com.vgleadsheets

import androidx.compose.ui.graphics.toArgb
import com.vgleadsheets.ui.theme.VglsDark
import com.vgleadsheets.ui.theme.VglsLight
import java.io.File
import net.sigmabeta.sage.testing.assertLaunchBackgroundMatches
import org.junit.Test

/** Pins the launch window's background to the app's light and dark colour schemes. */
class LaunchBackgroundTest {
    @Test
    fun `the launch background is the theme's background`() = assertLaunchBackgroundMatches(
        resourceDirectory = File("src/main/res"),
        lightBackground = VglsLight.background.toArgb(),
        darkBackground = VglsDark.background.toArgb(),
    )
}

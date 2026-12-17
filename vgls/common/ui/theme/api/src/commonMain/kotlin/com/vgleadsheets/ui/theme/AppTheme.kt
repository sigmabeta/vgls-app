package com.vgleadsheets.ui.theme

import androidx.compose.runtime.Composable
import com.vgleadsheets.ui.fonts.museJazzFontFamily
import net.sigmabeta.sage.ui.theme.SageTheme
import net.sigmabeta.sage.ui.theme.SageThemeMenu

// [darkTheme] is tri-state to mirror the persisted `ThemeMode`: true pins dark, false pins light,
// and null follows the system setting.
@Composable
fun AppTheme(
    darkTheme: Boolean? = null,
    content: @Composable () -> Unit,
) {
    SageTheme(
        lightColors = VglsLight,
        darkColors = VglsDark,
        typography = vglsTypography(brand = museJazzFontFamily()),
        darkTheme = darkTheme,
        content = content,
    )
}

@Composable
fun AppThemeMenu(
    content: @Composable () -> Unit,
) {
    SageThemeMenu(
        menuColors = VglsMenu,
        typography = vglsTypography(brand = museJazzFontFamily()),
        content = content,
    )
}

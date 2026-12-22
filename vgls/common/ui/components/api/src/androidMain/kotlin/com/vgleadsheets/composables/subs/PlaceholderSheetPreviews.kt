package com.vgleadsheets.composables.subs

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.vgleadsheets.ui.theme.AppTheme
import net.sigmabeta.sage.ui.composables.previews.FullscreenBlack
import com.vgleadsheets.images.LoadingIndicatorConfig
import net.sigmabeta.sage.images.PdfSize
import kotlinx.collections.immutable.toImmutableList

@Preview
@Composable
private fun PortraitLoadingKirby() {
    FullscreenBlack(theme = { content -> AppTheme { content() } }) {
        SampleLoadingKirby()
    }
}

@Preview(widthDp = 600, heightDp = 400)
@Composable
private fun LandscapeLoadingKirby() {
    FullscreenBlack(theme = { content -> AppTheme { content() } }) {
        SampleLoadingKirby()
    }
}

@Preview
@Composable
private fun PortraitLoadingArms() {
    FullscreenBlack(theme = { content -> AppTheme { content() } }) {
        SampleLoadingArms()
    }
}

@Composable
private fun SampleLoadingKirby() {
    val loadingIndicatorConfig = LoadingIndicatorConfig(
        "A Trip to Alivel Mall",
        "Kirby and the Forgotten Land",
        listOf(
            "Hirokazu Ando",
        ).toImmutableList(),
        loaderSize = PdfSize.MEDIUM,
        pageNumber = 0
    )
    PlaceholderSheet(
        loadingIndicatorConfig = loadingIndicatorConfig,
        seed = 1234L,
        modifier = Modifier,
    )
}

@Composable
private fun SampleLoadingArms() {
    val loadingIndicatorConfig = LoadingIndicatorConfig(
        "Grand Prix (Title)",
        "Arms",
        listOf(
            "Atsuko Asahi",
            "Yasuaki Iwata"
        ).toImmutableList(),
        loaderSize = PdfSize.MEDIUM,
        pageNumber = 0
    )
    PlaceholderSheet(
        loadingIndicatorConfig = loadingIndicatorConfig,
        seed = 1234L,
        modifier = Modifier,
    )
}

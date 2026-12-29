package com.vgleadsheets.composables.previews.screens

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import net.sigmabeta.sage.testing.screenshot.DevicePreviews
import com.vgleadsheets.composables.previews.ListScreenPreview
import com.vgleadsheets.model.IgdbImages
import com.vgleadsheets.model.generator.FakeModelGenerator
import net.sigmabeta.sage.ui.StringGenerator
import com.vgleadsheets.remaster.home.Priority
import com.vgleadsheets.remaster.home.State
import com.vgleadsheets.remaster.home.modules.RngModule
import net.sigmabeta.sage.ui.list.currentWindowWidthClass
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.SheetPageCardListModel
import net.sigmabeta.sage.components.SheetPageListModel
import net.sigmabeta.sage.components.GridImageListModel
import net.sigmabeta.sage.home.HomeModuleSection
import net.sigmabeta.sage.home.HomeSectionState
import net.sigmabeta.sage.images.PdfSize
import net.sigmabeta.sage.images.SourceInfo
import net.sigmabeta.sage.list.WidthClass
import net.sigmabeta.sage.pdf.PdfConfigById
import net.sigmabeta.sage.ui.Icon
import net.sigmabeta.sage.ui.StringProvider
import com.vgleadsheets.composables.previews.rememberVglsStringProvider
import java.util.Random

@DevicePreviews
@Composable
internal fun HomeScreen(
    darkTheme: Boolean = isSystemInDarkTheme(),
    syntheticWidthClass: WidthClass = currentWindowWidthClass(),
) {
    val stringProvider = rememberVglsStringProvider()
    val screenState = homeScreenState(stringProvider)
    ListScreenPreview(
        screenState = screenState,
        syntheticWidthClass = syntheticWidthClass,
        darkTheme = darkTheme
    )
}

@DevicePreviews
@Composable
internal fun HomeScreenLoading(
    darkTheme: Boolean = isSystemInDarkTheme(),
    syntheticWidthClass: WidthClass = currentWindowWidthClass(),
) {
    val screenState = homeScreenLoadingState()
    ListScreenPreview(
        screenState = screenState,
        syntheticWidthClass = syntheticWidthClass,
        darkTheme = darkTheme
    )
}

@Suppress("MagicNumber")
private fun homeScreenState(stringProvider: StringProvider): State {
    val seed = 1234567L
    val random = Random(seed)
    val modelGenerator = FakeModelGenerator(
        random,
        seed,
        StringGenerator(random)
    )

    val sections = persistentListOf(
        sheetModule(modelGenerator),
        gameModule(modelGenerator),
        composerModule(modelGenerator),
        rngModule(stringProvider)
    )

    val screenState = State(
        sections = sections
    )
    return screenState
}

@Suppress("MagicNumber")
private fun homeScreenLoadingState(): State {
    val sections = persistentListOf(
        loadingModule(LoadingType.NOTIF, Priority.HIGHEST),
        loadingModule(LoadingType.PAGE, Priority.HIGH),
        loadingModule(LoadingType.COVER, Priority.HIGH),
        loadingModule(LoadingType.SQUARE, Priority.HIGH),
    )

    val screenState = State(
        sections = sections
    )
    return screenState
}

private fun rngModule(stringProvider: StringProvider): HomeSectionState {
    val rngModule = RngModule(stringProvider)

    return loadedSection("Rng", rngModule.priority, rngModule.content())
}

private fun sheetModule(modelGenerator: FakeModelGenerator) = loadedSection(
    id = "Songs",
    priority = Priority.HIGH.ordinal,
    section = HomeModuleSection(
        title = "Sick Songs",
        items = modelGenerator.randomSongs().map { song ->
            SheetPageCardListModel(
                SheetPageListModel(
                    dataId = song.id,
                    title = song.name,
                    pdfConfigById = PdfConfigById(
                        documentId = song.id,
                        isAltSelected = false,
                        pageNumber = 0,
                        pdfSize = PdfSize.MEDIUM,
                    ),
                    gameName = song.gameName,
                    clickAction = SageAction.Noop,
                    composers = persistentListOf(),
                    pageNumber = 0,
                )
            )
        }.toImmutableList(),
    ),
)

private fun gameModule(modelGenerator: FakeModelGenerator) = loadedSection(
    id = "Games",
    priority = Priority.MID.ordinal,
    section = HomeModuleSection(
        title = "Great Games",
        items = modelGenerator.randomGames().map { game ->
            GridImageListModel(
                dataId = game.id,
                name = game.name,
                sourceInfo = SourceInfo(game.imageUrl),
                aspectRatio = IgdbImages.COVER_ASPECT_RATIO,
                imagePlaceholder = Icon.Album,
                clickAction = SageAction.Noop
            )
        }.toImmutableList(),
    ),
)

private fun composerModule(modelGenerator: FakeModelGenerator) = loadedSection(
    id = "Composers",
    priority = Priority.LOW.ordinal,
    section = HomeModuleSection(
        title = "Cool Composers",
        items = modelGenerator.randomComposers().map { composer ->
            GridImageListModel(
                dataId = composer.id,
                name = composer.name,
                sourceInfo = SourceInfo.ofUrls(composer.imageUrls),
                imagePlaceholder = Icon.Person,
                clickAction = SageAction.Noop
            )
        }.toImmutableList(),
    ),
)

private fun loadedSection(id: String, priority: Int, section: HomeModuleSection) = HomeSectionState(
    id = id,
    priority = priority,
    lce = LCE.Content(section),
    hasEmitted = true,
    singleItemAsCard = true,
)

private fun loadingModule(loadingType: LoadingType, priority: Priority) = HomeSectionState(
    id = loadingType.name,
    priority = priority.ordinal,
    lce = LCE.Loading(loadingType.name),
    showHeader = loadingType != LoadingType.NOTIF,
    hasEmitted = true,
    loadingType = loadingType,
    loadingItemCount = LOADING_ITEM_COUNT,
)

/** As many placeholders as Home's own modules show. */
private const val LOADING_ITEM_COUNT = 5

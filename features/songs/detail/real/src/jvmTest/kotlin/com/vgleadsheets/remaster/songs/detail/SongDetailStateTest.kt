package com.vgleadsheets.remaster.songs.detail

import com.vgleadsheets.model.Part
import com.vgleadsheets.model.Song
import com.vgleadsheets.urlinfo.UrlInfo
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.LoadingItemListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.SectionListModel
import net.sigmabeta.sage.components.SinglePageListModel
import net.sigmabeta.sage.testing.FakeStringProvider
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongDetailStateTest {
    @Test
    fun `loading CTA section shows CTA placeholders`() {
        val state = State(song = LCE.Loading("song"))

        val ctaSection = state.toListItems(FakeStringProvider.throwing())
            .filterIsInstance<SectionListModel>()
            .single { it.dataId == "section.cta".hashCode().toLong() }
        val placeholders = ctaSection.sectionItems.filterIsInstance<LoadingItemListModel>()

        assertEquals(4, placeholders.size)
        assertEquals(List(4) { LoadingType.CTA }, placeholders.map { it.loadingType })
    }

    @Test
    fun `loaded song with loading CTA flags shows CTA placeholders`() {
        val state = State(
            song = LCE.Content(
                Song(
                    id = 1,
                    name = "Song",
                    filename = "song",
                    gameId = 1,
                    gameName = "Game",
                    game = null,
                    hasVocals = false,
                    pageCount = 1,
                    altPageCount = 1,
                    lyricPageCount = 0,
                    composers = null,
                    playCount = 0,
                    isFavorite = false,
                    isAvailableOffline = false,
                    isAltSelected = false,
                    lastModifiedOnServer = 1,
                    lastDownloaded = 0,
                )
            ),
            isFavorite = LCE.Loading("favorite"),
            isAvailableOffline = LCE.Loading("offline"),
            isAltSelected = LCE.Loading("alt"),
        )

        val ctaSection = state.toListItems(FakeStringProvider.ids())
            .filterIsInstance<SectionListModel>()
            .single { it.dataId == "section.cta".hashCode().toLong() }
        val placeholders = ctaSection.sectionItems.filterIsInstance<LoadingItemListModel>()

        assertEquals(3, placeholders.size)
        assertEquals(List(3) { LoadingType.CTA }, placeholders.map { it.loadingType })
    }

    @Test
    fun `a vocal part with no lyric pages warns on a one-page sheet`() {
        val card = onePageCard(part = Part.VOCAL)

        assertTrue(card.showLyricsWarning)
    }

    @Test
    fun `a part other than vocal shows no lyrics warning on a one-page sheet`() {
        val card = onePageCard(part = Part.C)

        assertFalse(card.showLyricsWarning)
    }

    private fun onePageCard(part: Part) = State(
        song = LCE.Content(
            Song(
                id = 1,
                name = "Song",
                filename = "song",
                gameId = 1,
                gameName = "Game",
                game = null,
                hasVocals = true,
                pageCount = 1,
                altPageCount = 1,
                lyricPageCount = 0,
                composers = null,
                playCount = 0,
                isFavorite = false,
                isAvailableOffline = false,
                isAltSelected = false,
                lastModifiedOnServer = 1,
                lastDownloaded = 0,
            )
        ),
        sheetUrlInfo = LCE.Content(UrlInfo(partId = part.apiId)),
        isFavorite = LCE.Content(false),
        isAvailableOffline = LCE.Content(false),
        isAltSelected = LCE.Content(false),
    ).toListItems(FakeStringProvider.ids())
        .filterIsInstance<SectionListModel>()
        .single { it.dataId == "section.song".hashCode().toLong() }
        .sectionItems
        .filterIsInstance<SinglePageListModel>()
        .single()
        .sheetPageCardModel
        .sheetPageModel
}

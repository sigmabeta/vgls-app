package com.vgleadsheets.remaster.games.detail

import com.vgleadsheets.model.Game
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.LoadingItemListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.SectionListModel
import net.sigmabeta.sage.testing.FakeStringProvider
import kotlin.test.Test
import kotlin.test.assertEquals

class GameDetailStateTest {
    @Test
    fun `loading CTA section shows CTA placeholders`() {
        val state = State(game = LCE.Loading("game"))

        val ctaSection = state.toListItems(FakeStringProvider.throwing())
            .filterIsInstance<SectionListModel>()
            .single { it.dataId == "section.cta".hashCode().toLong() }
        val placeholders = ctaSection.sectionItems.filterIsInstance<LoadingItemListModel>()

        assertEquals(2, placeholders.size)
        assertEquals(listOf(LoadingType.CTA, LoadingType.CTA), placeholders.map { it.loadingType })
    }

    @Test
    fun `loaded game with loading CTA flags shows CTA placeholders`() {
        val state = State(
            game = LCE.Content(
                Game(
                    id = 1,
                    name = "Game",
                    songs = null,
                    hasVocalSongs = false,
                    songCount = 1,
                    photoUrl = null,
                    sheetsPlayed = 0,
                    isFavorite = false,
                    isAvailableOffline = false,
                )
            ),
            isFavorite = LCE.Loading("favorite"),
            isAvailableOffline = LCE.Loading("offline"),
        )

        val ctaSection = state.toListItems(FakeStringProvider.throwing())
            .filterIsInstance<SectionListModel>()
            .single { it.dataId == "section.cta".hashCode().toLong() }
        val placeholders = ctaSection.sectionItems.filterIsInstance<LoadingItemListModel>()

        assertEquals(2, placeholders.size)
        assertEquals(listOf(LoadingType.CTA, LoadingType.CTA), placeholders.map { it.loadingType })
    }
}

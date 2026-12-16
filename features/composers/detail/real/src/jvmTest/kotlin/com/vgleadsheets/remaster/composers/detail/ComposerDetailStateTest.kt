package com.vgleadsheets.remaster.composers.detail

import com.vgleadsheets.model.Composer
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.LoadingItemListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.SectionListModel
import net.sigmabeta.sage.testing.FakeStringProvider
import kotlin.test.Test
import kotlin.test.assertEquals

class ComposerDetailStateTest {
    @Test
    fun `loading CTA section shows CTA placeholders`() {
        val state = State(composer = LCE.Loading("composer"))

        val ctaSection = state.toListItems(FakeStringProvider.throwing())
            .filterIsInstance<SectionListModel>()
            .single { it.dataId == "section.cta".hashCode().toLong() }
        val placeholders = ctaSection.sectionItems.filterIsInstance<LoadingItemListModel>()

        assertEquals(2, placeholders.size)
        assertEquals(listOf(LoadingType.CTA, LoadingType.CTA), placeholders.map { it.loadingType })
    }

    @Test
    fun `loaded composer with loading CTA flags shows CTA placeholders`() {
        val state = State(
            composer = LCE.Content(
                Composer(
                    id = 1,
                    name = "Composer",
                    songs = null,
                    songCount = 1,
                    photoUrl = null,
                    hasVocalSongs = false,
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

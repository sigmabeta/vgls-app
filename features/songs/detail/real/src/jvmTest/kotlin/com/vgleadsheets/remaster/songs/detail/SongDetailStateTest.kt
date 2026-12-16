package com.vgleadsheets.remaster.songs.detail

import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.LoadingItemListModel
import net.sigmabeta.sage.components.LoadingType
import net.sigmabeta.sage.components.SectionListModel
import net.sigmabeta.sage.testing.FakeStringProvider
import kotlin.test.Test
import kotlin.test.assertEquals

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
}

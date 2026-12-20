package com.vgleadsheets.remaster.tags.list

import com.vgleadsheets.model.tag.TagKey
import com.vgleadsheets.model.tag.TagValue
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.NameCaptionListModel
import net.sigmabeta.sage.testing.FakeStringProvider
import kotlin.test.Test
import kotlin.test.assertEquals

class TagListStateTest {
    private fun tagValue(id: Long, name: String) = TagValue(
        id = id,
        name = name,
        tagKeyId = 1L,
        tagKeyName = "Mood",
        songs = emptyList(),
    )

    @Test
    fun `row caption keeps one value name and does not pack the rest`() {
        val tagKey = TagKey(
            id = 7L,
            name = "Mood",
            values = listOf(
                tagValue(1L, "Calm"),
                tagValue(2L, "Energetic"),
                tagValue(3L, "Melancholy"),
            ),
        )

        val rows = State(tagKeys = LCE.Content(listOf(tagKey)))
            .toListItems(FakeStringProvider.ids())
            .filterIsInstance<NameCaptionListModel>()

        assertEquals(1, rows.size)
        assertEquals("Mood", rows.single().name)
        assertEquals("Calm", rows.single().caption)
    }

    @Test
    fun `row caption is empty when the tag key has no values`() {
        val tagKey = TagKey(id = 8L, name = "Instrument", values = null)

        val row = State(tagKeys = LCE.Content(listOf(tagKey)))
            .toListItems(FakeStringProvider.ids())
            .filterIsInstance<NameCaptionListModel>()
            .single()

        assertEquals("Instrument", row.name)
        assertEquals("", row.caption)
    }
}

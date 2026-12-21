package com.vgleadsheets.remaster.home.modules

import com.vgleadsheets.model.history.TagValuePlayCount
import com.vgleadsheets.model.tag.TagValue
import com.vgleadsheets.remaster.home.Action
import com.vgleadsheets.remaster.home.HomeModuleState
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.testing.stub
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.components.NameCaptionListModel
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.testing.FakeStringProvider
import org.junit.Assert.assertEquals
import org.junit.Test

class MostPlaysTagValuesModuleTest {
    private fun tagValue(id: Long, key: String, name: String) = TagValue(
        id = id,
        name = name,
        tagKeyId = id * 10,
        tagKeyName = key,
        songs = null,
    )

    @Test
    fun `each tag value keeps its name and tag key in separate fields`() {
        val values = (1L..5L).map { id -> tagValue(id, key = "Mood", name = "Value $id") }
        val pairs = values.map { value -> TagValuePlayCount(value.id, playCount = 9, mostRecentPlay = 0L) to value }
        val repository = stub<SongHistoryRepository>(
            "getMostPlaysTagValues" to { flowOf(pairs) },
        )
        val delayManager = object : DelayManager {
            override fun shouldDelay() = false
        }
        val module = MostPlaysTagValuesModule(
            songHistoryRepository = repository,
            stringProvider = FakeStringProvider.ids(),
            delayManager = delayManager,
        )

        val state = runBlocking {
            (module.setup().toList().last() as LCE.Content).data
        }

        val rows = state.items.filterIsInstance<NameCaptionListModel>()
        assertEquals(values.map { it.id }, rows.map { it.dataId })
        assertEquals(values.map { it.name }, rows.map { it.name })
        assertEquals(values.map { it.tagKeyName }, rows.map { it.caption })
        assertEquals(
            values.map { Action.MostPlaysTagValueClicked(it.id) },
            rows.map { it.clickAction },
        )
    }

    @Test
    fun `fewer than five played tag values leaves the section hidden`() {
        val values = (1L..4L).map { id -> tagValue(id, key = "Mood", name = "Value $id") }
        val pairs = values.map { value -> TagValuePlayCount(value.id, playCount = 9, mostRecentPlay = 0L) to value }
        val repository = stub<SongHistoryRepository>(
            "getMostPlaysTagValues" to { flowOf(pairs) },
        )
        val delayManager = object : DelayManager {
            override fun shouldDelay() = false
        }
        val module = MostPlaysTagValuesModule(
            songHistoryRepository = repository,
            stringProvider = FakeStringProvider.ids(),
            delayManager = delayManager,
        )

        val state: HomeModuleState = runBlocking {
            (module.setup().toList().last() as LCE.Content).data
        }

        assertEquals(false, state.shouldShow)
    }
}

package com.vgleadsheets.remaster.setlists

import com.vgleadsheets.analytics.RecordingVglsAnalytics
import com.vgleadsheets.analytics.RecordingVglsAnalytics.CustomEvent
import com.vgleadsheets.model.setlist.Setlist
import com.vgleadsheets.nav.Destination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.testing.FakeStringProvider
import net.sigmabeta.sage.testing.FakeTelemetry
import net.sigmabeta.sage.testing.RecordingHatchet
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SetlistsViewModelAnalyticsTest {
    private val dispatcher = StandardTestDispatcher()
    private val analytics = RecordingVglsAnalytics()
    private val telemetry = FakeTelemetry()
    private val eventDispatcher = RecordingEventDispatcher()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(
        repository: FakeSetlistRepository,
        pendingSongId: Long? = null,
    ): SetlistsViewModel {
        val dispatchers = testDispatchers(dispatcher)
        return SetlistsViewModel(
            pendingSongId = pendingSongId,
            stringProvider = FakeStringProvider.prefixed(),
            analytics = analytics,
            hatchet = RecordingHatchet(),
            dispatchers = dispatchers,
            delayManager = neverDelay(),
            eventDispatcher = eventDispatcher,
            showDebugProvider = showDebugProvider(dispatchers),
            setlistRepository = repository,
            setlistOfflineKeeper = FakeSetlistOfflineKeeper(),
            telemetry = telemetry,
        )
    }

    @Test
    fun `creating an empty Setlist logs setlist_create without a song and opens it`() = runTest(dispatcher) {
        val repository = FakeSetlistRepository()
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.sendAction(SetlistsAction.NewSetlistClicked)
        advanceUntilIdle()

        assertEquals(listOf<CustomEvent>(CustomEvent.SetlistCreate(withSong = false)), analytics.customEvents.toList())
        assertEquals(listOf("setlist_created with_song=off"), telemetry.actions())
        val createdId = repository.createdIds.single()
        val navigation = eventDispatcher.events.filterIsInstance<SageEvent.NavigateTo>().single()
        assertEquals(Destination.SETLIST_DETAIL.forId(createdId), navigation.destination)
    }

    @Test
    fun `creating a Setlist with a Song logs setlist_create with a Song and setlist_add_song`() =
        runTest(dispatcher) {
            val repository = FakeSetlistRepository()
            val viewModel = viewModel(repository, pendingSongId = SONG_ID)
            advanceUntilIdle()

            viewModel.sendAction(SetlistsAction.NewSetlistClicked)
            advanceUntilIdle()

            assertEquals(
                listOf<CustomEvent>(
                    CustomEvent.SetlistCreate(withSong = true),
                    CustomEvent.SetlistAddSong,
                ),
                analytics.customEvents.toList(),
            )
            assertEquals(listOf("setlist_created with_song=on", "setlist_song_added"), telemetry.actions())
            assertEquals(SONG_ID, repository.createdWithSong.single().second)
            assertIs<SageEvent.NavigateBack>(eventDispatcher.events.last())
        }

    @Test
    fun `adding a Song to an existing Setlist logs setlist_add_song`() = runTest(dispatcher) {
        val repository = FakeSetlistRepository(initialSetlists = listOf(setlist(SETLIST_ID)))
        val viewModel = viewModel(repository, pendingSongId = SONG_ID)
        advanceUntilIdle()

        viewModel.sendAction(SetlistsAction.SetlistClicked(SETLIST_ID))
        advanceUntilIdle()

        assertEquals(listOf<CustomEvent>(CustomEvent.SetlistAddSong), analytics.customEvents.toList())
        assertEquals(listOf("setlist_song_added"), telemetry.actions())
        assertEquals(listOf(SETLIST_ID to SONG_ID), repository.addedEntries)
    }

    @Test
    fun `opening a Setlist from the index logs no Setlist action event`() = runTest(dispatcher) {
        val repository = FakeSetlistRepository(initialSetlists = listOf(setlist(SETLIST_ID)))
        val viewModel = viewModel(repository)
        advanceUntilIdle()

        viewModel.sendAction(SetlistsAction.SetlistClicked(SETLIST_ID))
        advanceUntilIdle()

        assertTrue(analytics.customEvents.isEmpty())
        assertTrue(telemetry.calls.isEmpty())
        assertTrue(eventDispatcher.events.single() is SageEvent.NavigateTo)
    }

    private fun setlist(id: Long) = Setlist(id = id, name = "Show", createdAt = 0L, updatedAt = 0L)

    private companion object {
        const val SETLIST_ID = 1L
        const val SONG_ID = 7L
    }
}

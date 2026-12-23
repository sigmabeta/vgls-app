package com.vgleadsheets.remaster.composers.detail

import androidx.lifecycle.viewModelScope
import com.vgleadsheets.analytics.VglsAnalytics
import com.vgleadsheets.analytics.VglsAnalyticsScreen
import com.vgleadsheets.appcomm.VglsEvent
import com.vgleadsheets.model.Composer
import com.vgleadsheets.model.Game
import com.vgleadsheets.model.Song
import com.vgleadsheets.nav.Destination
import com.vgleadsheets.repository.ComposerRepository
import com.vgleadsheets.repository.FavoriteRepository
import com.vgleadsheets.repository.GameRepository
import com.vgleadsheets.repository.OfflineRepository
import com.vgleadsheets.repository.SongRepository
import com.vgleadsheets.telemetry.CatalogKind
import com.vgleadsheets.telemetry.CatalogTelemetry
import com.vgleadsheets.telemetry.VglsTelemetryAction
import com.vgleadsheets.telemetry.recordMark
import com.vgleadsheets.viewmodel.list.VglsListViewModel
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import net.sigmabeta.sage.appcomm.EventDispatcher
import net.sigmabeta.sage.appcomm.LCE
import net.sigmabeta.sage.appcomm.SageAction
import net.sigmabeta.sage.appcomm.SageEvent
import net.sigmabeta.sage.appcomm.asLce
import net.sigmabeta.sage.appcomm.rethrowIfCancelled
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.debug.ShowDebugProvider
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.list.DelayManager
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.telemetry.Telemetry
import net.sigmabeta.sage.ui.StringProvider

@AssistedInject
class ComposerDetailViewModel(
    @Assisted private val idArg: Long,
    override val stringProvider: StringProvider,
    override val analytics: VglsAnalytics,
    override val hatchet: Hatchet,
    override val dispatchers: SageDispatchers,
    override val delayManager: DelayManager,
    override val eventDispatcher: EventDispatcher,
    override val showDebugProvider: ShowDebugProvider,
    private val songRepository: SongRepository,
    private val composerRepository: ComposerRepository,
    private val gameRepository: GameRepository,
    private val favoriteRepository: FavoriteRepository,
    private val offlineRepository: OfflineRepository,
    private val telemetry: Telemetry,
    private val catalogTelemetry: CatalogTelemetry,
) : VglsListViewModel<State>() {
    override val screenIdentifier = VglsAnalyticsScreen.DETAIL_COMPOSER

    private var isViewRecorded = false

    override fun initialState() = State()

    init {
        sendAction(SageAction.InitWithId(idArg))
    }

    override fun handleAction(action: SageAction) {
        when (action) {
            is SageAction.InitWithId -> startLoading(action.id)
            is Action.SongClicked -> onSongClicked(action.id)
            is Action.GameClicked -> onGameClicked(action.id)
            is Action.PhotoCreditClicked -> openUrl(action.url)
            is Action.PhotoLicenseClicked -> openUrl(action.url)
            is Action.AddFavoriteClicked -> onAddFavoriteClicked()
            is Action.RemoveFavoriteClicked -> onRemoveFavoriteClicked()
            is Action.EnableOfflineClicked -> onEnableOfflineClicked()
            is Action.DisableOfflineClicked -> onDisableOfflineClicked()
        }
    }

    private fun startLoading(id: Long) {
        fetchComposer(id)
        fetchSongs(id)
        fetchGames()
        checkOfflineStatus(id)
        checkFavoriteStatus(id)
    }

    private fun fetchComposer(composerId: Long) {
        updateComposer(LCE.Loading(LOAD_OPERATION_COMPOSER))
        composerRepository.getComposer(composerId)
            .asLce(LOAD_OPERATION_COMPOSER)
            .onEach { updateComposer(it) }
            .runInBackground()
    }

    private fun fetchSongs(composerId: Long) {
        updateSongs(LCE.Loading(LOAD_OPERATION_SONGS))
        songRepository
            .getSongsForComposer(composerId)
            .asLce(LOAD_OPERATION_SONGS)
            .onEach { updateSongs(it) }
            .runInBackground()
    }

    private fun fetchGames() {
        updateGames(LCE.Loading(LOAD_OPERATION_GAMES))
        internalUiState
            .map { state -> state.songs }
            .map { songs -> songLCEtoGameLCE(songs) }
            .catch {
                rethrowIfCancelled(it)
                updateGames(LCE.Error(LOAD_OPERATION_GAMES, it))
            }
            .onEach { gamesLCE -> updateGames(gamesLCE) }
            .runInBackground()
    }

    private suspend fun songLCEtoGameLCE(songs: LCE<List<Song>>) = when (songs) {
        is LCE.Content -> LCE.Content(getUniqueGames(songs.data))
        is LCE.Error -> LCE.Uninitialized
        is LCE.Loading -> LCE.Loading(LOAD_OPERATION_GAMES)
        LCE.Uninitialized -> LCE.Uninitialized
    }

    private suspend fun getUniqueGames(songs: List<Song>): List<Game> {
        val games = songs
            .mapNotNull { song ->
                gameRepository
                    .getGame(song.gameId)
                    .firstOrNull()
            }
            .distinctBy { it.id }

        return games
    }

    private fun checkOfflineStatus(id: Long) {
        updateIsAvailableOffline(LCE.Loading(LOAD_OPERATION_IS_OFFLINE))
        offlineRepository
            .isOfflineComposer(id)
            .asLce(LOAD_OPERATION_IS_OFFLINE)
            .onEach { updateIsAvailableOffline(it) }
            .runInBackground()
    }

    private fun checkFavoriteStatus(id: Long) {
        updateIsFavorite(LCE.Loading(LOAD_OPERATION_IS_FAVORITE))
        favoriteRepository
            .isFavoriteComposer(id)
            .asLce(LOAD_OPERATION_IS_FAVORITE)
            .onEach { updateIsFavorite(it) }
            .runInBackground()
    }

    private fun onAddFavoriteClicked() {
        val state = internalUiState.value
        val composer = state.composer
        if (composer !is LCE.Content) return

        updateIsFavorite(LCE.Loading(LOAD_OPERATION_IS_FAVORITE))
        viewModelScope.launch(dispatchers.disk) {
            favoriteRepository.addFavoriteComposer(composer.data.id)
            recordFavorite(was = state.isFavorite, now = true)
        }
    }

    private fun onRemoveFavoriteClicked() {
        val state = internalUiState.value
        val composer = state.composer
        if (composer !is LCE.Content) return

        updateIsFavorite(LCE.Loading(LOAD_OPERATION_IS_FAVORITE))
        viewModelScope.launch(dispatchers.disk) {
            favoriteRepository.removeFavoriteComposer(composer.data.id)
            recordFavorite(was = state.isFavorite, now = false)
        }
    }

    private fun onEnableOfflineClicked() {
        val state = internalUiState.value
        val composer = state.composer
        if (composer !is LCE.Content) return

        updateIsAvailableOffline(LCE.Loading(LOAD_OPERATION_IS_OFFLINE))
        viewModelScope.launch(dispatchers.disk) {
            offlineRepository.addOfflineComposer(composer.data.id)
            recordOffline(was = state.isAvailableOffline, now = true)
        }
    }

    private fun onDisableOfflineClicked() {
        val state = internalUiState.value
        val composer = state.composer
        if (composer !is LCE.Content) return

        updateIsAvailableOffline(LCE.Loading(LOAD_OPERATION_IS_OFFLINE))
        viewModelScope.launch(dispatchers.disk) {
            offlineRepository.removeOfflineComposer(composer.data.id)
            recordOffline(was = state.isAvailableOffline, now = false)
        }
    }

    private fun recordFavorite(was: LCE<Boolean>, now: Boolean) =
        telemetry.recordMark(VglsTelemetryAction.FAVORITE_TOGGLED, CatalogKind.COMPOSER, was.contentOrNull(), now)

    private fun recordOffline(was: LCE<Boolean>, now: Boolean) =
        telemetry.recordMark(VglsTelemetryAction.OFFLINE_TOGGLED, CatalogKind.COMPOSER, was.contentOrNull(), now)

    private fun LCE<Boolean>.contentOrNull(): Boolean? = (this as? LCE.Content)?.data

    private fun onSongClicked(id: Long) {
        emitEvent(
            SageEvent.NavigateTo(
                Destination.SONG_DETAIL.forId(id),
                Destination.COMPOSER_DETAIL.name
            )
        )
    }

    private fun onGameClicked(id: Long) {
        emitEvent(
            SageEvent.NavigateTo(
                Destination.GAME_DETAIL.forId(id),
                Destination.COMPOSER_DETAIL.name
            )
        )
    }

    private fun openUrl(url: String) {
        emitEvent(VglsEvent.OpenUrl(url))
    }

    private fun updateComposer(composer: LCE<Composer>) {
        if (composer is LCE.Content) {
            val composerData = composer.data

            analytics.logComposerView(
                composerName = composerData.name,
            )
            recordViewOnce(composerData)
        }

        updateState {
            it.copy(
                composer = composer,
            )
        }
    }

    private fun updateSongs(songs: LCE<List<Song>>) {
        updateState {
            it.copy(
                songs = songs,
            )
        }
    }

    private fun updateGames(games: LCE<List<Game>>) {
        updateState {
            it.copy(
                games = games,
            )
        }
    }

    /** The composer is loaded again whenever its row changes, as marking it a favorite does; that is not another view. */
    private fun recordViewOnce(composer: Composer) {
        if (isViewRecorded) return
        isViewRecorded = true
        catalogTelemetry.recordComposerView(id = composer.id, name = composer.name)
    }

    private fun updateIsAvailableOffline(isAvailableOffline: LCE<Boolean>) {
        updateState {
            it.copy(
                isAvailableOffline = isAvailableOffline
            )
        }
    }

    private fun updateIsFavorite(isFavorite: LCE<Boolean>) {
        updateState {
            it.copy(
                isFavorite = isFavorite,
            )
        }
    }

    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(@Assisted idArg: Long): ComposerDetailViewModel
    }

    companion object {
        internal const val LOAD_OPERATION_COMPOSER = "composers.detail"
        internal const val LOAD_OPERATION_SONGS = "composers.detail.songs"
        internal const val LOAD_OPERATION_GAMES = "composers.detail.games"
        internal const val LOAD_OPERATION_IS_FAVORITE = "composers.detail.favorite"
        internal const val LOAD_OPERATION_IS_OFFLINE = "composers.detail.offline"
    }
}

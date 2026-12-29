package com.vgleadsheets.repository.di

import com.vgleadsheets.repository.RetainingSheetRetention
import com.vgleadsheets.appcomm.ActionDeserializer
import com.vgleadsheets.database.android.dao.TransactionDao
import com.vgleadsheets.database.dao.ComposerAliasDataSource
import com.vgleadsheets.database.dao.ComposerDataSource
import com.vgleadsheets.database.dao.DbStatisticsDataSource
import com.vgleadsheets.database.dao.GameAliasDataSource
import com.vgleadsheets.database.dao.GameDataSource
import com.vgleadsheets.database.dao.SongAliasDataSource
import com.vgleadsheets.database.dao.SongDataSource
import com.vgleadsheets.database.dao.TagKeyDataSource
import com.vgleadsheets.database.dao.TagValueDataSource
import com.vgleadsheets.database.source.AlternateSettingDataSource
import com.vgleadsheets.database.source.ComposerPlayCountDataSource
import com.vgleadsheets.database.source.FavoriteComposerDataSource
import com.vgleadsheets.database.source.FavoriteGameDataSource
import com.vgleadsheets.database.source.FavoriteSongDataSource
import com.vgleadsheets.database.source.GamePlayCountDataSource
import com.vgleadsheets.database.source.OfflineComposerDataSource
import com.vgleadsheets.database.source.OfflineGameDataSource
import com.vgleadsheets.database.source.OfflineSongDataSource
import com.vgleadsheets.database.source.OfflineUpdateResultDataSource
import com.vgleadsheets.database.source.PendingSheetChangeDataSource
import com.vgleadsheets.database.source.SearchHistoryDataSource
import com.vgleadsheets.database.source.SetlistDataSource
import com.vgleadsheets.database.source.SetlistUpkeepDataSource
import com.vgleadsheets.database.source.SongHistoryDataSource
import com.vgleadsheets.database.source.SongPlayCountDataSource
import com.vgleadsheets.database.source.TagValuePlayCountDataSource
import com.vgleadsheets.database.source.RetainedSheetDataSource
import com.vgleadsheets.downloader.SheetFileStore
import com.vgleadsheets.network.VglsApi
import com.vgleadsheets.network.VgmMetadataApi
import com.vgleadsheets.offline.AppForegroundSignal
import com.vgleadsheets.notif.NotifManager
import com.vgleadsheets.repository.ComposerPhotoUpdater
import com.vgleadsheets.repository.ComposerRepository
import com.vgleadsheets.repository.RealComposerRepository
import com.vgleadsheets.repository.DbUpdater
import com.vgleadsheets.repository.RealDbUpdater
import com.vgleadsheets.repository.FavoriteRepository
import com.vgleadsheets.repository.RealFavoriteRepository
import com.vgleadsheets.repository.GameRepository
import com.vgleadsheets.repository.RealGameRepository
import com.vgleadsheets.repository.KeptSongs
import com.vgleadsheets.repository.OfflineRepository
import com.vgleadsheets.repository.RealOfflineRepository
import com.vgleadsheets.repository.RandomRepository
import com.vgleadsheets.repository.RealRandomRepository
import com.vgleadsheets.repository.RealSetlistRepository
import com.vgleadsheets.repository.SearchRepository
import com.vgleadsheets.repository.RealSearchRepository
import com.vgleadsheets.repository.SetlistOfflineRepository
import com.vgleadsheets.repository.RealSetlistOfflineRepository
import com.vgleadsheets.repository.SetlistRepository
import com.vgleadsheets.downloader.SheetRetention
import com.vgleadsheets.repository.SongFileNames
import com.vgleadsheets.repository.SongLookup
import com.vgleadsheets.repository.SongRepository
import com.vgleadsheets.repository.RealSongRepository
import com.vgleadsheets.repository.TagRepository
import com.vgleadsheets.repository.RealTagRepository
import com.vgleadsheets.repository.IgdbCoverUpdater
import com.vgleadsheets.repository.UpdateManager
import com.vgleadsheets.repository.RealUpdateManager
import com.vgleadsheets.repository.history.SongHistoryRepository
import com.vgleadsheets.repository.history.RealSongHistoryRepository
import com.vgleadsheets.repository.history.UserContentGenerator
import com.vgleadsheets.repository.history.RealUserContentGenerator
import com.vgleadsheets.repository.history.UserContentMigrator
import com.vgleadsheets.repository.history.RealUserContentMigrator
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import net.sigmabeta.sage.coroutines.SageDispatchers
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.storage.common.Storage
import net.sigmabeta.sage.settings.GeneralSettingsManager
import net.sigmabeta.sage.time.TimeProvider
import net.sigmabeta.sage.ui.StringProvider

@BindingContainer
@ContributesTo(AppScope::class)
object RepositoryModule {
    @Provides
    @SingleIn(AppScope::class)
    fun provideSongRepository(
        songDataSource: SongDataSource,
        songAliasDataSource: SongAliasDataSource,
        alternateSettingDataSource: AlternateSettingDataSource,
    ): SongRepository = RealSongRepository(
        songDataSource,
        songAliasDataSource,
        alternateSettingDataSource,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideGameRepository(
        gameDataSource: GameDataSource,
    ): GameRepository = RealGameRepository(
        gameDataSource,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideComposerRepository(
        composerDataSource: ComposerDataSource,
    ): ComposerRepository = RealComposerRepository(
        composerDataSource,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideRandomRepository(
        songDataSource: SongDataSource,
        gameDataSource: GameDataSource,
        composerDataSource: ComposerDataSource,
        hatchet: Hatchet,
    ): RandomRepository = RealRandomRepository(
        songDataSource,
        composerDataSource,
        gameDataSource,
        hatchet,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideSearchRepository(
        searchHistoryDataSource: SearchHistoryDataSource,
        songDataSource: SongDataSource,
        songAliasDataSource: SongAliasDataSource,
        gameDataSource: GameDataSource,
        gameAliasDataSource: GameAliasDataSource,
        composerDataSource: ComposerDataSource,
        composerAliasDataSource: ComposerAliasDataSource,
    ): SearchRepository = RealSearchRepository(
        searchHistoryDataSource,
        songDataSource,
        songAliasDataSource,
        gameDataSource,
        gameAliasDataSource,
        composerDataSource,
        composerAliasDataSource,
    )

    @Provides
    @SingleIn(AppScope::class)
    @Suppress("LongParameterList")
    fun provideUpdateManager(
        vglsApi: VglsApi,
        dbUpdater: DbUpdater,
        threeTenTime: TimeProvider,
        dispatchers: SageDispatchers,
        actionDeserializer: ActionDeserializer,
        hatchet: Hatchet,
        dbStatisticsDataSource: DbStatisticsDataSource,
        coroutineScope: CoroutineScope,
        notifManager: NotifManager,
        stringProvider: StringProvider,
        igdbCoverUpdater: IgdbCoverUpdater,
        composerPhotoUpdater: ComposerPhotoUpdater,
    ): UpdateManager = RealUpdateManager(
        vglsApi,
        dbUpdater,
        dbStatisticsDataSource,
        threeTenTime,
        actionDeserializer,
        hatchet,
        dispatchers,
        coroutineScope,
        notifManager,
        stringProvider,
        igdbCoverUpdater,
        composerPhotoUpdater,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideIgdbCoverUpdater(
        vgmMetadataApi: VgmMetadataApi,
        transactionDao: TransactionDao,
        gameDataSource: GameDataSource,
        storage: Storage,
        hatchet: Hatchet,
    ): IgdbCoverUpdater = IgdbCoverUpdater(vgmMetadataApi, gameDataSource, transactionDao, storage, hatchet)

    @Provides
    @SingleIn(AppScope::class)
    fun provideComposerPhotoUpdater(
        vgmMetadataApi: VgmMetadataApi,
        transactionDao: TransactionDao,
        composerDataSource: ComposerDataSource,
        storage: Storage,
        hatchet: Hatchet,
    ): ComposerPhotoUpdater =
        ComposerPhotoUpdater(vgmMetadataApi, composerDataSource, transactionDao, storage, hatchet)

    @Provides
    @SingleIn(AppScope::class)
    @Suppress("LongParameterList")
    fun provideDbUpdater(
        vglsApi: VglsApi,
        transactionDao: TransactionDao,
        threeTenTime: TimeProvider,
        dispatchers: SageDispatchers,
        hatchet: Hatchet,
        composerAliasDataSource: ComposerAliasDataSource,
        composerDataSource: ComposerDataSource,
        dbStatisticsDataSource: DbStatisticsDataSource,
        gameAliasDataSource: GameAliasDataSource,
        gameDataSource: GameDataSource,
        songDataSource: SongDataSource,
        tagKeyDataSource: TagKeyDataSource,
        tagValueDataSource: TagValueDataSource,
        songAliasDataSource: SongAliasDataSource,
        sheetRetention: SheetRetention,
        pendingSheetChangeDataSource: PendingSheetChangeDataSource,
    ): DbUpdater = RealDbUpdater(
        vglsApi,
        transactionDao,
        threeTenTime,
        dispatchers,
        hatchet,
        composerAliasDataSource,
        composerDataSource,
        gameAliasDataSource,
        gameDataSource,
        songDataSource,
        songAliasDataSource,
        tagKeyDataSource,
        tagValueDataSource,
        dbStatisticsDataSource,
        sheetRetention,
        pendingSheetChangeDataSource,
    )

    /** Keeps the last readable copy of each kept Song's Sheets until its replacement downloads whole. */
    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetRetention(
        store: SheetFileStore,
        retainedSheetDataSource: RetainedSheetDataSource,
        pendingSheetChangeDataSource: PendingSheetChangeDataSource,
        offlineSongDataSource: OfflineSongDataSource,
        offlineGameDataSource: OfflineGameDataSource,
        offlineComposerDataSource: OfflineComposerDataSource,
        setlistUpkeepDataSource: SetlistUpkeepDataSource,
        songDataSource: SongDataSource,
        timeProvider: TimeProvider,
        hatchet: Hatchet,
        dispatchers: SageDispatchers,
        coroutineScope: CoroutineScope,
        foreground: AppForegroundSignal,
    ): SheetRetention = RetainingSheetRetention(
        store = store,
        records = retainedSheetDataSource,
        pendingChanges = pendingSheetChangeDataSource,
        protectedSongs = KeptSongs(
            offlineSongDataSource,
            offlineGameDataSource,
            offlineComposerDataSource,
            songDataSource,
            setlistUpkeepDataSource,
            confined = dispatchers.disk.limitedParallelism(1),
        ),
        fileNames = SongFileNames(songDataSource),
        timeProvider = timeProvider,
        hatchet = hatchet,
        updates = CoroutineScope(coroutineScope.coroutineContext + dispatchers.disk),
        confined = dispatchers.disk.limitedParallelism(1),
        foreground = foreground.isForeground,
    )

    @Provides
    @SingleIn(AppScope::class)
    @Suppress("LongParameterList")
    fun provideSongHistoryRepository(
        dispatchers: SageDispatchers,
        hatchet: Hatchet,
        songHistoryDataSource: SongHistoryDataSource,
        gamePlayCountDataSource: GamePlayCountDataSource,
        composerPlayCountDataSource: ComposerPlayCountDataSource,
        songPlayCountDataSource: SongPlayCountDataSource,
        gameDataSource: GameDataSource,
        composerDataSource: ComposerDataSource,
        songDataSource: SongDataSource,
        coroutineScope: CoroutineScope,
        tagValuePlayCountDataSource: TagValuePlayCountDataSource,
        tagValueDataSource: TagValueDataSource,
    ): SongHistoryRepository = RealSongHistoryRepository(
        songHistoryDataSource,
        gamePlayCountDataSource,
        composerPlayCountDataSource,
        songPlayCountDataSource,
        tagValuePlayCountDataSource,
        gameDataSource,
        composerDataSource,
        tagValueDataSource,
        songDataSource,
        coroutineScope,
        dispatchers,
        hatchet,
        songCatalogChanges = songDataSource.getHighestId(),
        gameCatalogChanges = gameDataSource.getHighestId(),
        composerCatalogChanges = composerDataSource.getHighestId(),
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideFavoriteRepository(
        songDataSource: SongDataSource,
        gameDataSource: GameDataSource,
        composerDataSource: ComposerDataSource,
        favoriteSongDataSource: FavoriteSongDataSource,
        favoriteGameDataSource: FavoriteGameDataSource,
        favoriteComposerDataSource: FavoriteComposerDataSource,
    ): FavoriteRepository = RealFavoriteRepository(
        songDataSource,
        gameDataSource,
        composerDataSource,
        favoriteSongDataSource,
        favoriteGameDataSource,
        favoriteComposerDataSource,
        songCatalogChanges = songDataSource.getHighestId(),
        gameCatalogChanges = gameDataSource.getHighestId(),
        composerCatalogChanges = composerDataSource.getHighestId(),
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideSetlistRepository(
        setlistDataSource: SetlistDataSource,
        songDataSource: SongDataSource,
        timeProvider: TimeProvider,
    ): SetlistRepository = RealSetlistRepository(
        setlistDataSource,
        SongLookup(songDataSource::getOneByIdOrNull),
        timeProvider,
        songDataSource.getHighestId(),
    )

    /**
     * The catalog's highest Song id stands in for "the Songs changed": Room re-runs it on every change.
     * The updater's completed refreshes say when a refresh has also deleted the Sheets it changed.
     */
    @Provides
    @SingleIn(AppScope::class)
    fun provideSetlistOfflineRepository(
        setlistUpkeepDataSource: SetlistUpkeepDataSource,
        songDataSource: SongDataSource,
        timeProvider: TimeProvider,
        dbUpdater: DbUpdater,
    ): SetlistOfflineRepository = RealSetlistOfflineRepository(
        setlistUpkeepDataSource,
        SongLookup(songDataSource::getOneByIdOrNull),
        timeProvider,
        catalogChanges = songDataSource.getHighestId(),
        catalogRefreshes = dbUpdater.completedRefreshes,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideOfflineRepository(
        songDataSource: SongDataSource,
        composerDataSource: ComposerDataSource,
        gameDataSource: GameDataSource,
        offlineSongDataSource: OfflineSongDataSource,
        offlineComposerDataSource: OfflineComposerDataSource,
        offlineGameDataSource: OfflineGameDataSource,
        offlineUpdateResultDataSource: OfflineUpdateResultDataSource,
        dbStatisticsDataSource: DbStatisticsDataSource,
        threeTenTime: TimeProvider,
    ): OfflineRepository = RealOfflineRepository(
        songDataSource,
        composerDataSource,
        gameDataSource,
        offlineSongDataSource,
        offlineComposerDataSource,
        offlineGameDataSource,
        offlineUpdateResultDataSource,
        dbStatisticsDataSource,
        threeTenTime,
        songCatalogChanges = songDataSource.getHighestId(),
        composerCatalogChanges = composerDataSource.getHighestId(),
        gameCatalogChanges = gameDataSource.getHighestId(),
    )

    @Provides
    @SingleIn(AppScope::class)
    fun provideTagRepository(
        tagKeyDataSource: TagKeyDataSource,
        tagValueDataSource: TagValueDataSource,
    ): TagRepository = RealTagRepository(
        tagKeyDataSource,
        tagValueDataSource,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun providesUserContentGenerator(
        songHistoryRepository: SongHistoryRepository,
        songDataSource: SongDataSource,
        hatchet: Hatchet
    ): UserContentGenerator = RealUserContentGenerator(
        songHistoryRepository = songHistoryRepository,
        songDataSource = songDataSource,
        hatchet = hatchet,
    )

    @Provides
    @SingleIn(AppScope::class)
    fun providesUserContentMigrator(
        songHistoryRepository: SongHistoryRepository,
        songDataSource: SongDataSource,
        settingsManager: GeneralSettingsManager,
        coroutineScope: CoroutineScope,
        dispatchers: SageDispatchers,
        hatchet: Hatchet
    ): UserContentMigrator = RealUserContentMigrator(
        songHistoryRepository = songHistoryRepository,
        songDataSource = songDataSource,
        settingsManager = settingsManager,
        hatchet = hatchet,
        coroutineScope = coroutineScope,
        dispatchers = dispatchers,
    )
}

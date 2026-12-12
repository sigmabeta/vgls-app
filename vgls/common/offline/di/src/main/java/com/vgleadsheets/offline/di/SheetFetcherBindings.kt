package com.vgleadsheets.offline.di

import com.vgleadsheets.downloader.NetworkSheetFetcher
import com.vgleadsheets.downloader.SheetFetcher
import com.vgleadsheets.network.SheetDownloadApi
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import net.sigmabeta.sage.di.AppScope

/**
 * Where the Sheet store downloads from: the Sheet download API. Its own container, so the UI specs'
 * graph can replace it with a PDF server it controls and keep the rest of [OfflineBindings].
 */
@BindingContainer
@ContributesTo(AppScope::class)
object SheetFetcherBindings {
    @Provides
    @SingleIn(AppScope::class)
    fun provideSheetFetcher(sheetDownloadApi: SheetDownloadApi): SheetFetcher = NetworkSheetFetcher(sheetDownloadApi)
}

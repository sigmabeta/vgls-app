package com.vgleadsheets.uitest.harness

import com.vgleadsheets.downloader.SheetFetcher
import com.vgleadsheets.offline.di.SheetFetcherBindings
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import net.sigmabeta.sage.di.AppScope

/**
 * The UI specs' Sheet downloads: the shared offline wiring's store fetches from the
 * [ControllableSheetFetcher] a spec holds, releases and fails, in place of the Sheet download API.
 */
@BindingContainer
@ContributesTo(AppScope::class, replaces = [SheetFetcherBindings::class])
object TestSheetFetcherBindings {
    @Provides
    fun provideSheetFetcher(server: ControllableSheetFetcher): SheetFetcher = server
}

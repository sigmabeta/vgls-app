package com.vgleadsheets.di.images

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import dev.zacsweers.metro.SingleIn
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.vgleadsheets.bitmaps.FakePdfImageGenerator
import com.vgleadsheets.downloader.FakeSheetDownloader
import com.vgleadsheets.downloader.RealSheetDownloader
import com.vgleadsheets.downloader.SheetDownloader
import com.vgleadsheets.images.FakeOtherImageDecoder
import com.vgleadsheets.images.FakeOtherImageFetcher
import com.vgleadsheets.images.LoadingIndicatorFetcher
import com.vgleadsheets.images.LoadingIndicatorKeyer
import com.vgleadsheets.downloader.SheetRetention
import com.vgleadsheets.pdf.DeletingRenderFailureHandler
import com.vgleadsheets.pdf.PartCacheKeyHook
import com.vgleadsheets.pdf.VglsPdfRenderTrace
import com.vgleadsheets.pdf.fake.FakePdfImageDecoder
import com.vgleadsheets.pdf.fake.FakePdfImageKeyer
import com.vgleadsheets.urlinfo.UrlInfoProvider
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Named
import dev.zacsweers.metro.Provides
import net.sigmabeta.sage.di.AppScope
import net.sigmabeta.sage.logging.Hatchet
import net.sigmabeta.sage.pdf.PdfImageDecoder
import net.sigmabeta.sage.pdf.PdfImageFetcher
import net.sigmabeta.sage.pdf.PdfImageKeyer
import okhttp3.OkHttpClient
import okio.FileSystem

@BindingContainer
@ContributesTo(AppScope::class)
object ImagesComponentsModule {
    @Provides
    fun provideLoadingIndicatorKeyer(): LoadingIndicatorKeyer = LoadingIndicatorKeyer()

    /** One keyer, reading the kept copies as they stand, so a thumbnail of an updated copy redraws. */
    @Provides
    @SingleIn(AppScope::class)
    fun providePdfImageKeyer(
        urlInfoProvider: UrlInfoProvider,
        sheetRetention: SheetRetention,
        coroutineScope: CoroutineScope,
    ): PdfImageKeyer {
        val kept = sheetRetention.retained.stateIn(coroutineScope, SharingStarted.Eagerly, emptyList())
        return PdfImageKeyer(hook = PartCacheKeyHook(urlInfoProvider) { kept.value })
    }

    @Provides
    fun providePdfImageDecoderFactory(
        hatchet: Hatchet,
        sheetRetention: SheetRetention,
    ): PdfImageDecoder.Factory = PdfImageDecoder.Factory(
        hatchet = hatchet,
        trace = VglsPdfRenderTrace,
        failureHandler = DeletingRenderFailureHandler(sheetRetention, hatchet),
    )

    @Provides
    fun providePdfImageFetcherFactory(
        sheetDownloader: SheetDownloader,
    ): PdfImageFetcher.Factory = PdfImageFetcher.Factory(
        fileSource = sheetDownloader,
        fileSystem = FileSystem.SYSTEM,
    )

    @Provides
    fun provideFakeOtherImageFetcherFactory(): FakeOtherImageFetcher.Factory = FakeOtherImageFetcher.Factory()

    @Provides
    fun provideFakeOtherImageDecoderFactory(): FakeOtherImageDecoder.Factory = FakeOtherImageDecoder.Factory()

    @Provides
    fun provideFakePdfImageKeyer(urlInfoProvider: UrlInfoProvider): FakePdfImageKeyer = FakePdfImageKeyer(
        urlInfoProvider = urlInfoProvider
    )

    @Provides
    fun provideFakePdfImageDecoderFactory(
        generator: FakePdfImageGenerator
    ): FakePdfImageDecoder.Factory = FakePdfImageDecoder.Factory(
        generator = generator,
    )

    @Provides
    fun provideSheetDownloader(
        @Named("VglsPdfUrl") baseUrl: String?,
        fakeSheetDownloader: FakeSheetDownloader,
        realSheetDownloader: RealSheetDownloader,
    ): SheetDownloader = if (baseUrl != null) {
        realSheetDownloader
    } else {
        fakeSheetDownloader
    }

    @Provides
    @Named("RealPdfImageLoaderBuilder")
    fun providesRealComponentRegistryBuilderFunction(
        loadingIndicatorKeyer: LoadingIndicatorKeyer,
        loadingIndicatorFetcherFactory: LoadingIndicatorFetcher.Factory,
        pdfImageKeyer: PdfImageKeyer,
        pdfImageFetcherFactory: PdfImageFetcher.Factory,
        pdfImageDecoderFactory: PdfImageDecoder.Factory,
    ): CoilBuilderFunction = CoilBuilderFunction {
            add(loadingIndicatorKeyer)
            add(loadingIndicatorFetcherFactory)
            add(pdfImageFetcherFactory)
            add(pdfImageKeyer)
            add(pdfImageDecoderFactory)
        }

    @Provides
    @Named("FakePdfImageLoaderBuilder")
    fun providesFakeComponentRegistryBuilderFunction(
        loadingIndicatorKeyer: LoadingIndicatorKeyer,
        loadingIndicatorFetcherFactory: LoadingIndicatorFetcher.Factory,
        pdfImageFetcherFactory: PdfImageFetcher.Factory,
        fakePdfImageKeyer: FakePdfImageKeyer,
        fakePdfImageDecoderFactory: FakePdfImageDecoder.Factory,
    ): CoilBuilderFunction = CoilBuilderFunction {
            add(loadingIndicatorKeyer)
            add(loadingIndicatorFetcherFactory)
            add(pdfImageFetcherFactory)
            add(fakePdfImageKeyer)
            add(fakePdfImageDecoderFactory)
        }

    @Provides
    @Named("RealOtherImageLoaderBuilder")
    fun providesRealOtherBuilderFunction(
        @Named("VglsOkHttp") okHttpClient: OkHttpClient,
    ): CoilBuilderFunction = CoilBuilderFunction {
        add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
    }

    @Provides
    @Named("FakeOtherImageLoaderBuilder")
    fun providesFakeOtherBuilderFunction(
        otherImageFetcherFactory: FakeOtherImageFetcher.Factory,
        otherImageDecoderFactory: FakeOtherImageDecoder.Factory,
    ): CoilBuilderFunction = CoilBuilderFunction {
            add(otherImageFetcherFactory)
            add(otherImageDecoderFactory)
        }
}

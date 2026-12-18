package com.vocabforge.di

import com.vocabforge.data.remote.BingImageProvider
import com.vocabforge.data.remote.GoogleImageProvider
import com.vocabforge.data.remote.ImageProviderCatalog
import com.vocabforge.data.remote.OpenverseImageProvider
import com.vocabforge.data.remote.WikimediaCommonsImageProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ImageSearchModule {
    @Provides
    @Singleton
    fun provideImageProviderCatalog(
        commons: WikimediaCommonsImageProvider,
        google: GoogleImageProvider,
        openverse: OpenverseImageProvider,
        bing: BingImageProvider,
    ): ImageProviderCatalog = ImageProviderCatalog(listOf(commons, google, bing, openverse))
}

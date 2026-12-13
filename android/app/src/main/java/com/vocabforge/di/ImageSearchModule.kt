package com.vocabforge.di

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
        openverse: OpenverseImageProvider,
    ): ImageProviderCatalog = ImageProviderCatalog(listOf(commons, openverse))
}

package com.vocabforge.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import com.vocabforge.data.local.MIGRATION_1_2
import com.vocabforge.data.local.MIGRATION_2_3
import com.vocabforge.data.local.VocabForgeDatabase
import com.vocabforge.data.local.dao.BackupDao
import com.vocabforge.data.local.dao.CollectionDao
import com.vocabforge.data.local.dao.ExampleDao
import com.vocabforge.data.local.dao.ExerciseDao
import com.vocabforge.data.local.dao.LearningItemDao
import com.vocabforge.data.local.dao.MeaningDao
import com.vocabforge.data.local.dao.MediaDao
import com.vocabforge.data.local.dao.ReviewDao
import com.vocabforge.data.local.dao.SkillDao
import com.vocabforge.data.local.dao.VocabularyDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton
import kotlinx.serialization.json.Json

@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    @Provides
    @Singleton
    fun provideClock(): Clock = Clock.systemUTC()

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    @Provides
    @Singleton
    fun provideDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile("vocabforge_settings") },
    )

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): VocabForgeDatabase =
        Room.databaseBuilder(context, VocabForgeDatabase::class.java, "vocabforge.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()

    @Provides
    fun provideVocabularyDao(db: VocabForgeDatabase): VocabularyDao = db.vocabularyDao()

    @Provides
    fun provideMeaningDao(db: VocabForgeDatabase): MeaningDao = db.meaningDao()

    @Provides
    fun provideExampleDao(db: VocabForgeDatabase): ExampleDao = db.exampleDao()

    @Provides
    fun provideMediaDao(db: VocabForgeDatabase): MediaDao = db.mediaDao()

    @Provides
    fun provideCollectionDao(db: VocabForgeDatabase): CollectionDao = db.collectionDao()

    @Provides
    fun provideLearningItemDao(db: VocabForgeDatabase): LearningItemDao = db.learningItemDao()

    @Provides
    fun provideReviewDao(db: VocabForgeDatabase): ReviewDao = db.reviewDao()

    @Provides
    fun provideSkillDao(db: VocabForgeDatabase): SkillDao = db.skillDao()

    @Provides
    fun provideExerciseDao(db: VocabForgeDatabase): ExerciseDao = db.exerciseDao()

    @Provides
    fun provideBackupDao(db: VocabForgeDatabase): BackupDao = db.backupDao()
}

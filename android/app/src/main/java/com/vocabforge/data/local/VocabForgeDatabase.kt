package com.vocabforge.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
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
import com.vocabforge.data.local.entity.CollectionEntity
import com.vocabforge.data.local.entity.CollectionWordEntity
import com.vocabforge.data.local.entity.ExampleEntity
import com.vocabforge.data.local.entity.ExerciseAttemptEntity
import com.vocabforge.data.local.entity.LearningItemEntity
import com.vocabforge.data.local.entity.MeaningEntity
import com.vocabforge.data.local.entity.MediaEntity
import com.vocabforge.data.local.entity.ReviewLogEntity
import com.vocabforge.data.local.entity.ReviewStateEntity
import com.vocabforge.data.local.entity.SkillProgressEntity
import com.vocabforge.data.local.entity.VocabularyEntity

@Database(
    entities = [
        VocabularyEntity::class,
        MeaningEntity::class,
        ExampleEntity::class,
        MediaEntity::class,
        CollectionEntity::class,
        CollectionWordEntity::class,
        LearningItemEntity::class,
        ReviewStateEntity::class,
        ReviewLogEntity::class,
        SkillProgressEntity::class,
        ExerciseAttemptEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class VocabForgeDatabase : RoomDatabase() {
    abstract fun vocabularyDao(): VocabularyDao
    abstract fun meaningDao(): MeaningDao
    abstract fun exampleDao(): ExampleDao
    abstract fun mediaDao(): MediaDao
    abstract fun collectionDao(): CollectionDao
    abstract fun learningItemDao(): LearningItemDao
    abstract fun reviewDao(): ReviewDao
    abstract fun skillDao(): SkillDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun backupDao(): BackupDao
}

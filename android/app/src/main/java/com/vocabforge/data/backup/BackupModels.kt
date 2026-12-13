package com.vocabforge.data.backup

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
import kotlinx.serialization.Serializable

@Serializable
data class BackupPayload(
    val formatVersion: Int = 2,
    val exportedAt: Long,
    val app: String = "VocabForge",
    val vocabulary: List<VocabularyEntity> = emptyList(),
    val meanings: List<MeaningEntity> = emptyList(),
    val examples: List<ExampleEntity> = emptyList(),
    val media: List<MediaEntity> = emptyList(),
    val collections: List<CollectionEntity> = emptyList(),
    val collectionWords: List<CollectionWordEntity> = emptyList(),
    val learningItems: List<LearningItemEntity> = emptyList(),
    val reviewStates: List<ReviewStateEntity> = emptyList(),
    val reviewLogs: List<ReviewLogEntity> = emptyList(),
    val skillProgress: List<SkillProgressEntity> = emptyList(),
    val exerciseAttempts: List<ExerciseAttemptEntity> = emptyList(),
)

sealed interface ImportResult {
    data class Success(val words: Int, val reviews: Int) : ImportResult
    data class Failure(val reason: String) : ImportResult
}

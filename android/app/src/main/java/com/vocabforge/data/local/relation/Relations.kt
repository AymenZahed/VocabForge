package com.vocabforge.data.local.relation

import androidx.room.Embedded
import androidx.room.Relation
import com.vocabforge.data.local.entity.ExampleEntity
import com.vocabforge.data.local.entity.MediaEntity
import com.vocabforge.data.local.entity.MeaningEntity
import com.vocabforge.data.local.entity.VocabularyEntity
import com.vocabforge.domain.model.CardType
import com.vocabforge.domain.model.ExerciseType
import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.Rating

data class MeaningWithDetails(
    @Embedded val meaning: MeaningEntity,
    @Relation(parentColumn = "id", entityColumn = "meaningId")
    val examples: List<ExampleEntity> = emptyList(),
)

data class VocabularyWithDetails(
    @Embedded val vocabulary: VocabularyEntity,
    @Relation(
        entity = MeaningEntity::class,
        parentColumn = "id",
        entityColumn = "vocabularyId",
    )
    val meanings: List<MeaningWithDetails> = emptyList(),
    @Relation(parentColumn = "id", entityColumn = "vocabularyId")
    val media: List<MediaEntity> = emptyList(),
)

data class WordListRow(
    val vocabularyId: Long,
    val meaningId: Long,
    val word: String,
    val phonetic: String,
    val partOfSpeech: String,
    val definition: String,
    val translation: String,
    val cefrLevel: String,
    val difficulty: Int,
    val createdAt: Long,
    val state: LearningState?,
    val dueAt: Long?,
    val lapses: Int,
    val imagePath: String,
    val imageRemoteUrl: String,
)

data class StateCountRow(
    val state: LearningState,
    val count: Int,
)

data class ActivityRow(
    val day: String,
    val count: Int,
)

data class AccuracyRow(
    val total: Int,
    val correct: Int,
)

data class CollectionRow(
    val id: Long,
    val name: String,
    val description: String,
    val wordCount: Int,
    val createdAt: Long,
)

data class ReviewHistoryRow(
    val id: Long,
    val learningItemId: Long,
    val vocabularyId: Long,
    val reviewedAt: Long,
    val rating: Rating?,
    val exerciseType: ExerciseType,
    val wasCorrect: Boolean,
    val responseTimeMs: Long,
    val previousState: LearningState?,
    val word: String,
    val cardType: CardType,
)

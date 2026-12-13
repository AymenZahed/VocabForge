package com.vocabforge.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.vocabforge.domain.model.CardType
import com.vocabforge.domain.model.ContentOrigin
import com.vocabforge.domain.model.DownloadState
import com.vocabforge.domain.model.ExampleContext
import com.vocabforge.domain.model.ExerciseType
import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.Rating
import com.vocabforge.domain.model.SkillType
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "vocabulary",
    indices = [Index(value = ["word"], unique = true)],
)
data class VocabularyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val word: String,
    val phonetic: String = "",
    val difficulty: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
@Entity(
    tableName = "meaning",
    foreignKeys = [
        ForeignKey(
            entity = VocabularyEntity::class,
            parentColumns = ["id"],
            childColumns = ["vocabularyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("vocabularyId")],
)
data class MeaningEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vocabularyId: Long,
    val partOfSpeech: String = "",
    val definition: String,
    val translation: String = "",
    val cefrLevel: String = "",
    val frequencyRank: Int? = null,
    val notes: String = "",
    val register: String = "",
    val definitionLanguage: String = "en",
    val source: String = "",
    val sourceUrl: String = "",
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val collocations: List<String> = emptyList(),
    val wordForms: List<String> = emptyList(),
    val origin: ContentOrigin = ContentOrigin.USER,
    val createdAt: Long,
    val updatedAt: Long,
)

@Serializable
@Entity(
    tableName = "example",
    foreignKeys = [
        ForeignKey(
            entity = MeaningEntity::class,
            parentColumns = ["id"],
            childColumns = ["meaningId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("meaningId")],
)
data class ExampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val meaningId: Long,
    val text: String,
    val translation: String = "",
    val source: String = "",
    val contextType: ExampleContext = ExampleContext.GENERAL,
    val origin: ContentOrigin = ContentOrigin.USER,
    val createdAt: Long,
)

@Serializable
@Entity(
    tableName = "media",
    foreignKeys = [
        ForeignKey(
            entity = VocabularyEntity::class,
            parentColumns = ["id"],
            childColumns = ["vocabularyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("vocabularyId"), Index("meaningId")],
)
data class MediaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vocabularyId: Long,
    val meaningId: Long? = null,
    val type: MediaType,
    val remoteUrl: String = "",
    val localPath: String = "",
    val downloadState: DownloadState = DownloadState.MISSING,
    val attribution: String = "",
    val license: String = "",
    val altText: String = "",
    val origin: ContentOrigin = ContentOrigin.BACKEND,
    val createdAt: Long,
)

@Serializable
@Entity(
    tableName = "collection",
    indices = [Index(value = ["name"], unique = true)],
)
data class CollectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val createdAt: Long,
)

@Serializable
@Entity(
    tableName = "collection_word",
    primaryKeys = ["collectionId", "vocabularyId"],
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = VocabularyEntity::class,
            parentColumns = ["id"],
            childColumns = ["vocabularyId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("collectionId"), Index("vocabularyId")],
)
data class CollectionWordEntity(
    val collectionId: Long,
    val vocabularyId: Long,
)

@Serializable
@Entity(
    tableName = "learning_item",
    foreignKeys = [
        ForeignKey(
            entity = MeaningEntity::class,
            parentColumns = ["id"],
            childColumns = ["meaningId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("meaningId"),
        Index(value = ["meaningId", "cardType"], unique = true),
    ],
)
data class LearningItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val meaningId: Long,
    val cardType: CardType,
    val enabled: Boolean = true,
    val createdAt: Long,
)

@Serializable
@Entity(
    tableName = "review_state",
    foreignKeys = [
        ForeignKey(
            entity = LearningItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["learningItemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["learningItemId"], unique = true), Index("dueAt")],
)
data class ReviewStateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val learningItemId: Long,
    val schedulerType: String,
    val state: LearningState,
    val dueAt: Long,
    val intervalDays: Int = 0,
    val easeFactor: Double = 2.5,
    val repetitions: Int = 0,
    val lapses: Int = 0,
    val step: Int = 0,
    val stability: Double? = null,
    val difficulty: Double? = null,
    val lastReviewedAt: Long? = null,
    val firstReviewedAt: Long? = null,
)

@Serializable
@Entity(
    tableName = "review_log",
    foreignKeys = [
        ForeignKey(
            entity = LearningItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["learningItemId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("learningItemId"), Index("reviewedAt")],
)
data class ReviewLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val learningItemId: Long,
    val reviewedAt: Long,
    val rating: Rating? = null,
    val exerciseType: ExerciseType = ExerciseType.FLASHCARD,
    val wasCorrect: Boolean = true,
    val responseTimeMs: Long = 0,
    val previousState: LearningState? = null,
)

@Serializable
@Entity(
    tableName = "skill_progress",
    foreignKeys = [
        ForeignKey(
            entity = MeaningEntity::class,
            parentColumns = ["id"],
            childColumns = ["meaningId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["meaningId", "skillType"], unique = true)],
)
data class SkillProgressEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val meaningId: Long,
    val skillType: SkillType,
    val attempts: Int = 0,
    val correct: Int = 0,
    val lastPracticedAt: Long? = null,
    val strength: Double = 0.0,
)

@Serializable
@Entity(
    tableName = "exercise_attempt",
    foreignKeys = [
        ForeignKey(
            entity = MeaningEntity::class,
            parentColumns = ["id"],
            childColumns = ["meaningId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("meaningId"), Index("createdAt")],
)
data class ExerciseAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val meaningId: Long,
    val exerciseType: ExerciseType,
    val userAnswer: String,
    val correctAnswer: String,
    val isCorrect: Boolean,
    val createdAt: Long,
)

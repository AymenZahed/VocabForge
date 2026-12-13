package com.vocabforge.data.local

import androidx.room.TypeConverter
import com.vocabforge.domain.model.CardType
import com.vocabforge.domain.model.ContentOrigin
import com.vocabforge.domain.model.DownloadState
import com.vocabforge.domain.model.ExampleContext
import com.vocabforge.domain.model.ExerciseType
import com.vocabforge.domain.model.LearningState
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.PreferredAccent
import com.vocabforge.domain.model.Rating
import com.vocabforge.domain.model.SkillType
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun fromStringList(value: List<String>): String = json.encodeToString(value)

    @TypeConverter
    fun toStringList(value: String): List<String> =
        runCatching { json.decodeFromString<List<String>>(value) }.getOrDefault(emptyList())

    @TypeConverter
    fun fromContentOrigin(value: ContentOrigin): String = value.name

    @TypeConverter
    fun toContentOrigin(value: String): ContentOrigin =
        runCatching { ContentOrigin.valueOf(value) }.getOrDefault(ContentOrigin.USER)

    @TypeConverter
    fun fromExampleContext(value: ExampleContext): String = value.name

    @TypeConverter
    fun toExampleContext(value: String): ExampleContext =
        runCatching { ExampleContext.valueOf(value) }.getOrDefault(ExampleContext.GENERAL)

    @TypeConverter
    fun fromPreferredAccent(value: PreferredAccent): String = value.name

    @TypeConverter
    fun toPreferredAccent(value: String): PreferredAccent =
        runCatching { PreferredAccent.valueOf(value) }.getOrDefault(PreferredAccent.UK)

    @TypeConverter
    fun fromCardType(value: CardType): String = value.name

    @TypeConverter
    fun toCardType(value: String): CardType = CardType.valueOf(value)

    @TypeConverter
    fun fromSkillType(value: SkillType): String = value.name

    @TypeConverter
    fun toSkillType(value: String): SkillType = SkillType.valueOf(value)

    @TypeConverter
    fun fromExerciseType(value: ExerciseType): String = value.name

    @TypeConverter
    fun toExerciseType(value: String): ExerciseType = ExerciseType.valueOf(value)

    @TypeConverter
    fun fromLearningState(value: LearningState): String = value.name

    @TypeConverter
    fun toLearningState(value: String): LearningState = LearningState.valueOf(value)

    @TypeConverter
    fun fromRating(value: Rating?): String? = value?.name

    @TypeConverter
    fun toRating(value: String?): Rating? = value?.let { Rating.valueOf(it) }

    @TypeConverter
    fun fromMediaType(value: MediaType): String = value.name

    @TypeConverter
    fun toMediaType(value: String): MediaType = MediaType.valueOf(value)

    @TypeConverter
    fun fromDownloadState(value: DownloadState): String = value.name

    @TypeConverter
    fun toDownloadState(value: String): DownloadState = DownloadState.valueOf(value)
}

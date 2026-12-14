package com.vocabforge.data.repository

import androidx.room.withTransaction
import com.vocabforge.data.local.VocabForgeDatabase
import com.vocabforge.data.local.dao.CollectionDao
import com.vocabforge.data.local.dao.ExampleDao
import com.vocabforge.data.local.dao.LearningItemDao
import com.vocabforge.data.local.dao.MeaningDao
import com.vocabforge.data.local.dao.MediaDao
import com.vocabforge.data.local.dao.ReviewDao
import com.vocabforge.data.local.dao.VocabularyDao
import com.vocabforge.data.local.entity.CollectionWordEntity
import com.vocabforge.data.local.entity.ExampleEntity
import com.vocabforge.data.local.entity.LearningItemEntity
import com.vocabforge.data.local.entity.MeaningEntity
import com.vocabforge.data.local.entity.MediaEntity
import com.vocabforge.data.local.entity.ReviewStateEntity
import com.vocabforge.data.local.entity.VocabularyEntity
import com.vocabforge.data.local.relation.WordListRow
import com.vocabforge.domain.model.AddWordResult
import com.vocabforge.domain.model.CardType
import com.vocabforge.domain.model.ContentOrigin
import com.vocabforge.domain.model.ExampleContext
import com.vocabforge.domain.model.ExampleDetails
import com.vocabforge.domain.model.MeaningDetails
import com.vocabforge.domain.model.DownloadState
import com.vocabforge.domain.model.MediaItem
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.NewExampleInput
import com.vocabforge.domain.model.NewMeaningInput
import com.vocabforge.domain.model.NewMediaInput
import com.vocabforge.domain.model.NewWordInput
import com.vocabforge.domain.model.WordDetails
import com.vocabforge.domain.model.WordSummary
import com.vocabforge.domain.scheduler.Scheduler
import com.vocabforge.domain.scheduler.SchedulerRegistry
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class WordRepository @Inject constructor(
    private val db: VocabForgeDatabase,
    private val vocabularyDao: VocabularyDao,
    private val meaningDao: MeaningDao,
    private val exampleDao: ExampleDao,
    private val mediaDao: MediaDao,
    private val collectionDao: CollectionDao,
    private val learningItemDao: LearningItemDao,
    private val reviewDao: ReviewDao,
    private val schedulerRegistry: SchedulerRegistry,
    private val clock: Clock,
) {
    fun observeWords(query: String = "", collectionId: Long? = null): Flow<List<WordSummary>> =
        vocabularyDao.observeWordList(query.trim(), collectionId).map { rows -> rows.map { it.toSummary() } }

    fun observeRecent(limit: Int = 5): Flow<List<WordSummary>> =
        vocabularyDao.observeRecent(limit).map { rows -> rows.map { it.toSummary() } }

    fun observeDifficult(limit: Int = 5): Flow<List<WordSummary>> =
        vocabularyDao.observeDifficult(limit).map { rows -> rows.map { it.toSummary() } }

    fun observeWordCount(): Flow<Int> = vocabularyDao.observeWordCount()

    suspend fun findWordId(word: String): Long? =
        vocabularyDao.getByWord(word.trim())?.id

    suspend fun getDetails(vocabularyId: Long): WordDetails? {
        val details = vocabularyDao.getWithDetails(vocabularyId) ?: return null
        val collectionNames = collectionDao.getCollectionIds(vocabularyId).mapNotNull { id ->
            collectionDao.getById(id)?.name
        }
        val mediaItems = details.media.map { it.toMediaItem() }
        return WordDetails(
            vocabularyId = details.vocabulary.id,
            word = details.vocabulary.word,
            phonetic = details.vocabulary.phonetic,
            difficulty = details.vocabulary.difficulty,
            meanings = details.meanings.map { meaningWithDetails ->
                MeaningDetails(
                    id = meaningWithDetails.meaning.id,
                    partOfSpeech = meaningWithDetails.meaning.partOfSpeech,
                    definition = meaningWithDetails.meaning.definition,
                    translation = meaningWithDetails.meaning.translation,
                    cefrLevel = meaningWithDetails.meaning.cefrLevel,
                    notes = meaningWithDetails.meaning.notes,
                    examples = meaningWithDetails.examples.map { it.text },
                    exampleDetails = meaningWithDetails.examples.map {
                        ExampleDetails(
                            text = it.text,
                            translation = it.translation,
                            contextType = it.contextType,
                            origin = it.origin,
                        )
                    },
                    register = meaningWithDetails.meaning.register,
                    definitionLanguage = meaningWithDetails.meaning.definitionLanguage,
                    source = meaningWithDetails.meaning.source,
                    sourceUrl = meaningWithDetails.meaning.sourceUrl,
                    synonyms = meaningWithDetails.meaning.synonyms,
                    antonyms = meaningWithDetails.meaning.antonyms,
                    collocations = meaningWithDetails.meaning.collocations,
                    wordForms = meaningWithDetails.meaning.wordForms,
                    origin = meaningWithDetails.meaning.origin,
                    image = mediaItems.firstOrNull {
                        it.type == MediaType.IMAGE && it.meaningId == meaningWithDetails.meaning.id
                    },
                )
            },
            media = mediaItems,
            collections = collectionNames,
        )
    }

    suspend fun addWord(input: NewWordInput): AddWordResult {
        val normalized = input.word.trim().replace(Regex("\\s+"), " ")
        if (normalized.isBlank()) return AddWordResult.Invalid("Word cannot be empty")
        val validMeanings = input.meanings.filter { it.definition.isNotBlank() }
        if (validMeanings.isEmpty()) return AddWordResult.Invalid("Add at least one definition")

        val scheduler = schedulerRegistry.active()
        return db.withTransaction {
            val now = clock.millis()
            var createdVocabulary = false
            val existing = vocabularyDao.getByWord(normalized)
            val vocabularyId = if (existing == null) {
                createdVocabulary = true
                vocabularyDao.insert(
                    VocabularyEntity(
                        word = normalized,
                        phonetic = input.phonetic.trim(),
                        difficulty = input.difficulty,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            } else {
                if (input.phonetic.isNotBlank() && existing.phonetic.isBlank()) {
                    vocabularyDao.update(existing.copy(phonetic = input.phonetic.trim(), updatedAt = now))
                }
                existing.id
            }

            var added = 0
            for (meaning in validMeanings) {
                val duplicate = meaningDao.getByVocabulary(vocabularyId)
                    .any { it.definition.equals(meaning.definition.trim(), ignoreCase = true) }
                if (duplicate) continue
                insertMeaning(vocabularyId, meaning, input.cardTypes, scheduler, now)
                added++
            }

            if (added == 0) {
                return@withTransaction AddWordResult.Added(
                    vocabularyId = vocabularyId,
                    createdVocabulary = createdVocabulary,
                    addedMeanings = 0,
                )
            }

            input.media.forEach { media -> insertMedia(vocabularyId, null, media, now) }

            if (input.collectionId != null) {
                collectionDao.addWord(CollectionWordEntity(input.collectionId, vocabularyId))
            }

            AddWordResult.Added(
                vocabularyId = vocabularyId,
                createdVocabulary = createdVocabulary,
                addedMeanings = added,
            )
        }
    }

    suspend fun updateWord(vocabularyId: Long, word: String, phonetic: String, difficulty: Int) {
        val existing = vocabularyDao.getById(vocabularyId) ?: return
        val normalized = word.trim().replace(Regex("\\s+"), " ")
        if (normalized.isBlank()) return
        vocabularyDao.update(
            existing.copy(
                word = normalized,
                phonetic = phonetic.trim(),
                difficulty = difficulty,
                updatedAt = clock.millis(),
            ),
        )
    }

    suspend fun updateWordWithMeaning(
        vocabularyId: Long,
        word: String,
        phonetic: String,
        difficulty: Int,
        meaningId: Long,
        input: NewMeaningInput,
    ) {
        db.withTransaction {
            updateWord(vocabularyId, word, phonetic, difficulty)
            updateMeaning(meaningId, input)
        }
    }

    suspend fun updateMeaning(meaningId: Long, input: NewMeaningInput) {
        val existing = meaningDao.getById(meaningId) ?: return
        val now = clock.millis()
        meaningDao.update(
            existing.copy(
                partOfSpeech = input.partOfSpeech.trim(),
                definition = input.definition.trim(),
                translation = input.translation.trim(),
                cefrLevel = input.cefrLevel.trim(),
                notes = input.notes.trim(),
                register = input.register.trim(),
                definitionLanguage = input.definitionLanguage.trim().ifBlank { "en" },
                source = input.source.trim(),
                sourceUrl = input.sourceUrl.trim(),
                synonyms = input.synonyms.cleanList(),
                antonyms = input.antonyms.cleanList(),
                collocations = input.collocations.cleanList(),
                wordForms = input.wordForms.cleanList(),
                origin = input.origin,
                updatedAt = now,
            ),
        )
        replaceExamples(meaningId, input, now)
        input.image?.let { image ->
            mediaDao.deleteByMeaningAndType(meaningId, MediaType.IMAGE)
            insertMedia(existing.vocabularyId, meaningId, image, now)
        }
    }

    suspend fun deleteWord(vocabularyId: Long) {
        vocabularyDao.getById(vocabularyId)?.let { vocabularyDao.delete(it) }
    }

    suspend fun mediaFor(vocabularyId: Long): List<MediaItem> =
        mediaDao.getByVocabulary(vocabularyId).map { it.toMediaItem() }

    private suspend fun insertMeaning(
        vocabularyId: Long,
        input: NewMeaningInput,
        cardTypes: List<CardType>,
        scheduler: Scheduler,
        now: Long,
    ) {
        val meaningId = meaningDao.insert(
            MeaningEntity(
                vocabularyId = vocabularyId,
                partOfSpeech = input.partOfSpeech.trim(),
                definition = input.definition.trim(),
                translation = input.translation.trim(),
                cefrLevel = input.cefrLevel.trim(),
                notes = input.notes.trim(),
                register = input.register.trim(),
                definitionLanguage = input.definitionLanguage.trim().ifBlank { "en" },
                source = input.source.trim(),
                sourceUrl = input.sourceUrl.trim(),
                synonyms = input.synonyms.cleanList(),
                antonyms = input.antonyms.cleanList(),
                collocations = input.collocations.cleanList(),
                wordForms = input.wordForms.cleanList(),
                origin = input.origin,
                createdAt = now,
                updatedAt = now,
            ),
        )
        replaceExamples(meaningId, input, now)
        input.image?.let { insertMedia(vocabularyId, meaningId, it, now) }
        cardTypes.distinct().forEach { cardType ->
            val itemId = learningItemDao.insert(
                LearningItemEntity(
                    meaningId = meaningId,
                    cardType = cardType,
                    createdAt = now,
                ),
            )
            if (itemId > 0) {
                val initial = scheduler.initial(now)
                reviewDao.insertState(
                    ReviewStateEntity(
                        learningItemId = itemId,
                        schedulerType = scheduler.type,
                        state = initial.state,
                        dueAt = initial.dueAt,
                        intervalDays = initial.intervalDays,
                        easeFactor = initial.easeFactor,
                        repetitions = initial.repetitions,
                        lapses = initial.lapses,
                        step = initial.step,
                        stability = initial.stability,
                        difficulty = initial.difficulty,
                    ),
                )
            }
        }
    }

    private suspend fun insertMedia(
        vocabularyId: Long,
        meaningId: Long?,
        media: NewMediaInput,
        now: Long,
    ) {
        if (media.remoteUrl.isBlank() && media.localPath.isBlank()) return
        mediaDao.insert(
            MediaEntity(
                vocabularyId = vocabularyId,
                meaningId = meaningId,
                type = media.type,
                remoteUrl = media.remoteUrl,
                localPath = media.localPath,
                downloadState = when {
                    media.localPath.isNotBlank() -> DownloadState.LOCAL
                    media.remoteUrl.isNotBlank() -> DownloadState.REMOTE
                    else -> DownloadState.MISSING
                },
                attribution = media.attribution,
                license = media.license,
                altText = media.altText,
                origin = media.origin,
                createdAt = now,
            ),
        )
    }

    private fun MediaEntity.toMediaItem(): MediaItem = MediaItem(
        id = id,
        meaningId = meaningId,
        type = type,
        remoteUrl = remoteUrl,
        localPath = localPath,
        downloadState = downloadState,
        attribution = attribution,
        license = license,
        altText = altText,
        origin = origin,
    )

    private suspend fun replaceExamples(meaningId: Long, input: NewMeaningInput, now: Long) {
        exampleDao.deleteByMeaning(meaningId)
        val examples = if (input.exampleDetails.isNotEmpty()) {
            input.exampleDetails
        } else {
            input.examples.map { NewExampleInput(text = it) }
        }
        exampleDao.insertAll(
            examples.filter { it.text.isNotBlank() }.map {
                ExampleEntity(
                    meaningId = meaningId,
                    text = it.text.trim(),
                    translation = it.translation.trim(),
                    contextType = it.contextType,
                    origin = it.origin,
                    createdAt = now,
                )
            },
        )
    }

    private fun List<String>.cleanList(): List<String> =
        map { it.trim() }.filter { it.isNotBlank() }.distinct()

    private fun WordListRow.toSummary(): WordSummary = WordSummary(
        vocabularyId = vocabularyId,
        meaningId = meaningId,
        word = word,
        phonetic = phonetic,
        partOfSpeech = partOfSpeech,
        definition = definition,
        translation = translation,
        cefrLevel = cefrLevel,
        difficulty = difficulty,
        createdAt = createdAt,
        state = state,
        dueAt = dueAt,
        lapses = lapses,
        imagePath = imagePath,
        imageRemoteUrl = imageRemoteUrl,
    )
}

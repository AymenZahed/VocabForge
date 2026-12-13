package com.vocabforge.data.backup

import androidx.room.withTransaction
import com.vocabforge.data.local.VocabForgeDatabase
import com.vocabforge.data.local.dao.BackupDao
import com.vocabforge.data.media.MediaStorage
import com.vocabforge.data.remote.AnkiExportWord
import com.vocabforge.domain.model.DownloadState
import com.vocabforge.domain.model.MediaType
import com.vocabforge.domain.model.NewMeaningInput
import com.vocabforge.domain.model.NewWordInput
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.Clock
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Singleton
class BackupRepository @Inject constructor(
    private val db: VocabForgeDatabase,
    private val backupDao: BackupDao,
    private val json: Json,
    private val clock: Clock,
    private val mediaStorage: MediaStorage,
) {
    suspend fun exportJson(): String = json.encodeToString(buildPayload())

    private suspend fun buildPayload(): BackupPayload = BackupPayload(
        exportedAt = clock.millis(),
        vocabulary = backupDao.vocabulary(),
        meanings = backupDao.meanings(),
        examples = backupDao.examples(),
        media = backupDao.media(),
        collections = backupDao.collections(),
        collectionWords = backupDao.collectionWords(),
        learningItems = backupDao.learningItems(),
        reviewStates = backupDao.reviewStates(),
        reviewLogs = backupDao.reviewLogs(),
        skillProgress = backupDao.skillProgress(),
        exerciseAttempts = backupDao.exerciseAttempts(),
    )

    suspend fun exportZip(): ByteArray {
        val payload = buildPayload()
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry(BACKUP_JSON))
            zip.write(json.encodeToString(payload).toByteArray())
            zip.closeEntry()
            payload.media.forEach { media ->
                val file = mediaStorage.resolve(media.localPath) ?: return@forEach
                zip.putNextEntry(ZipEntry("media/${media.id}_${file.name}"))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    suspend fun importZip(bytes: ByteArray): ImportResult {
        if (bytes.size > MAX_ARCHIVE_BYTES) {
            return ImportResult.Failure("Backup archive is too large")
        }
        val entries = mutableMapOf<String, ByteArray>()
        var total = 0L
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                var entry = zip.nextEntry
                var count = 0
                while (entry != null) {
                    if (++count > MAX_ENTRIES) {
                        return ImportResult.Failure("Backup archive has too many files")
                    }
                    if (!entry.isDirectory) {
                        val data = zip.readBytes()
                        total += data.size
                        if (total > MAX_ARCHIVE_BYTES) {
                            return ImportResult.Failure("Backup archive expands beyond the size limit")
                        }
                        entries[entry.name] = data
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        } catch (error: Exception) {
            return ImportResult.Failure("Invalid ZIP archive: ${error.message ?: "read error"}")
        }
        val backup = entries[BACKUP_JSON]
            ?: return ImportResult.Failure("Backup archive is missing backup.json")
        val payload = try {
            json.decodeFromString<BackupPayload>(backup.decodeToString())
        } catch (error: Exception) {
            return ImportResult.Failure("Invalid backup file: ${error.message ?: "parse error"}")
        }
        if (payload.formatVersion > SUPPORTED_VERSION) {
            return ImportResult.Failure("Backup was created by a newer app version")
        }
        val restoredPaths = payload.media.associate { media ->
            val prefix = "media/${media.id}_"
            val entry = entries.entries.firstOrNull { it.key.startsWith(prefix) }
            val saved = entry?.let { (name, data) ->
                val safeName = name.substringAfter(prefix)
                mediaStorage.save(media.type, safeName, data)
            }
            media.id to saved
        }
        val restored = payload.copy(
            media = payload.media.map { media ->
                val saved = restoredPaths[media.id]
                if (saved == null) {
                    media.copy(localPath = "", downloadState = DownloadState.MISSING)
                } else {
                    media.copy(localPath = saved.absolutePath, downloadState = DownloadState.LOCAL)
                }
            },
        )
        return importPayload(restored)
    }

    suspend fun importJson(text: String): ImportResult {
        val payload = try {
            json.decodeFromString<BackupPayload>(text)
        } catch (error: Exception) {
            return ImportResult.Failure("Invalid backup file: ${error.message ?: "parse error"}")
        }
        if (payload.formatVersion > SUPPORTED_VERSION) {
            return ImportResult.Failure("Backup was created by a newer app version")
        }
        return importPayload(payload)
    }

    private suspend fun importPayload(payload: BackupPayload): ImportResult {
        return db.withTransaction {
            backupDao.clearVocabulary()
            backupDao.clearCollections()
            backupDao.clearReviewLogs()
            backupDao.clearExerciseAttempts()
            backupDao.insertVocabulary(payload.vocabulary)
            backupDao.insertMeanings(payload.meanings)
            backupDao.insertExamples(payload.examples)
            backupDao.insertMedia(payload.media)
            backupDao.insertCollections(payload.collections)
            backupDao.insertCollectionWords(payload.collectionWords)
            backupDao.insertLearningItems(payload.learningItems)
            backupDao.insertReviewStates(payload.reviewStates)
            backupDao.insertReviewLogs(payload.reviewLogs)
            backupDao.insertSkillProgress(payload.skillProgress)
            backupDao.insertExerciseAttempts(payload.exerciseAttempts)
            ImportResult.Success(
                words = payload.vocabulary.size,
                reviews = payload.reviewLogs.size,
            )
        }
    }

    suspend fun exportAnkiWords(): List<AnkiExportWord> {
        val vocabulary = backupDao.vocabulary().associateBy { it.id }
        val examples = backupDao.examples().groupBy { it.meaningId }
        val media = backupDao.media().groupBy { it.vocabularyId }
        return backupDao.meanings().mapNotNull { meaning ->
            val word = vocabulary[meaning.vocabularyId] ?: return@mapNotNull null
            val wordMedia = media[word.id].orEmpty().filter { it.localPath.isNotBlank() }
            fun path(type: MediaType): String =
                wordMedia.firstOrNull { it.type == type }?.localPath.orEmpty()
            val image = wordMedia.firstOrNull { it.type == MediaType.IMAGE }
            AnkiExportWord(
                word = word.word,
                phonetic = word.phonetic,
                partOfSpeech = meaning.partOfSpeech,
                definition = meaning.definition,
                translation = meaning.translation,
                examples = examples[meaning.id].orEmpty().map { it.text },
                synonyms = meaning.synonyms,
                antonyms = meaning.antonyms,
                collocations = meaning.collocations,
                wordForms = meaning.wordForms,
                register = meaning.register,
                cefrLevel = meaning.cefrLevel,
                sourceName = meaning.source,
                sourceUrl = meaning.sourceUrl,
                audioUkPath = path(MediaType.UK_AUDIO),
                audioUsPath = path(MediaType.US_AUDIO),
                audioTtsPath = path(MediaType.TTS),
                imagePath = image?.localPath.orEmpty(),
                imageAttribution = image?.attribution.orEmpty(),
                imageLicense = image?.license.orEmpty(),
                imageSource = image?.remoteUrl.orEmpty(),
            )
        }
    }

    suspend fun exportCsv(): String {
        val rows = backupDao.vocabulary()
        val meanings = backupDao.meanings().groupBy { it.vocabularyId }
        val examples = backupDao.examples().groupBy { it.meaningId }
        val builder = StringBuilder()
        builder.appendLine(
            "word,phonetic,part_of_speech,definition,translation,cefr_level,example," +
                "synonyms,antonyms,collocations,word_forms,register",
        )
        rows.sortedBy { it.word.lowercase() }.forEach { vocabulary ->
            meanings[vocabulary.id].orEmpty().forEach { meaning ->
                val example = examples[meaning.id].orEmpty().firstOrNull()?.text.orEmpty()
                builder.appendLine(
                    listOf(
                        vocabulary.word,
                        vocabulary.phonetic,
                        meaning.partOfSpeech,
                        meaning.definition,
                        meaning.translation,
                        meaning.cefrLevel,
                        example,
                        meaning.synonyms.joinToString("; "),
                        meaning.antonyms.joinToString("; "),
                        meaning.collocations.joinToString("; "),
                        meaning.wordForms.joinToString("; "),
                        meaning.register,
                    ).joinToString(",") { csvEscape(it) },
                )
            }
        }
        return builder.toString()
    }

    suspend fun exportWordCount(): Int = backupDao.vocabulary().size

    suspend fun clearAll() {
        db.withTransaction {
            backupDao.clearVocabulary()
            backupDao.clearCollections()
            backupDao.clearReviewLogs()
            backupDao.clearExerciseAttempts()
        }
    }

    fun parseCsv(text: String): List<NewWordInput> {
        val lines = text.lineSequence().filter { it.isNotBlank() }.toList()
        if (lines.isEmpty()) return emptyList()
        val hasHeader = lines.first().lowercase().contains("word")
        val data = if (hasHeader) lines.drop(1) else lines
        return data.mapNotNull { line ->
            val fields = splitCsvLine(line)
            val word = fields.getOrNull(0)?.trim().orEmpty()
            if (word.isBlank()) return@mapNotNull null
            NewWordInput(
                word = word,
                phonetic = fields.getOrNull(1)?.trim().orEmpty(),
                meanings = listOf(
                    NewMeaningInput(
                        partOfSpeech = fields.getOrNull(2)?.trim().orEmpty(),
                        definition = fields.getOrNull(3)?.trim().orEmpty().ifBlank { word },
                        translation = fields.getOrNull(4)?.trim().orEmpty(),
                        cefrLevel = fields.getOrNull(5)?.trim().orEmpty(),
                        examples = listOfNotNull(fields.getOrNull(6)?.trim()?.takeIf { it.isNotBlank() }),
                    ),
                ),
            )
        }
    }

    private fun csvEscape(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' }
        val escaped = value.replace("\"", "\"\"")
        return if (needsQuotes) "\"$escaped\"" else escaped
    }

    private fun splitCsvLine(line: String): List<String> {
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var index = 0
        while (index < line.length) {
            val char = line[index]
            when {
                char == '"' && inQuotes && index + 1 < line.length && line[index + 1] == '"' -> {
                    current.append('"')
                    index++
                }
                char == '"' -> inQuotes = !inQuotes
                char == ',' && !inQuotes -> {
                    fields.add(current.toString())
                    current.clear()
                }
                else -> current.append(char)
            }
            index++
        }
        fields.add(current.toString())
        return fields
    }

    private companion object {
        const val SUPPORTED_VERSION = 2
        const val BACKUP_JSON = "backup.json"
        const val MAX_ARCHIVE_BYTES = 200L * 1024L * 1024L
        const val MAX_ENTRIES = 20_000
    }
}

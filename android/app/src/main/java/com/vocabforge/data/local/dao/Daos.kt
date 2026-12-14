package com.vocabforge.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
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
import com.vocabforge.data.local.relation.AccuracyRow
import com.vocabforge.data.local.relation.ActivityRow
import com.vocabforge.data.local.relation.CollectionRow
import com.vocabforge.data.local.relation.ReviewHistoryRow
import com.vocabforge.data.local.relation.StateCountRow
import com.vocabforge.data.local.relation.VocabularyWithDetails
import com.vocabforge.data.local.relation.WordListRow
import com.vocabforge.domain.model.LearningState
import kotlinx.coroutines.flow.Flow

@Dao
interface VocabularyDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: VocabularyEntity): Long

    @Update
    suspend fun update(entity: VocabularyEntity)

    @Delete
    suspend fun delete(entity: VocabularyEntity)

    @Query("SELECT * FROM vocabulary WHERE id = :id")
    suspend fun getById(id: Long): VocabularyEntity?

    @Query("SELECT * FROM vocabulary WHERE word = :word COLLATE NOCASE LIMIT 1")
    suspend fun getByWord(word: String): VocabularyEntity?

    @Transaction
    @Query("SELECT * FROM vocabulary WHERE id = :id")
    suspend fun getWithDetails(id: Long): VocabularyWithDetails?

    @Transaction
    @Query("SELECT * FROM vocabulary ORDER BY word COLLATE NOCASE")
    fun observeAllWithDetails(): Flow<List<VocabularyWithDetails>>

    @Transaction
    @Query("SELECT * FROM vocabulary ORDER BY createdAt DESC")
    fun observeAllWithDetailsRecent(): Flow<List<VocabularyWithDetails>>

    @Query("SELECT * FROM vocabulary ORDER BY word COLLATE NOCASE")
    suspend fun getAllOnce(): List<VocabularyEntity>

    @Query(
        """
        SELECT v.id AS vocabularyId, m.id AS meaningId, v.word AS word, v.phonetic AS phonetic,
            m.partOfSpeech AS partOfSpeech, m.definition AS definition,
            m.translation AS translation, m.cefrLevel AS cefrLevel, v.difficulty AS difficulty,
            v.createdAt AS createdAt, rs.state AS state, rs.dueAt AS dueAt,
            COALESCE(rs.lapses, 0) AS lapses,
            COALESCE((SELECT me.localPath FROM media me
                WHERE me.vocabularyId = v.id AND me.type = 'IMAGE'
                    AND (me.meaningId = m.id OR me.meaningId IS NULL)
                ORDER BY (me.meaningId IS NULL), me.id
                LIMIT 1), '') AS imagePath,
            COALESCE((SELECT me.remoteUrl FROM media me
                WHERE me.vocabularyId = v.id AND me.type = 'IMAGE'
                    AND (me.meaningId = m.id OR me.meaningId IS NULL)
                ORDER BY (me.meaningId IS NULL), me.id
                LIMIT 1), '') AS imageRemoteUrl
        FROM vocabulary v
        JOIN meaning m ON m.vocabularyId = v.id
        LEFT JOIN learning_item li ON li.meaningId = m.id AND li.cardType = 'RECOGNITION'
        LEFT JOIN review_state rs ON rs.learningItemId = li.id
        WHERE (:query = '' OR v.word LIKE '%' || :query || '%' COLLATE NOCASE
            OR m.definition LIKE '%' || :query || '%' COLLATE NOCASE
            OR m.translation LIKE '%' || :query || '%' COLLATE NOCASE)
            AND (:collectionId IS NULL OR v.id IN
                (SELECT cw.vocabularyId FROM collection_word cw WHERE cw.collectionId = :collectionId))
        ORDER BY v.word COLLATE NOCASE
        """,
    )
    fun observeWordList(query: String, collectionId: Long?): Flow<List<WordListRow>>

    @Query(
        """
        SELECT v.id AS vocabularyId, m.id AS meaningId, v.word AS word, v.phonetic AS phonetic,
            m.partOfSpeech AS partOfSpeech, m.definition AS definition,
            m.translation AS translation, m.cefrLevel AS cefrLevel, v.difficulty AS difficulty,
            v.createdAt AS createdAt, rs.state AS state, rs.dueAt AS dueAt,
            COALESCE(rs.lapses, 0) AS lapses,
            COALESCE((SELECT me.localPath FROM media me
                WHERE me.vocabularyId = v.id AND me.type = 'IMAGE'
                    AND (me.meaningId = m.id OR me.meaningId IS NULL)
                ORDER BY (me.meaningId IS NULL), me.id
                LIMIT 1), '') AS imagePath,
            COALESCE((SELECT me.remoteUrl FROM media me
                WHERE me.vocabularyId = v.id AND me.type = 'IMAGE'
                    AND (me.meaningId = m.id OR me.meaningId IS NULL)
                ORDER BY (me.meaningId IS NULL), me.id
                LIMIT 1), '') AS imageRemoteUrl
        FROM vocabulary v
        JOIN meaning m ON m.vocabularyId = v.id
        LEFT JOIN learning_item li ON li.meaningId = m.id AND li.cardType = 'RECOGNITION'
        LEFT JOIN review_state rs ON rs.learningItemId = li.id
        ORDER BY v.createdAt DESC LIMIT :limit
        """,
    )
    fun observeRecent(limit: Int): Flow<List<WordListRow>>

    @Query(
        """
        SELECT v.id AS vocabularyId, m.id AS meaningId, v.word AS word, v.phonetic AS phonetic,
            m.partOfSpeech AS partOfSpeech, m.definition AS definition,
            m.translation AS translation, m.cefrLevel AS cefrLevel, v.difficulty AS difficulty,
            v.createdAt AS createdAt, rs.state AS state, rs.dueAt AS dueAt,
            COALESCE(rs.lapses, 0) AS lapses,
            COALESCE((SELECT me.localPath FROM media me
                WHERE me.vocabularyId = v.id AND me.type = 'IMAGE'
                    AND (me.meaningId = m.id OR me.meaningId IS NULL)
                ORDER BY (me.meaningId IS NULL), me.id
                LIMIT 1), '') AS imagePath,
            COALESCE((SELECT me.remoteUrl FROM media me
                WHERE me.vocabularyId = v.id AND me.type = 'IMAGE'
                    AND (me.meaningId = m.id OR me.meaningId IS NULL)
                ORDER BY (me.meaningId IS NULL), me.id
                LIMIT 1), '') AS imageRemoteUrl
        FROM vocabulary v
        JOIN meaning m ON m.vocabularyId = v.id
        JOIN learning_item li ON li.meaningId = m.id
        JOIN review_state rs ON rs.learningItemId = li.id
        WHERE rs.lapses > 0
        GROUP BY v.id
        ORDER BY MAX(rs.lapses) DESC, MIN(rs.dueAt) ASC
        LIMIT :limit
        """,
    )
    fun observeDifficult(limit: Int): Flow<List<WordListRow>>

    @Query("SELECT COUNT(*) FROM vocabulary")
    fun observeWordCount(): Flow<Int>

    @Query("SELECT createdAt FROM vocabulary ORDER BY createdAt")
    fun observeCreationTimes(): Flow<List<Long>>

    @Query("SELECT COUNT(*) FROM vocabulary")
    suspend fun wordCount(): Int
}

@Dao
interface MeaningDao {
    @Insert
    suspend fun insert(entity: MeaningEntity): Long

    @Update
    suspend fun update(entity: MeaningEntity)

    @Delete
    suspend fun delete(entity: MeaningEntity)

    @Query("SELECT * FROM meaning WHERE id = :id")
    suspend fun getById(id: Long): MeaningEntity?

    @Query("SELECT * FROM meaning WHERE vocabularyId = :vocabularyId ORDER BY id")
    suspend fun getByVocabulary(vocabularyId: Long): List<MeaningEntity>

    @Query("SELECT * FROM meaning")
    suspend fun getAllOnce(): List<MeaningEntity>
}

@Dao
interface ExampleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<ExampleEntity>): List<Long>

    @Query("SELECT * FROM example WHERE meaningId = :meaningId ORDER BY id")
    suspend fun getByMeaning(meaningId: Long): List<ExampleEntity>

    @Query("DELETE FROM example WHERE meaningId = :meaningId")
    suspend fun deleteByMeaning(meaningId: Long)

    @Query("SELECT * FROM example")
    suspend fun getAllOnce(): List<ExampleEntity>
}

@Dao
interface MediaDao {
    @Insert
    suspend fun insert(entity: MediaEntity): Long

    @Update
    suspend fun update(entity: MediaEntity)

    @Query("SELECT * FROM media WHERE vocabularyId = :vocabularyId")
    suspend fun getByVocabulary(vocabularyId: Long): List<MediaEntity>

    @Query("SELECT * FROM media WHERE vocabularyId = :vocabularyId AND type = :type LIMIT 1")
    suspend fun getByType(vocabularyId: Long, type: com.vocabforge.domain.model.MediaType): MediaEntity?

    @Query("UPDATE media SET localPath = :localPath, downloadState = :state WHERE id = :id")
    suspend fun updateLocal(
        id: Long,
        localPath: String,
        state: com.vocabforge.domain.model.DownloadState,
    )

    @Query("DELETE FROM media WHERE meaningId = :meaningId AND type = :type")
    suspend fun deleteByMeaningAndType(
        meaningId: Long,
        type: com.vocabforge.domain.model.MediaType,
    )

    @Query("SELECT * FROM media WHERE downloadState = 'REMOTE'")
    suspend fun getRemote(): List<MediaEntity>

    @Query("SELECT * FROM media")
    suspend fun getAllOnce(): List<MediaEntity>
}

@Dao
interface CollectionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: CollectionEntity): Long

    @Delete
    suspend fun delete(entity: CollectionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addWord(crossRef: CollectionWordEntity)

    @Query("DELETE FROM collection_word WHERE collectionId = :collectionId AND vocabularyId = :vocabularyId")
    suspend fun removeWord(collectionId: Long, vocabularyId: Long)

    @Query(
        """
        SELECT c.id AS id, c.name AS name, c.description AS description,
            COUNT(cw.vocabularyId) AS wordCount, c.createdAt AS createdAt
        FROM collection c
        LEFT JOIN collection_word cw ON cw.collectionId = c.id
        GROUP BY c.id ORDER BY c.name COLLATE NOCASE
        """,
    )
    fun observeWithCounts(): Flow<List<CollectionRow>>

    @Query("SELECT * FROM collection ORDER BY name COLLATE NOCASE")
    suspend fun getAllOnce(): List<CollectionEntity>

    @Query("SELECT * FROM collection_word")
    suspend fun getAllCrossRefsOnce(): List<CollectionWordEntity>

    @Query("SELECT collectionId FROM collection_word WHERE vocabularyId = :vocabularyId")
    suspend fun getCollectionIds(vocabularyId: Long): List<Long>

    @Query("SELECT * FROM collection WHERE id = :id")
    suspend fun getById(id: Long): CollectionEntity?
}

@Dao
interface LearningItemDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: LearningItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(entities: List<LearningItemEntity>): List<Long>

    @Query("SELECT * FROM learning_item WHERE id = :id")
    suspend fun getById(id: Long): LearningItemEntity?

    @Query("SELECT * FROM learning_item WHERE meaningId = :meaningId AND cardType = :cardType LIMIT 1")
    suspend fun getByMeaningAndType(
        meaningId: Long,
        cardType: com.vocabforge.domain.model.CardType,
    ): LearningItemEntity?

    @Query("SELECT * FROM learning_item WHERE meaningId = :meaningId")
    suspend fun getByMeaning(meaningId: Long): List<LearningItemEntity>

    @Query("UPDATE learning_item SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("SELECT * FROM learning_item")
    suspend fun getAllOnce(): List<LearningItemEntity>
}

@Dao
interface ReviewDao {
    @Insert
    suspend fun insertState(entity: ReviewStateEntity): Long

    @Update
    suspend fun updateState(entity: ReviewStateEntity)

    @Upsert
    suspend fun upsertState(entity: ReviewStateEntity)

    @Query("SELECT * FROM review_state WHERE learningItemId = :learningItemId LIMIT 1")
    suspend fun getStateForItem(learningItemId: Long): ReviewStateEntity?

    @Query(
        """
        SELECT rs.* FROM review_state rs
        JOIN learning_item li ON li.id = rs.learningItemId
        WHERE rs.dueAt <= :now AND li.enabled = 1
        ORDER BY rs.dueAt ASC LIMIT :limit
        """,
    )
    suspend fun getDueStates(now: Long, limit: Int): List<ReviewStateEntity>

    @Query(
        """
        SELECT rs.* FROM review_state rs
        JOIN learning_item li ON li.id = rs.learningItemId
        WHERE li.enabled = 1
        ORDER BY rs.dueAt ASC
        """,
    )
    suspend fun getAllStatesOrdered(): List<ReviewStateEntity>

    @Query("SELECT * FROM review_state")
    suspend fun getAllOnce(): List<ReviewStateEntity>

    @Query(
        """
        SELECT rs.* FROM review_state rs
        JOIN learning_item li ON li.id = rs.learningItemId
        WHERE li.enabled = 1
        """,
    )
    fun observeAllStates(): Flow<List<ReviewStateEntity>>

    @Query(
        """
        SELECT COUNT(*) FROM review_state rs
        JOIN learning_item li ON li.id = rs.learningItemId
        WHERE rs.dueAt <= :now AND li.enabled = 1
        """,
    )
    suspend fun dueCount(now: Long): Int

    @Query(
        """
        SELECT COUNT(*) FROM review_state rs
        JOIN learning_item li ON li.id = rs.learningItemId
        WHERE rs.dueAt <= :now AND li.enabled = 1
        """,
    )
    fun observeDueCount(now: Long): Flow<Int>

    @Query("SELECT dueAt FROM review_state WHERE dueAt >= :from AND dueAt < :to AND state != 'NEW'")
    fun observeDueTimesBetween(from: Long, to: Long): Flow<List<Long>>

    @Query(
        "SELECT COUNT(*) FROM review_state WHERE firstReviewedAt IS NOT NULL " +
            "AND firstReviewedAt >= :start AND firstReviewedAt < :end",
    )
    suspend fun newIntroducedBetween(start: Long, end: Long): Int

    @Query(
        "SELECT COUNT(*) FROM review_log WHERE reviewedAt >= :start AND reviewedAt < :end " +
            "AND rating IS NOT NULL",
    )
    suspend fun reviewedNonNewBetween(start: Long, end: Long): Int

    @Query(
        """
        SELECT rs.* FROM review_state rs
        JOIN learning_item li ON li.id = rs.learningItemId
        WHERE rs.dueAt <= :now AND li.enabled = 1
        ORDER BY rs.dueAt ASC
        """,
    )
    suspend fun getDueStatesAll(now: Long): List<ReviewStateEntity>

    @Query("SELECT COUNT(*) FROM review_state WHERE state IN ('LEARNING','RELEARNING')")
    fun observeLearningCount(): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM learning_item li LEFT JOIN review_state rs ON rs.learningItemId = li.id " +
            "WHERE rs.id IS NULL OR rs.state = 'NEW'",
    )
    fun observeNewCount(): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM review_log WHERE " +
            "date(reviewedAt / 1000, 'unixepoch', 'localtime') = date('now', 'localtime')",
    )
    fun observeReviewedToday(): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM review_log WHERE " +
            "date(reviewedAt / 1000, 'unixepoch', 'localtime') = date('now', 'localtime')",
    )
    suspend fun reviewedToday(): Int

    @Insert
    suspend fun insertLog(entity: ReviewLogEntity): Long

    @Query("SELECT * FROM review_log ORDER BY reviewedAt DESC")
    fun observeLogs(): Flow<List<ReviewLogEntity>>

    @Query(
        """
        SELECT rl.id AS id, rl.learningItemId AS learningItemId, rl.reviewedAt AS reviewedAt,
            rl.rating AS rating, rl.exerciseType AS exerciseType, rl.wasCorrect AS wasCorrect,
            rl.responseTimeMs AS responseTimeMs, rl.previousState AS previousState,
            v.id AS vocabularyId, v.word AS word, li.cardType AS cardType
        FROM review_log rl
        JOIN learning_item li ON li.id = rl.learningItemId
        JOIN meaning m ON m.id = li.meaningId
        JOIN vocabulary v ON v.id = m.vocabularyId
        ORDER BY rl.reviewedAt DESC
        """,
    )
    fun observeHistory(): Flow<List<ReviewHistoryRow>>

    @Query("SELECT * FROM review_log ORDER BY reviewedAt ASC")
    fun observeLogsAscending(): Flow<List<ReviewLogEntity>>

    @Query("SELECT reviewedAt FROM review_log WHERE reviewedAt >= :from")
    suspend fun reviewTimesSince(from: Long): List<Long>

    @Query("SELECT * FROM review_log ORDER BY reviewedAt DESC")
    suspend fun getAllLogsOnce(): List<ReviewLogEntity>

    @Query("SELECT state, COUNT(*) AS count FROM review_state GROUP BY state")
    suspend fun getStateCounts(): List<StateCountRow>

    @Query(
        "SELECT COUNT(*) AS total, " +
            "COALESCE(SUM(CASE WHEN wasCorrect THEN 1 ELSE 0 END), 0) AS correct FROM review_log",
    )
    suspend fun getAccuracy(): AccuracyRow

    @Query(
        """
        SELECT date(reviewedAt / 1000, 'unixepoch', 'localtime') AS day, COUNT(*) AS count
        FROM review_log WHERE reviewedAt >= :since
        GROUP BY day ORDER BY day
        """,
    )
    suspend fun getActivitySince(since: Long): List<ActivityRow>

    @Query("SELECT * FROM review_log WHERE learningItemId = :learningItemId ORDER BY reviewedAt DESC")
    suspend fun getLogsForItem(learningItemId: Long): List<ReviewLogEntity>

    @Query("DELETE FROM review_state")
    suspend fun deleteAllStates()

    @Query("DELETE FROM review_log")
    suspend fun deleteAllLogs()
}

@Dao
interface SkillDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: SkillProgressEntity): Long

    @Update
    suspend fun update(entity: SkillProgressEntity)

    @Query("SELECT * FROM skill_progress WHERE meaningId = :meaningId AND skillType = :skillType LIMIT 1")
    suspend fun get(
        meaningId: Long,
        skillType: com.vocabforge.domain.model.SkillType,
    ): SkillProgressEntity?

    @Query("SELECT * FROM skill_progress WHERE meaningId = :meaningId")
    suspend fun getByMeaning(meaningId: Long): List<SkillProgressEntity>

    @Query("SELECT * FROM skill_progress")
    suspend fun getAllOnce(): List<SkillProgressEntity>

    @Query("SELECT * FROM skill_progress")
    fun observeAll(): Flow<List<SkillProgressEntity>>

    @Query("DELETE FROM skill_progress")
    suspend fun deleteAll()
}

@Dao
interface ExerciseDao {
    @Insert
    suspend fun insert(entity: ExerciseAttemptEntity): Long

    @Query("SELECT * FROM exercise_attempt ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<ExerciseAttemptEntity>

    @Query("SELECT COUNT(*) FROM exercise_attempt WHERE meaningId = :meaningId AND isCorrect = 1")
    suspend fun correctCount(meaningId: Long): Int

    @Query("SELECT COUNT(*) FROM exercise_attempt WHERE meaningId = :meaningId")
    suspend fun attemptCount(meaningId: Long): Int

    @Query("DELETE FROM exercise_attempt")
    suspend fun deleteAll()
}

@Dao
interface BackupDao {
    @Query("SELECT * FROM vocabulary")
    suspend fun vocabulary(): List<VocabularyEntity>

    @Query("SELECT * FROM meaning")
    suspend fun meanings(): List<MeaningEntity>

    @Query("SELECT * FROM example")
    suspend fun examples(): List<ExampleEntity>

    @Query("SELECT * FROM media")
    suspend fun media(): List<MediaEntity>

    @Query("SELECT * FROM collection")
    suspend fun collections(): List<CollectionEntity>

    @Query("SELECT * FROM collection_word")
    suspend fun collectionWords(): List<CollectionWordEntity>

    @Query("SELECT * FROM learning_item")
    suspend fun learningItems(): List<LearningItemEntity>

    @Query("SELECT * FROM review_state")
    suspend fun reviewStates(): List<ReviewStateEntity>

    @Query("SELECT * FROM review_log")
    suspend fun reviewLogs(): List<ReviewLogEntity>

    @Query("SELECT * FROM skill_progress")
    suspend fun skillProgress(): List<SkillProgressEntity>

    @Query("SELECT * FROM exercise_attempt")
    suspend fun exerciseAttempts(): List<ExerciseAttemptEntity>

    @Query("DELETE FROM vocabulary")
    suspend fun clearVocabulary()

    @Query("DELETE FROM collection")
    suspend fun clearCollections()

    @Query("DELETE FROM review_log")
    suspend fun clearReviewLogs()

    @Query("DELETE FROM exercise_attempt")
    suspend fun clearExerciseAttempts()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVocabulary(entities: List<VocabularyEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeanings(entities: List<MeaningEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExamples(entities: List<ExampleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMedia(entities: List<MediaEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollections(entities: List<CollectionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCollectionWords(entities: List<CollectionWordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLearningItems(entities: List<LearningItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReviewStates(entities: List<ReviewStateEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReviewLogs(entities: List<ReviewLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSkillProgress(entities: List<SkillProgressEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExerciseAttempts(entities: List<ExerciseAttemptEntity>)
}

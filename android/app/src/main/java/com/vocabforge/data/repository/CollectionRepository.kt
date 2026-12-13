package com.vocabforge.data.repository

import com.vocabforge.data.local.dao.CollectionDao
import com.vocabforge.data.local.entity.CollectionEntity
import com.vocabforge.data.local.entity.CollectionWordEntity
import com.vocabforge.data.local.relation.CollectionRow
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

@Singleton
class CollectionRepository @Inject constructor(
    private val collectionDao: CollectionDao,
    private val clock: Clock,
) {
    fun observeCollections(): Flow<List<CollectionRow>> = collectionDao.observeWithCounts()

    suspend fun create(name: String, description: String = ""): Long {
        val clean = name.trim()
        if (clean.isBlank()) return -1
        return collectionDao.insert(
            CollectionEntity(
                name = clean,
                description = description.trim(),
                createdAt = clock.millis(),
            ),
        )
    }

    suspend fun delete(collectionId: Long) {
        collectionDao.getById(collectionId)?.let { collectionDao.delete(it) }
    }

    suspend fun addWord(collectionId: Long, vocabularyId: Long) {
        collectionDao.addWord(CollectionWordEntity(collectionId, vocabularyId))
    }

    suspend fun removeWord(collectionId: Long, vocabularyId: Long) {
        collectionDao.removeWord(collectionId, vocabularyId)
    }

    suspend fun collectionsForWord(vocabularyId: Long): List<CollectionEntity> =
        collectionDao.getCollectionIds(vocabularyId).mapNotNull { collectionDao.getById(it) }
}

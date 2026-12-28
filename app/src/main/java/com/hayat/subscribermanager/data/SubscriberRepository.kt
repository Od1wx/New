package com.hayat.subscribermanager.data

import kotlinx.coroutines.flow.Flow

class SubscriberRepository(private val dao: SubscriberDao) {

    fun observeAll(): Flow<List<Subscriber>> = dao.getAll()

    fun search(query: String): Flow<List<Subscriber>> =
        if (query.isBlank()) dao.getAll() else dao.search(query.trim())

    suspend fun save(subscriber: Subscriber): Long = dao.upsert(subscriber)

    suspend fun update(subscriber: Subscriber) = dao.update(subscriber)

    suspend fun delete(subscriber: Subscriber) = dao.delete(subscriber)

    suspend fun getById(id: Long): Subscriber? = dao.getById(id)
}

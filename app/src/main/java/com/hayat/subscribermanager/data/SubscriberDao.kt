package com.hayat.subscribermanager.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SubscriberDao {

    @Query("SELECT * FROM subscribers ORDER BY name ASC")
    fun getAll(): Flow<List<Subscriber>>

    @Query(
        """
        SELECT * FROM subscribers
        WHERE name LIKE '%' || :query || '%' OR username LIKE '%' || :query || '%'
        ORDER BY name ASC
        """
    )
    fun search(query: String): Flow<List<Subscriber>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(subscriber: Subscriber): Long

    @Update
    suspend fun update(subscriber: Subscriber)

    @Delete
    suspend fun delete(subscriber: Subscriber)

    @Query("SELECT * FROM subscribers WHERE id = :id")
    suspend fun getById(id: Long): Subscriber?
}

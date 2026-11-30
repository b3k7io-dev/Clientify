package com.clientify.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.clientify.domain.model.SearchHistoryEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface SearchHistoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: SearchHistoryEntry): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<SearchHistoryEntry>)

    @Query("SELECT * FROM search_history ORDER BY createdAt DESC")
    fun getAll(): Flow<List<SearchHistoryEntry>>

    @Query("SELECT * FROM search_history ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<SearchHistoryEntry>

    @Query("SELECT * FROM search_history WHERE id = :id")
    suspend fun getById(id: Long): SearchHistoryEntry?

    @Delete
    suspend fun delete(entry: SearchHistoryEntry)

    @Query("DELETE FROM search_history")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM search_history")
    suspend fun count(): Int
}

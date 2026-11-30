package com.clientify.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.clientify.domain.model.Contact
import com.clientify.domain.model.MessageTemplate
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    @Insert
    suspend fun insert(contact: Contact): Long

    @Update
    suspend fun update(contact: Contact)

    @Delete
    suspend fun delete(contact: Contact)

    @Query("SELECT * FROM contacts ORDER BY createdAt DESC")
    fun getAll(): Flow<List<Contact>>

    @Query("SELECT * FROM contacts WHERE status = :status")
    fun getByStatus(status: String): Flow<List<Contact>>

    @Query("SELECT COUNT(*) FROM contacts")
    suspend fun count(): Int
}

@Dao
interface TemplateDao {
    @Insert
    suspend fun insert(template: MessageTemplate): Long

    @Delete
    suspend fun delete(template: MessageTemplate)

    @Query("SELECT * FROM templates ORDER BY createdAt DESC")
    fun getAll(): Flow<List<MessageTemplate>>
}

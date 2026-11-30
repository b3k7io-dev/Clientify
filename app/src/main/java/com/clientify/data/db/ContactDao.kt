package com.clientify.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.clientify.domain.model.Contact
import com.clientify.domain.model.MessageTemplate
import com.clientify.domain.model.OutreachLog
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(contact: Contact): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(contacts: List<Contact>)

    @Update
    suspend fun update(contact: Contact)

    @Delete
    suspend fun delete(contact: Contact)

    @Query("SELECT * FROM contacts ORDER BY createdAt DESC")
    fun getAll(): Flow<List<Contact>>

    @Query("SELECT * FROM contacts ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<Contact>

    @Query("SELECT * FROM contacts WHERE status = :status ORDER BY createdAt DESC")
    fun getByStatus(status: String): Flow<List<Contact>>

    @Query("UPDATE contacts SET status = :status, sentAt = :sentAt WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, sentAt: Long?)

    @Query("DELETE FROM contacts")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM contacts")
    suspend fun count(): Int
}

@Dao
interface TemplateDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: MessageTemplate): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(templates: List<MessageTemplate>)

    @Update
    suspend fun update(template: MessageTemplate)

    @Delete
    suspend fun delete(template: MessageTemplate)

    @Query("SELECT * FROM templates ORDER BY createdAt DESC")
    fun getAll(): Flow<List<MessageTemplate>>

    @Query("SELECT * FROM templates ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<MessageTemplate>

    @Query("DELETE FROM templates")
    suspend fun deleteAll()
}

@Dao
interface OutreachLogDao {
    @Insert
    suspend fun insert(log: OutreachLog): Long

    @Query("SELECT * FROM outreach_logs ORDER BY timestamp DESC LIMIT 100")
    fun getRecent(): Flow<List<OutreachLog>>

    @Query("DELETE FROM outreach_logs")
    suspend fun deleteAll()
}

package com.clientify.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.clientify.domain.model.Contact
import com.clientify.domain.model.MessageTemplate
import com.clientify.domain.model.SearchHistoryEntry

@Database(
    entities = [SearchHistoryEntry::class, Contact::class, MessageTemplate::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun contactDao(): ContactDao
    abstract fun templateDao(): TemplateDao
}

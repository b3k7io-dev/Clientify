package com.clientify.ui.contacts

import android.content.Context
import android.net.Uri
import com.clientify.domain.model.Contact
import com.clientify.domain.model.MessageTemplate
import com.clientify.domain.model.SearchHistoryEntry
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken

data class ContactsBackupPayload(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val contacts: List<Contact> = emptyList(),
    val templates: List<MessageTemplate> = emptyList()
)

object BackupManager {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    fun writeContactsCsv(context: Context, uri: Uri, contacts: List<Contact>): Boolean {
        return context.contentResolver.openOutputStream(uri)?.use { stream ->
            val sb = StringBuilder()
            sb.append("channel_title,contact_value,contact_type,status,notes,created_at\n")
            contacts.forEach { c ->
                sb.append("\"").append(c.channelTitle.replace("\"", "\"\"")).append("\",")
                sb.append("\"").append(c.contactValue.replace("\"", "\"\"")).append("\",")
                sb.append("\"").append(c.contactType.replace("\"", "\"\"")).append("\",")
                sb.append("\"").append(c.status.replace("\"", "\"\"")).append("\",")
                sb.append("\"").append(c.notes.replace("\"", "\"\"")).append("\",")
                sb.append(c.createdAt).append("\n")
            }
            stream.write(sb.toString().toByteArray(Charsets.UTF_8))
            stream.flush()
            true
        } ?: false
    }

    fun writeContactsJson(
        context: Context,
        uri: Uri,
        contacts: List<Contact>,
        templates: List<MessageTemplate>
    ): Boolean {
        val payload = ContactsBackupPayload(
            contacts = contacts,
            templates = templates
        )
        return context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(gson.toJson(payload).toByteArray(Charsets.UTF_8))
            stream.flush()
            true
        } ?: false
    }

    fun writeHistoryJson(context: Context, uri: Uri, history: List<SearchHistoryEntry>): Boolean {
        return context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(gson.toJson(history).toByteArray(Charsets.UTF_8))
            stream.flush()
            true
        } ?: false
    }

    fun importContactsBackup(context: Context, uri: Uri): Pair<List<Contact>, List<MessageTemplate>> {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        }?.trim() ?: return emptyList<Contact>() to emptyList()

        if (text.isBlank()) return emptyList<Contact>() to emptyList()

        if (text.startsWith("{")) {
            val payload = runCatching {
                gson.fromJson(text, ContactsBackupPayload::class.java)
            }.getOrNull()
            if (payload != null) {
                val cleanContacts = payload.contacts.map {
                    it.copy(id = 0)
                }
                val cleanTemplates = payload.templates.map {
                    it.copy(id = 0)
                }
                return cleanContacts to cleanTemplates
            }
        }

        if (text.startsWith("[")) {
            val listType = object : TypeToken<List<Contact>>() {}.type
            val list = runCatching {
                gson.fromJson<List<Contact>>(text, listType)
            }.getOrNull().orEmpty().map { it.copy(id = 0) }
            return list to emptyList()
        }

        // Fallback: parse CSV
        val lines = text.lines().filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList<Contact>() to emptyList()

        val startIdx = if (lines.first().lowercase().contains("contact_value")) 1 else 0
        val parsed = mutableListOf<Contact>()
        for (i in startIdx until lines.size) {
            val cols = parseCsvLine(lines[i])
            if (cols.size >= 2) {
                val title = cols.getOrNull(0)?.ifBlank { "Без названия" } ?: "Без названия"
                val value = cols.getOrNull(1)?.trim().orEmpty()
                if (value.isBlank()) continue
                val type = cols.getOrNull(2)?.ifBlank { "telegram" } ?: "telegram"
                val status = cols.getOrNull(3)?.ifBlank { "queued" } ?: "queued"
                val notes = cols.getOrNull(4).orEmpty()
                parsed.add(
                    Contact(
                        channelTitle = title,
                        contactValue = value,
                        contactType = type,
                        status = status,
                        notes = notes
                    )
                )
            }
        }
        return parsed to emptyList()
    }

    private fun parseCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' -> {
                    if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                        cur.append('"')
                        i++
                    } else {
                        inQuotes = !inQuotes
                    }
                }
                ch == ',' && !inQuotes -> {
                    out.add(cur.toString())
                    cur.clear()
                }
                else -> cur.append(ch)
            }
            i++
        }
        out.add(cur.toString())
        return out
    }
}

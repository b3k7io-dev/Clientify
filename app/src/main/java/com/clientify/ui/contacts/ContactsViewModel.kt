package com.clientify.ui.contacts

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clientify.data.db.ContactDao
import com.clientify.data.db.TemplateDao
import com.clientify.data.util.TelegramLinkExtractor
import com.clientify.domain.model.Contact
import com.clientify.domain.model.MessageTemplate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class ContactsViewModel @Inject constructor(
    private val contactDao: ContactDao,
    private val templateDao: TemplateDao
) : ViewModel() {

    val contacts: StateFlow<List<Contact>> = contactDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val templates: StateFlow<List<MessageTemplate>> = templateDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun dismissBanner() {
        _statusBanner.value = null
    }

    fun addContact(title: String, value: String, type: String) {
        viewModelScope.launch {
            contactDao.insert(Contact(channelTitle = title, contactValue = value, contactType = type))
        }
    }

    fun deleteContact(contact: Contact) {
        viewModelScope.launch { contactDao.delete(contact) }
    }

    fun cycleStatus(contact: Contact) {
        val next = when (contact.status) {
            "queued" -> "sent"
            "sent" -> "skipped"
            else -> "queued"
        }
        viewModelScope.launch {
            contactDao.updateStatus(contact.id, next, if (next == "sent") System.currentTimeMillis() else null)
        }
    }

    fun addTemplate(name: String, body: String) {
        viewModelScope.launch {
            templateDao.insert(MessageTemplate(name = name, body = body))
        }
    }

    fun updateTemplate(template: MessageTemplate, name: String, body: String) {
        viewModelScope.launch {
            templateDao.update(template.copy(name = name, body = body))
        }
    }

    fun deleteTemplate(template: MessageTemplate) {
        viewModelScope.launch { templateDao.delete(template) }
    }

    fun exportCsv(context: Context, uri: Uri) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                BackupManager.writeContactsCsv(context, uri, contacts.value)
            }
            _statusBanner.value = "Экспортировано ${contacts.value.size} контактов в CSV"
        }
    }

    fun exportJson(context: Context, uri: Uri) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                BackupManager.writeContactsJson(context, uri, contacts.value, templates.value)
            }
            _statusBanner.value = "JSON бэкап сохранён (${contacts.value.size} конт., ${templates.value.size} шабл.)"
        }
    }

    fun importBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            val (importedContacts, importedTemplates) = withContext(Dispatchers.IO) {
                BackupManager.importContactsBackup(context, uri)
            }

            val existingKeys = contactDao.getAllOnce().map {
                (TelegramLinkExtractor.normalizeUsername(it.contactValue) ?: it.contactValue).lowercase()
            }.toMutableSet()

            val uniqueContacts = importedContacts.filter { c ->
                val key = (TelegramLinkExtractor.normalizeUsername(c.contactValue) ?: c.contactValue).lowercase()
                existingKeys.add(key)
            }
            if (uniqueContacts.isNotEmpty()) {
                contactDao.insertAll(uniqueContacts)
            }

            val existingTplNames = templateDao.getAllOnce().map { it.name.lowercase() }.toMutableSet()
            val uniqueTemplates = importedTemplates.filter { existingTplNames.add(it.name.lowercase()) }
            if (uniqueTemplates.isNotEmpty()) {
                templateDao.insertAll(uniqueTemplates)
            }

            _statusBanner.value = "Импортировано: +${uniqueContacts.size} контактов, +${uniqueTemplates.size} шаблонов"
        }
    }
}

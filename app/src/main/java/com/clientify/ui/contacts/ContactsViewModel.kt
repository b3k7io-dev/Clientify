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
            val trimmedValue = value.trim()
            if (trimmedValue.isEmpty()) {
                _statusBanner.value = "Введите контакт"
                return@launch
            }
            val finalValue = if (type == "telegram") {
                val username = TelegramLinkExtractor.normalizeUsername(trimmedValue)
                if (username == null) {
                    _statusBanner.value = "Укажите корректный @username или ссылку t.me/..."
                    return@launch
                }
                "@$username"
            } else {
                trimmedValue
            }
            val existing = contactDao.getAllOnce().any { c ->
                val u1 = TelegramLinkExtractor.normalizeUsername(c.contactValue)
                val u2 = TelegramLinkExtractor.normalizeUsername(finalValue)
                if (u1 != null && u2 != null) u1.equals(u2, ignoreCase = true)
                else c.contactValue.equals(finalValue, ignoreCase = true)
            }
            if (existing) {
                _statusBanner.value = "$finalValue уже в списке"
                return@launch
            }
            val cleanTitle = title.trim().ifBlank { finalValue }
            contactDao.insert(Contact(channelTitle = cleanTitle, contactValue = finalValue, contactType = type))
            _statusBanner.value = "Контакт $finalValue добавлен"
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
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    BackupManager.writeContactsCsv(context, uri, contacts.value)
                }
            }.getOrDefault(false)
            _statusBanner.value = if (ok) {
                "Экспортировано ${contacts.value.size} контактов в CSV"
            } else {
                "Не удалось сохранить CSV файл"
            }
        }
    }

    fun exportJson(context: Context, uri: Uri) {
        viewModelScope.launch {
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    BackupManager.writeContactsJson(context, uri, contacts.value, templates.value)
                }
            }.getOrDefault(false)
            _statusBanner.value = if (ok) {
                "JSON бэкап сохранён (${contacts.value.size} конт., ${templates.value.size} шабл.)"
            } else {
                "Не удалось сохранить JSON бэкап"
            }
        }
    }

    fun importBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            val parsed = runCatching {
                withContext(Dispatchers.IO) {
                    BackupManager.importContactsBackup(context, uri)
                }
            }.getOrElse {
                _statusBanner.value = "Не удалось прочитать файл импорта"
                return@launch
            }
            val (importedContacts, importedTemplates) = parsed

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

            _statusBanner.value = if (uniqueContacts.isEmpty() && uniqueTemplates.isEmpty() && importedContacts.isEmpty() && importedTemplates.isEmpty()) {
                "Файл импорта пуст или имеет неподдерживаемый формат"
            } else {
                "Импортировано: +${uniqueContacts.size} контактов, +${uniqueTemplates.size} шаблонов"
            }
        }
    }
}

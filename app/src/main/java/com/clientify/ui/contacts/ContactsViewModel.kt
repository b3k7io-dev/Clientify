package com.clientify.ui.contacts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clientify.data.db.ContactDao
import com.clientify.data.db.TemplateDao
import com.clientify.domain.model.Contact
import com.clientify.domain.model.MessageTemplate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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

    fun addContact(title: String, value: String, type: String) {
        viewModelScope.launch {
            contactDao.insert(Contact(channelTitle = title, contactValue = value, contactType = type))
        }
    }

    fun deleteContact(contact: Contact) {
        viewModelScope.launch { contactDao.delete(contact) }
    }

    fun addTemplate(name: String, body: String) {
        viewModelScope.launch {
            templateDao.insert(MessageTemplate(name = name, body = body))
        }
    }

    fun deleteTemplate(template: MessageTemplate) {
        viewModelScope.launch { templateDao.delete(template) }
    }
}

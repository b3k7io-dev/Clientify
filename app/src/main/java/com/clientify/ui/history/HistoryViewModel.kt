package com.clientify.ui.history

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clientify.data.db.SearchHistoryDao
import com.clientify.domain.model.SearchHistoryEntry
import com.clientify.ui.contacts.BackupManager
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
class HistoryViewModel @Inject constructor(
    private val searchHistoryDao: SearchHistoryDao
) : ViewModel() {

    val history: StateFlow<List<SearchHistoryEntry>> = searchHistoryDao.getAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _exportMessage = MutableStateFlow<String?>(null)
    val exportMessage: StateFlow<String?> = _exportMessage.asStateFlow()

    fun dismissMessage() {
        _exportMessage.value = null
    }

    fun delete(entry: SearchHistoryEntry) {
        viewModelScope.launch { searchHistoryDao.delete(entry) }
    }

    fun clearAll() {
        viewModelScope.launch { searchHistoryDao.deleteAll() }
    }

    fun exportHistoryJson(context: Context, uri: Uri) {
        viewModelScope.launch {
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    BackupManager.writeHistoryJson(context, uri, history.value)
                }
            }.getOrDefault(false)
            _exportMessage.value = if (ok) {
                "Экспортировано ${history.value.size} записей истории"
            } else {
                "Не удалось экспортировать историю"
            }
        }
    }
}

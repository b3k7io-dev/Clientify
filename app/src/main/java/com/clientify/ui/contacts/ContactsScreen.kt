package com.clientify.ui.contacts

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.clientify.domain.model.Contact
import com.clientify.domain.model.MessageTemplate
import com.clientify.ui.components.AppTextField
import com.clientify.ui.components.EmptyIllustrationType
import com.clientify.ui.components.EmptyStateCard
import com.clientify.ui.components.GlassCard
import com.clientify.ui.components.LiquidChip
import com.clientify.ui.components.LiquidGradientButton
import com.clientify.ui.components.SecondaryButton
import com.clientify.ui.components.SegmentedControl
import com.clientify.ui.components.StaggeredItem
import com.clientify.ui.components.SwipeToDeleteContainer
import com.clientify.ui.theme.Border
import com.clientify.ui.theme.BorderLight
import com.clientify.ui.theme.SurfaceElevated
import com.clientify.ui.theme.SurfaceElevatedLight
import com.clientify.ui.theme.TextMuted
import com.clientify.ui.theme.TextMutedLight
import com.clientify.ui.theme.TextSecondary
import com.clientify.ui.theme.TextSecondaryLight

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactsScreen(viewModel: ContactsViewModel = hiltViewModel()) {
    val contacts by viewModel.contacts.collectAsState()
    val templates by viewModel.templates.collectAsState()
    val banner by viewModel.statusBanner.collectAsState()

    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddContact by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var editingTemplate by remember { mutableStateOf<MessageTemplate?>(null) }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val primary = MaterialTheme.colorScheme.primary

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let { viewModel.exportCsv(context, it) } }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.exportJson(context, it) } }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.importBackup(context, it) } }

    val pullRefreshState = rememberPullToRefreshState()
    LaunchedEffect(pullRefreshState.isRefreshing) {
        if (pullRefreshState.isRefreshing) pullRefreshState.endRefresh()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(pullRefreshState.nestedScrollConnection)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Лиды",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isDark) SurfaceElevated else SurfaceElevatedLight)
                        .border(1.dp, if (isDark) Border else BorderLight, RoundedCornerShape(10.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (selectedTab == 0) showAddContact = true else {
                                editingTemplate = null
                                showTemplateDialog = true
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Добавить", tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                }
            }

            banner?.let { msg ->
                Spacer(modifier = Modifier.height(8.dp))
                GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 10.dp, contentPadding = 10.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(msg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.dismissBanner() }) {
                            Text("ОК", color = primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            SegmentedControl(
                options = listOf(0 to "Контакты (${contacts.size})", 1 to "Шаблоны (${templates.size})"),
                selected = selectedTab,
                onSelect = { selectedTab = it }
            )
            Spacer(modifier = Modifier.height(10.dp))

            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                },
                modifier = Modifier.weight(1f),
                label = "contactsTabAnim"
            ) { tab ->
                if (tab == 0) {
                    ContactsTab(
                        contacts = contacts,
                        onAdd = { showAddContact = true },
                        onCycleStatus = viewModel::cycleStatus,
                        onDelete = viewModel::deleteContact,
                        onExportCsv = { exportCsvLauncher.launch("clientify_contacts.csv") },
                        onExportJson = { exportJsonLauncher.launch("clientify_backup.json") },
                        onImport = { importLauncher.launch(arrayOf("application/json", "text/csv", "text/comma-separated-values", "*/*")) }
                    )
                } else {
                    TemplatesTab(
                        templates = templates,
                        onAdd = {
                            editingTemplate = null
                            showTemplateDialog = true
                        },
                        onEdit = {
                            editingTemplate = it
                            showTemplateDialog = true
                        },
                        onDelete = viewModel::deleteTemplate
                    )
                }
            }
        }

        PullToRefreshContainer(
            state = pullRefreshState,
            modifier = Modifier.align(Alignment.TopCenter)
        )
    }

    if (showAddContact) {
        AddContactDialog(
            onDismiss = { showAddContact = false },
            onAdd = { title, value, type ->
                viewModel.addContact(title, value, type)
                showAddContact = false
            }
        )
    }

    if (showTemplateDialog) {
        TemplateEditorDialog(
            existing = editingTemplate,
            onDismiss = { showTemplateDialog = false },
            onSave = { name, body ->
                val cur = editingTemplate
                if (cur == null) viewModel.addTemplate(name, body)
                else viewModel.updateTemplate(cur, name, body)
                showTemplateDialog = false
            }
        )
    }
}

@Composable
private fun ContactsTab(
    contacts: List<Contact>,
    onAdd: () -> Unit,
    onCycleStatus: (Contact) -> Unit,
    onDelete: (Contact) -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onImport: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val mutedColor = if (isDark) TextMuted else TextMutedLight
    val secColor = if (isDark) TextSecondary else TextSecondaryLight

    var search by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf("all") }

    val filtered = remember(contacts, search, statusFilter) {
        contacts.filter { c ->
            val matchStatus = when (statusFilter) {
                "queued" -> c.status == "queued"
                "sent" -> c.status == "sent"
                "failed" -> c.status == "failed" || c.status == "skipped"
                else -> true
            }
            val q = search.trim()
            val matchText = q.isEmpty() ||
                c.channelTitle.contains(q, ignoreCase = true) ||
                c.contactValue.contains(q, ignoreCase = true)
            matchStatus && matchText
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SecondaryButton(
                    text = "Импорт",
                    onClick = onImport,
                    modifier = Modifier.weight(1f)
                )
                if (contacts.isNotEmpty()) {
                    SecondaryButton(
                        text = "CSV",
                        onClick = onExportCsv,
                        modifier = Modifier.weight(1f)
                    )
                    SecondaryButton(
                        text = "JSON",
                        onClick = onExportJson,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (contacts.isNotEmpty()) {
            item {
                AppTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = "Поиск...",
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = mutedColor, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Default.Close, contentDescription = null, tint = mutedColor, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                )
            }
            item {
                SegmentedControl(
                    options = listOf(
                        "all" to "Все",
                        "queued" to "Очередь",
                        "sent" to "Готово",
                        "failed" to "Ошибки"
                    ),
                    selected = statusFilter,
                    onSelect = { statusFilter = it }
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    type = EmptyIllustrationType.CONTACTS,
                    title = if (contacts.isEmpty()) "Контактов нет" else "Ничего не найдено",
                    actionLabel = if (contacts.isEmpty()) "Добавить" else null,
                    onAction = if (contacts.isEmpty()) onAdd else null
                )
            }
        }

        itemsIndexed(
            items = filtered,
            key = { _, c -> "c_${c.id}" }
        ) { index, contact ->
            StaggeredItem(index = index) {
                SwipeToDeleteContainer(onDelete = { onDelete(contact) }) {
                    GlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 14.dp, contentPadding = 12.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = contact.channelTitle,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = contact.contactValue,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val isDone = contact.status == "sent"
                                val statusText = when (contact.status) {
                                    "sent" -> "Готово"
                                    "skipped" -> "Пропуск"
                                    "failed" -> "Ошибка"
                                    else -> "Очередь"
                                }
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isDone) primary else if (isDark) SurfaceElevated else SurfaceElevatedLight)
                                        .border(1.dp, if (isDone) primary else if (isDark) Border else BorderLight, RoundedCornerShape(8.dp))
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onCycleStatus(contact)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = statusText,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isDone) onPrimary else secColor
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onDelete(contact)
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        Icons.Default.Delete,
                                        contentDescription = "Удалить",
                                        tint = mutedColor,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplatesTab(
    templates: List<MessageTemplate>,
    onAdd: () -> Unit,
    onEdit: (MessageTemplate) -> Unit,
    onDelete: (MessageTemplate) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val mutedColor = if (isDark) TextMuted else TextMutedLight
    val secColor = if (isDark) TextSecondary else TextSecondaryLight

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(top = 2.dp, bottom = 24.dp)
    ) {
        item {
            LiquidGradientButton(
                text = "Новый шаблон",
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onAdd()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (templates.isEmpty()) {
            item {
                EmptyStateCard(
                    type = EmptyIllustrationType.BROADCAST,
                    title = "Шаблонов нет"
                )
            }
        }

        itemsIndexed(
            items = templates,
            key = { _, t -> "tpl_${t.id}" }
        ) { index, template ->
            StaggeredItem(index = index) {
                SwipeToDeleteContainer(onDelete = { onDelete(template) }) {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 14.dp,
                        contentPadding = 12.dp,
                        onClick = { onEdit(template) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = template.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = template.body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = secColor,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row {
                                IconButton(
                                    onClick = { onEdit(template) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Изменить", tint = secColor, modifier = Modifier.size(17.dp))
                                }
                                IconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onDelete(template)
                                    },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = mutedColor, modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddContactDialog(onDismiss: () -> Unit, onAdd: (String, String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("telegram") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Новый контакт") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = "Канал"
                )
                AppTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = "@username или t.me/..."
                )
                AppTextField(
                    value = type,
                    onValueChange = { type = it },
                    label = "Тип"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(title, value, type) },
                enabled = title.isNotBlank() && value.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Добавить")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateEditorDialog(
    existing: MessageTemplate?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var body by remember {
        mutableStateOf(
            existing?.body ?: "Привет! Пишу по каналу «{title}»."
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Новый шаблон" else "Редактировать") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AppTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Название"
                )
                AppTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = "Текст",
                    singleLine = false,
                    minLines = 3
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidChip(
                        label = "+ {title}",
                        selected = false,
                        onClick = { body = "$body {title}".trim() }
                    )
                    LiquidChip(
                        label = "+ {url}",
                        selected = false,
                        onClick = { body = "$body {url}".trim() }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, body) },
                enabled = name.isNotBlank() && body.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Отмена") } }
    )
}

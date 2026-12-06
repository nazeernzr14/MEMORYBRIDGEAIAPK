package com.example.ui.screens

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import coil.compose.AsyncImage
import com.example.data.model.FamilyMember
import com.example.data.model.MemoryCategory
import com.example.data.model.MemoryItem
import com.example.data.model.RelationshipCategory
import com.example.data.model.UploadedPhoto
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils
import com.example.viewmodel.CollectionLoadState
import com.example.viewmodel.MemoryBookUiState

private enum class MemoryHubSection {
    MEMORIES,
    IMPORTANT_PEOPLE
}

/**
 * Copies a provider-backed gallery URI into app-private cache immediately.
 * Uploads then read a stable local file instead of relying on a gallery/provider URI
 * remaining available after the picker closes.
 */
private fun copyPhotoToAppCache(context: Context, sourceUri: Uri): Uri {
    val input = context.contentResolver.openInputStream(sourceUri)
        ?: throw IOException("Android returned no readable stream for the selected photo.")

    val targetDir = File(context.cacheDir, "memory-photo-imports")
    if (!targetDir.exists() && !targetDir.mkdirs()) {
        input.close()
        throw IOException("Could not prepare temporary photo storage.")
    }

    val targetFile = File(
        targetDir,
        "memory_photo_${System.currentTimeMillis()}_${System.nanoTime()}.img"
    )

    try {
        input.use { source ->
            targetFile.outputStream().use { output -> source.copyTo(output) }
        }
        if (targetFile.length() <= 0L) {
            throw IOException("The selected photo file is empty.")
        }
        return Uri.fromFile(targetFile)
    } catch (error: Exception) {
        targetFile.delete()
        throw error
    }
}

private sealed interface MemoryHubView {
    data object Browse : MemoryHubView
    data class MemoryDetail(val memoryId: String) : MemoryHubView
    data class MemoryEditor(val memoryId: String?) : MemoryHubView
    data class PersonDetail(val personId: String) : MemoryHubView
    data class PersonEditor(val personId: String?) : MemoryHubView
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemoryBookHubScreen(
    headerTitle: String,
    headerSubtitle: String,
    uiState: MemoryBookUiState,
    canAddMemories: Boolean,
    canEditMemories: Boolean,
    canDeleteMemories: Boolean,
    canManageImportantPeople: Boolean,
    onRetry: () -> Unit,
    onSaveMemory: (
        existing: MemoryItem?,
        title: String,
        description: String,
        memoryDateMillis: Long,
        location: String,
        category: MemoryCategory,
        keptRemotePhotos: List<UploadedPhoto>,
        newLocalPhotoUris: List<Uri>,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteMemory: (MemoryItem, () -> Unit) -> Unit,
    onSaveFamilyMember: (
        existing: FamilyMember?,
        name: String,
        relationship: RelationshipCategory,
        phoneNumber: String,
        description: String,
        notes: String,
        keepExistingPhoto: Boolean,
        newPhotoUri: Uri?,
        onSuccess: () -> Unit
    ) -> Unit,
    onDeleteFamilyMember: (FamilyMember, () -> Unit) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var activeSection by rememberSaveable { mutableStateOf(MemoryHubSection.MEMORIES) }
    var activeView by remember { mutableStateOf<MemoryHubView>(MemoryHubView.Browse) }

    val memories = (uiState.memoriesState as? CollectionLoadState.Success)?.items.orEmpty()
    val people = (uiState.familyMembersState as? CollectionLoadState.Success)?.items.orEmpty()

    when (val view = activeView) {
        is MemoryHubView.MemoryDetail -> {
            val memory = memories.firstOrNull { it.resolvedId == view.memoryId }
            if (memory == null) {
                LaunchedEffect(Unit) { activeView = MemoryHubView.Browse }
            } else {
                MemoryDetailScreen(
                    memory = memory,
                    canEdit = canEditMemories,
                    canDelete = canDeleteMemories,
                    isSaving = uiState.isSaving,
                    onBack = { activeView = MemoryHubView.Browse },
                    onEdit = { activeView = MemoryHubView.MemoryEditor(memory.resolvedId) },
                    onDelete = {
                        onDeleteMemory(memory) { activeView = MemoryHubView.Browse }
                    }
                )
            }
            return
        }

        is MemoryHubView.MemoryEditor -> {
            val existing = view.memoryId?.let { id -> memories.firstOrNull { it.resolvedId == id } }
            MemoryEditorScreen(
                existingMemory = existing,
                isSaving = uiState.isSaving,
                uploadProgress = uiState.uploadProgress,
                onBack = {
                    activeView = if (existing != null) {
                        MemoryHubView.MemoryDetail(existing.resolvedId)
                    } else {
                        MemoryHubView.Browse
                    }
                },
                onSave = { title, description, dateMillis, location, category, keptPhotos, newUris ->
                    onSaveMemory(
                        existing,
                        title,
                        description,
                        dateMillis,
                        location,
                        category,
                        keptPhotos,
                        newUris
                    ) {
                        activeView = if (existing != null) {
                            MemoryHubView.MemoryDetail(existing.resolvedId)
                        } else {
                            MemoryHubView.Browse
                        }
                    }
                },
                onShowMessage = onShowMessage
            )
            return
        }

        is MemoryHubView.PersonDetail -> {
            val person = people.firstOrNull { it.resolvedId == view.personId }
            if (person == null) {
                LaunchedEffect(Unit) { activeView = MemoryHubView.Browse }
            } else {
                PersonDetailScreen(
                    person = person,
                    canManage = canManageImportantPeople,
                    isSaving = uiState.isSaving,
                    onBack = { activeView = MemoryHubView.Browse },
                    onEdit = { activeView = MemoryHubView.PersonEditor(person.resolvedId) },
                    onDelete = {
                        onDeleteFamilyMember(person) { activeView = MemoryHubView.Browse }
                    }
                )
            }
            return
        }

        is MemoryHubView.PersonEditor -> {
            val existing = view.personId?.let { id -> people.firstOrNull { it.resolvedId == id } }
            PersonEditorScreen(
                existingPerson = existing,
                isSaving = uiState.isSaving,
                uploadProgress = uiState.uploadProgress,
                onBack = {
                    activeView = if (existing != null) {
                        MemoryHubView.PersonDetail(existing.resolvedId)
                    } else {
                        MemoryHubView.Browse
                    }
                },
                onSave = { name, relationship, phone, description, notes, keepPhoto, newUri ->
                    onSaveFamilyMember(
                        existing,
                        name,
                        relationship,
                        phone,
                        description,
                        notes,
                        keepPhoto,
                        newUri
                    ) {
                        activeView = if (existing != null) {
                            MemoryHubView.PersonDetail(existing.resolvedId)
                        } else {
                            MemoryHubView.Browse
                        }
                    }
                },
                onShowMessage = onShowMessage
            )
            return
        }

        MemoryHubView.Browse -> Unit
    }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var newestFirst by rememberSaveable { mutableStateOf(true) }

    val selectedCategory = selectedCategoryName?.let { MemoryCategory.fromValue(it) }
    val syncMeta = uiState.memoriesState as? CollectionLoadState.Success

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header + Real-time Sync Pill
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = headerTitle,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.weight(1f)
                        )
                        if (syncMeta != null) {
                            StatusPill(
                                label = when {
                                    syncMeta.hasPendingWrites -> "Syncing..."
                                    syncMeta.isFromCache -> "Offline Cache"
                                    else -> "Live Sync"
                                },
                                containerColor = if (syncMeta.isFromCache) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                },
                                contentColor = if (syncMeta.isFromCache) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                icon = if (syncMeta.isFromCache) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone
                            )
                        }
                    }
                    Text(
                        text = headerSubtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Segmented Switch: Memory Book | Important People
            item {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SegmentedButton(
                        selected = activeSection == MemoryHubSection.MEMORIES,
                        onClick = { activeSection = MemoryHubSection.MEMORIES },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .testTag("tab_memory_book")
                    ) {
                        Text("Life Story (${memories.size})")
                    }
                    SegmentedButton(
                        selected = activeSection == MemoryHubSection.IMPORTANT_PEOPLE,
                        onClick = { activeSection = MemoryHubSection.IMPORTANT_PEOPLE },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Groups,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .testTag("tab_important_people")
                    ) {
                        Text("Faces (${people.size})")
                    }
                }
            }

            if (activeSection == MemoryHubSection.IMPORTANT_PEOPLE) {
                importantPeopleItems(
                    state = uiState.familyMembersState,
                    canManage = canManageImportantPeople,
                    onRetry = onRetry,
                    onAddPerson = { activeView = MemoryHubView.PersonEditor(null) },
                    onSelectPerson = { person -> activeView = MemoryHubView.PersonDetail(person.resolvedId) }
                )
            } else {
                // Add Memory primary action
                if (canAddMemories) {
                    item {
                        PrimaryActionButton(
                            text = "Add a New Memory",
                            leadingIcon = Icons.Rounded.Add,
                            onClick = { activeView = MemoryHubView.MemoryEditor(null) },
                            modifier = Modifier.testTag("add_memory_button")
                        )
                    }
                }

                // Search & Chronological Sort Controls
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it.take(80) },
                            label = { Text("Search memories by title, story, or place") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("memory_search_input")
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Categories",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = { newestFirst = !newestFirst },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .testTag("memory_sort_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapVert,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (newestFirst) "Newest First" else "Oldest First")
                            }
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = { selectedCategoryName = null },
                                    label = { Text("All") },
                                    modifier = Modifier.testTag("category_chip_all")
                                )
                            }
                            items(MemoryCategory.entries) { category ->
                                FilterChip(
                                    selected = selectedCategory == category,
                                    onClick = {
                                        selectedCategoryName = if (selectedCategory == category) null else category.value
                                    },
                                    label = { Text(category.displayLabel) },
                                    modifier = Modifier.testTag("category_chip_${category.value.lowercase()}")
                                )
                            }
                        }
                    }
                }

                // Memories Stream States
                when (val state = uiState.memoriesState) {
                    CollectionLoadState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }

                    is CollectionLoadState.Error -> {
                        item {
                            HealthcareCard(
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                SecondaryOutlinedButton(
                                    text = "Retry Sync",
                                    leadingIcon = Icons.Rounded.Refresh,
                                    onClick = onRetry
                                )
                            }
                        }
                    }

                    is CollectionLoadState.Success -> {
                        val queryLower = searchQuery.trim().lowercase()
                        val filtered = state.items.filter { item ->
                            val matchesCat = selectedCategory == null || item.parsedCategory == selectedCategory
                            val matchesQuery = queryLower.isBlank() ||
                                item.title.lowercase().contains(queryLower) ||
                                item.description.lowercase().contains(queryLower) ||
                                item.location.lowercase().contains(queryLower)
                            matchesCat && matchesQuery
                        }.let { list ->
                            if (newestFirst) {
                                list.sortedByDescending { it.memoryDate?.seconds ?: it.createdAt?.seconds ?: 0L }
                            } else {
                                list.sortedBy { it.memoryDate?.seconds ?: it.createdAt?.seconds ?: 0L }
                            }
                        }

                        if (state.items.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.PhotoLibrary,
                                    title = "No Memories Saved Yet",
                                    message = "Tap \"Add a New Memory\" above to preserve a meaningful story, date, place, and family photograph."
                                )
                            }
                        } else if (filtered.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Rounded.Search,
                                    title = "No Matching Memories",
                                    message = "Try clearing your search text or selecting \"All\" categories."
                                )
                            }
                        } else {
                            items(filtered, key = { it.resolvedId }) { memory ->
                                MemoryBookCard(
                                    memory = memory,
                                    onClick = { activeView = MemoryHubView.MemoryDetail(memory.resolvedId) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryBookCard(
    memory: MemoryItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("memory_card_${memory.resolvedId}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val coverUrl = memory.imageUrls.firstOrNull()
            if (!coverUrl.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = memory.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (memory.imageUrls.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "${memory.imageUrls.size} photos",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        label = memory.parsedCategory.displayLabel,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = ValidationUtils.formatDateLong(memory.memoryDate),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Text(
                    text = memory.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = memory.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (memory.location.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = memory.location,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        text = "Added by ${memory.createdByName.ifBlank { "Family" }}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MemoryDetailScreen(
    memory: MemoryItem,
    canEdit: Boolean,
    canDelete: Boolean,
    isSaving: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    BackHandler { onBack() }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete This Memory?") },
            text = {
                Text(
                    "\"${memory.title}\" and any uploaded photographs will be permanently removed from the Memory Book. This cannot be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete()
                    },
                    modifier = Modifier.testTag("confirm_delete_memory_button")
                ) {
                    Text("Delete Permanently", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("memory_detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Memory Book"
                    )
                }
                Text(
                    text = "Memory Details",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            if (memory.imageUrls.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(memory.imageUrls) { url ->
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            AsyncImage(
                                model = url,
                                contentDescription = memory.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(300.dp)
                                    .height(240.dp)
                            )
                        }
                    }
                }
            }

            HealthcareCard {
                StatusPill(
                    label = memory.parsedCategory.displayLabel,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = memory.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("memory_detail_title")
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Memory Date: ${ValidationUtils.formatDateLong(memory.memoryDate)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (memory.location.isNotBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = memory.location,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = memory.description,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            HealthcareCard {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Memory Record Details",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = "Created by: ${memory.createdByName.ifBlank { "Family Member" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Created on: ${ValidationUtils.formatDateLong(memory.createdAt)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (memory.updatedByName.isNotBlank()) {
                    Text(
                        text = "Last updated by: ${memory.updatedByName}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (canEdit) {
                PrimaryActionButton(
                    text = "Edit Memory",
                    leadingIcon = Icons.Rounded.Edit,
                    enabled = !isSaving,
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_memory_button")
                )
            } else {
                HealthcareCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "View-only edit mode. The patient controls whether caregivers can edit existing memories from Family Connections.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            if (canDelete) {
                SecondaryOutlinedButton(
                    text = "Delete Memory",
                    leadingIcon = Icons.Rounded.Delete,
                    contentColor = MaterialTheme.colorScheme.error,
                    enabled = !isSaving,
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.testTag("delete_memory_button")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemoryEditorScreen(
    existingMemory: MemoryItem?,
    isSaving: Boolean,
    uploadProgress: Float?,
    onBack: () -> Unit,
    onSave: (
        title: String,
        description: String,
        memoryDateMillis: Long,
        location: String,
        category: MemoryCategory,
        keptRemotePhotos: List<UploadedPhoto>,
        newLocalPhotoUris: List<Uri>
    ) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler { if (!isSaving) onBack() }

    val context = LocalContext.current
    val photoImportScope = rememberCoroutineScope()
    var isPreparingPhotos by remember { mutableStateOf(false) }

    val initialPhotos = remember(existingMemory) {
        if (existingMemory == null) {
            emptyList()
        } else {
            existingMemory.imageUrls.mapIndexed { idx, url ->
                UploadedPhoto(
                    downloadUrl = url,
                    storagePath = existingMemory.storagePaths.getOrElse(idx) { "" }
                )
            }
        }
    }

    var title by rememberSaveable(existingMemory?.resolvedId) { mutableStateOf(existingMemory?.title.orEmpty()) }
    var description by rememberSaveable(existingMemory?.resolvedId) { mutableStateOf(existingMemory?.description.orEmpty()) }
    var location by rememberSaveable(existingMemory?.resolvedId) { mutableStateOf(existingMemory?.location.orEmpty()) }
    var selectedCategory by rememberSaveable(existingMemory?.resolvedId) {
        mutableStateOf(existingMemory?.parsedCategory ?: MemoryCategory.FAMILY)
    }
    var memoryDateMillis by rememberSaveable(existingMemory?.resolvedId) {
        mutableLongStateOf(existingMemory?.memoryDate?.toDate()?.time ?: System.currentTimeMillis())
    }
    var keptRemotePhotos by remember(existingMemory?.resolvedId) { mutableStateOf(initialPhotos) }
    var newLocalUris by remember(existingMemory?.resolvedId) { mutableStateOf<List<Uri>>(emptyList()) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }

    val totalPhotoCount = keptRemotePhotos.size + newLocalUris.size
    val remainingPhotoSlots = (5 - totalPhotoCount).coerceAtLeast(0)

    // Copy provider-backed selections into app-private storage immediately so the
    // later Firebase upload does not depend on a temporary gallery/document URI grant.
    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            val allowed = (5 - keptRemotePhotos.size - newLocalUris.size).coerceAtLeast(0)
            if (allowed == 0) {
                onShowMessage("Maximum 5 photographs per memory reached.")
            } else {
                val added = uris.take(allowed)
                isPreparingPhotos = true
                photoImportScope.launch {
                    val results = withContext(Dispatchers.IO) {
                        added.map { uri ->
                            runCatching { copyPhotoToAppCache(context, uri) }
                        }
                    }
                    val copiedUris = results.mapNotNull { it.getOrNull() }
                    val failures = results.mapNotNull { it.exceptionOrNull() }
                    newLocalUris = newLocalUris + copiedUris
                    isPreparingPhotos = false

                    if (failures.isNotEmpty()) {
                        android.util.Log.e(
                            "MemoryBridgePhotos",
                            "Could not copy selected photo into app cache",
                            failures.first()
                        )
                        val detail = failures.first().localizedMessage
                            ?.takeIf { it.isNotBlank() }
                            ?: failures.first()::class.java.simpleName
                        onShowMessage("Could not read selected photo: $detail")
                    }
                    if (uris.size > allowed) {
                        onShowMessage("Added $allowed photo(s). Maximum 5 photos per memory.")
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = memoryDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { memoryDateMillis = it }
                        showDatePicker = false
                    }
                ) {
                    Text("Select Date")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { if (!isSaving) onBack() },
                    modifier = Modifier.testTag("memory_editor_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Cancel editing"
                    )
                }
                Text(
                    text = if (existingMemory == null) "Add New Memory" else "Edit Memory",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            HealthcareCard {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it.take(120)
                        validationError = null
                    },
                    label = { Text("Memory Title") },
                    placeholder = { Text("e.g. Summer picnic at the lake") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_title_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it.take(3000)
                        validationError = null
                    },
                    label = { Text("Memory Story & Details") },
                    placeholder = { Text("Write who was there, what happened, and why it was special...") },
                    minLines = 4,
                    maxLines = 8,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_description_input")
                )

                // Memory Date Selector
                SecondaryOutlinedButton(
                    text = "Memory Date: ${ValidationUtils.formatDateMillis(memoryDateMillis)}",
                    leadingIcon = Icons.Rounded.CalendarMonth,
                    enabled = !isSaving,
                    onClick = { showDatePicker = true },
                    modifier = Modifier.testTag("memory_date_picker_button")
                )

                OutlinedTextField(
                    value = location,
                    onValueChange = {
                        location = it.take(160)
                        validationError = null
                    },
                    label = { Text("Location (Optional)") },
                    placeholder = { Text("e.g. Family Home, Chicago") },
                    leadingIcon = { Icon(imageVector = Icons.Rounded.LocationOn, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("memory_location_input")
                )

                Text(
                    text = "Category",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MemoryCategory.entries) { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(category.displayLabel) },
                            modifier = Modifier.testTag("editor_category_${category.value.lowercase()}")
                        )
                    }
                }
            }

            // Photographs Upload & Preview Card
            HealthcareCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Photographs (Optional) ($totalPhotoCount / 5)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Text(
                    text = "Adding photos is optional. You can save this memory without a photo. Selected photos will be uploaded when Firebase Storage is available.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (keptRemotePhotos.isNotEmpty() || newLocalUris.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(keptRemotePhotos, key = { it.downloadUrl }) { photo ->
                            PhotoPreviewTile(
                                model = photo.downloadUrl,
                                badge = "Saved",
                                enabled = !isSaving,
                                onRemove = { keptRemotePhotos = keptRemotePhotos - photo }
                            )
                        }
                        items(newLocalUris, key = { it.toString() }) { uri ->
                            PhotoPreviewTile(
                                model = uri,
                                badge = "Ready",
                                enabled = !isSaving,
                                onRemove = {
                                    uri.path?.let { File(it).delete() }
                                    newLocalUris = newLocalUris - uri
                                }
                            )
                        }
                    }
                }

                if (remainingPhotoSlots > 0) {
                    SecondaryOutlinedButton(
                        text = "Select Photographs from Gallery",
                        leadingIcon = Icons.Rounded.AddPhotoAlternate,
                        enabled = !isSaving && !isPreparingPhotos,
                        onClick = {
                            multiPhotoPicker.launch(arrayOf("image/*"))
                        },
                        modifier = Modifier.testTag("pick_memory_photos_button")
                    )
                }

                if (isPreparingPhotos) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp))
                        Text(
                            text = "Preparing selected photographs...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (uploadProgress != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Uploading photographs (${(uploadProgress * 100).toInt()}%)...",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        LinearProgressIndicator(
                            progress = { uploadProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }

            if (validationError != null) {
                HealthcareCard(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                ) {
                    Text(
                        text = validationError ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.testTag("memory_validation_error")
                    )
                }
            }

            PrimaryActionButton(
                text = if (existingMemory == null) "Save Memory" else "Save Changes",
                leadingIcon = Icons.Rounded.Save,
                isLoading = isSaving || isPreparingPhotos,
                onClick = {
                    val titleCheck = ValidationUtils.validateMemoryTitle(title)
                    val descCheck = ValidationUtils.validateMemoryDescription(description)
                    val locCheck = ValidationUtils.validateLocation(location)
                    when {
                        titleCheck is ValidationResult.Invalid -> validationError = titleCheck.message
                        descCheck is ValidationResult.Invalid -> validationError = descCheck.message
                        locCheck is ValidationResult.Invalid -> validationError = locCheck.message
                        else -> {
                            validationError = null
                            onSave(
                                title.trim(),
                                description.trim(),
                                memoryDateMillis,
                                location.trim(),
                                selectedCategory,
                                keptRemotePhotos,
                                newLocalUris
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("save_memory_button")
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PhotoPreviewTile(
    model: Any,
    badge: String,
    enabled: Boolean,
    onRemove: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(120.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        AsyncImage(
            model = model,
            contentDescription = "Selected memory photo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp)
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        if (enabled) {
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(48.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Remove photo",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

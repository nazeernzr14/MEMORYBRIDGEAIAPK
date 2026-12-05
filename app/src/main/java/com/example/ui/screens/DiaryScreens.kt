package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.DiaryEntry
import com.example.data.model.EntryPrivacy
import com.example.notifications.DailyLifeScheduleCalculator
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils
import java.util.Calendar

private enum class DiaryDateFilter(val label: String) {
    ALL("All Dates"),
    TODAY("Today"),
    LAST_7_DAYS("Last 7 Days"),
    THIS_MONTH("This Month")
}

// =============================================================================
// Screen 1: Personal Diary List
// =============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalDiaryListScreen(
    entries: List<DiaryEntry>,
    isPatientOwner: Boolean,
    patientName: String,
    onAddEntry: () -> Unit,
    onSelectEntry: (DiaryEntry) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var dateFilter by remember { mutableStateOf(DiaryDateFilter.ALL) }
    var privacyFilter by remember { mutableStateOf<EntryPrivacy?>(null) }

    val nowMillis = remember { System.currentTimeMillis() }
    val filteredEntries = remember(entries, searchQuery, dateFilter, privacyFilter) {
        val q = searchQuery.trim().lowercase()
        val calNow = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val thisYear = calNow.get(Calendar.YEAR)
        val thisMonth = calNow.get(Calendar.MONTH)
        val sevenDaysAgo = nowMillis - 7L * 24 * 60 * 60 * 1000L

        entries.filter { entry ->
            val matchesQuery = q.isEmpty() ||
                entry.title.lowercase().contains(q) ||
                entry.content.lowercase().contains(q)
            val matchesPrivacy = !isPatientOwner || privacyFilter == null || entry.parsedPrivacy == privacyFilter
            val entryMillis = entry.entryDate?.toDate()?.time ?: entry.createdAt?.toDate()?.time ?: nowMillis
            val matchesDate = when (dateFilter) {
                DiaryDateFilter.ALL -> true
                DiaryDateFilter.TODAY -> DailyLifeScheduleCalculator.isSameDay(entryMillis, nowMillis)
                DiaryDateFilter.LAST_7_DAYS -> entryMillis >= sevenDaysAgo
                DiaryDateFilter.THIS_MONTH -> {
                    val c = Calendar.getInstance().apply { timeInMillis = entryMillis }
                    c.get(Calendar.YEAR) == thisYear && c.get(Calendar.MONTH) == thisMonth
                }
            }
            matchesQuery && matchesPrivacy && matchesDate
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        HealthcareCard(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (isPatientOwner) Icons.Rounded.Lock else Icons.Rounded.People,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPatientOwner) "Your Private Personal Diary" else "Shared Diary Entries",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isPatientOwner) {
                            "Entries are Private by default. You choose if and when to share any entry with connected caregivers."
                        } else {
                            "Only diary entries explicitly shared by $patientName appear here. Private entries are never visible to caregivers."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (isPatientOwner) {
                PrimaryActionButton(
                    text = "Write New Diary Entry",
                    onClick = onAddEntry,
                    leadingIcon = Icons.Rounded.Add,
                    modifier = Modifier.testTag("add_diary_entry_button")
                )
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Search diary entries") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("diary_search_input")
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            DiaryDateFilter.entries.forEach { option ->
                FilterChip(
                    selected = dateFilter == option,
                    onClick = { dateFilter = option },
                    label = { Text(option.label) }
                )
            }
        }

        if (isPatientOwner) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = privacyFilter == null,
                    onClick = { privacyFilter = null },
                    label = { Text("All Privacy") }
                )
                FilterChip(
                    selected = privacyFilter == EntryPrivacy.PRIVATE,
                    onClick = { privacyFilter = EntryPrivacy.PRIVATE },
                    label = { Text("Private Only") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = privacyFilter == EntryPrivacy.SHARED_WITH_CAREGIVER,
                    onClick = { privacyFilter = EntryPrivacy.SHARED_WITH_CAREGIVER },
                    label = { Text("Shared") },
                    leadingIcon = { Icon(Icons.Rounded.People, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }

        if (filteredEntries.isEmpty()) {
            HealthcareCard {
                Icon(
                    imageVector = Icons.Rounded.Book,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = if (entries.isEmpty()) {
                        if (isPatientOwner) "No diary entries yet" else "No shared diary entries yet"
                    } else {
                        "No entries match your filter"
                    },
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (isPatientOwner) {
                        "Record peaceful moments, personal reflections, or daily thoughts in your private space."
                    } else {
                        "When $patientName chooses to share a diary entry with caregivers, it will appear here."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            filteredEntries.forEach { entry ->
                DiaryEntryCard(
                    entry = entry,
                    onClick = { onSelectEntry(entry) }
                )
            }
        }
    }
}

@Composable
private fun DiaryEntryCard(
    entry: DiaryEntry,
    onClick: () -> Unit
) {
    val isShared = entry.parsedPrivacy == EntryPrivacy.SHARED_WITH_CAREGIVER
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("diary_card_${entry.resolvedId}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (entry.imageUrls.isNotEmpty()) {
                AsyncImage(
                    model = entry.imageUrls.first(),
                    contentDescription = "Diary photo for ${entry.title}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ValidationUtils.formatDateLong(entry.entryDate ?: entry.createdAt),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                StatusPill(
                    label = if (isShared) "Shared" else "Private",
                    containerColor = if (isShared) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (isShared) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    icon = if (isShared) Icons.Rounded.People else Icons.Rounded.Lock
                )
            }
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = entry.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// =============================================================================
// Screen 2: Add / Edit Diary Entry
// =============================================================================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditDiaryEntryScreen(
    existing: DiaryEntry?,
    isSubmitting: Boolean,
    uploadProgress: Float?,
    onBack: () -> Unit,
    onSave: (
        title: String,
        content: String,
        entryDateMillis: Long,
        privacy: EntryPrivacy,
        keptPhotoUrls: List<String>,
        keptStoragePaths: List<String>,
        removedStoragePaths: List<String>,
        newPhotoUris: List<Uri>
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    var title by remember(existing?.resolvedId) { mutableStateOf(existing?.title.orEmpty()) }
    var content by remember(existing?.resolvedId) { mutableStateOf(existing?.content.orEmpty()) }
    var entryDateMillis by remember(existing?.resolvedId) {
        mutableLongStateOf(existing?.entryDate?.toDate()?.time ?: System.currentTimeMillis())
    }
    var privacy by remember(existing?.resolvedId) {
        mutableStateOf(existing?.parsedPrivacy ?: EntryPrivacy.PRIVATE)
    }
    var existingPairs by remember(existing?.resolvedId) {
        mutableStateOf(
            existing?.imageUrls.orEmpty().zip(existing?.storagePaths.orEmpty())
        )
    }
    var removedStoragePaths by remember(existing?.resolvedId) { mutableStateOf(emptyList<String>()) }
    var newPhotoUris by remember(existing?.resolvedId) { mutableStateOf(emptyList<Uri>()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val totalPhotoCount = existingPairs.size + newPhotoUris.size
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && totalPhotoCount < 4) {
            newPhotoUris = newPhotoUris + uri
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = entryDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { entryDateMillis = it }
                        showDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("diary_form_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to diary")
            }
            Text(
                text = if (existing == null) "New Diary Entry" else "Edit Diary Entry",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        HealthcareCard {
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it
                    validationError = null
                },
                label = { Text("Entry Title") },
                placeholder = { Text("e.g., Peaceful morning in the garden") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diary_title_input")
            )

            OutlinedTextField(
                value = content,
                onValueChange = {
                    content = it
                    validationError = null
                },
                label = { Text("Your Thoughts & Experiences") },
                placeholder = { Text("Write freely about your day, feelings, or favorite moments...") },
                minLines = 5,
                maxLines = 12,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diary_content_input")
            )

            SecondaryOutlinedButton(
                text = "Date: ${ValidationUtils.formatDateMillis(entryDateMillis)}",
                onClick = { showDatePicker = true },
                leadingIcon = Icons.Rounded.CalendarMonth,
                modifier = Modifier.testTag("diary_date_picker_button")
            )
        }

        // Privacy Selector Card
        HealthcareCard {
            Text(
                text = "Privacy Setting",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Private entries are strictly locked to your account and can never be seen or changed by caregivers.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PrivacyChoiceRow(
                selected = privacy == EntryPrivacy.PRIVATE,
                icon = Icons.Rounded.Lock,
                title = "Private (Only Me)",
                subtitle = "Hidden from all caregivers and family members.",
                onClick = { privacy = EntryPrivacy.PRIVATE },
                modifier = Modifier.testTag("diary_privacy_private")
            )
            PrivacyChoiceRow(
                selected = privacy == EntryPrivacy.SHARED_WITH_CAREGIVER,
                icon = Icons.Rounded.People,
                title = "Shared with Caregiver",
                subtitle = "Connected caregivers can read this entry. You can revoke anytime.",
                onClick = { privacy = EntryPrivacy.SHARED_WITH_CAREGIVER },
                modifier = Modifier.testTag("diary_privacy_shared")
            )
        }

        // Optional Photos Card
        HealthcareCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Photographs (Optional)",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = "$totalPhotoCount / 4",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (existingPairs.isNotEmpty() || newPhotoUris.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(existingPairs) { pair ->
                        Box(modifier = Modifier.size(96.dp)) {
                            AsyncImage(
                                model = pair.first,
                                contentDescription = "Attached diary photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            IconButton(
                                onClick = {
                                    existingPairs = existingPairs - pair
                                    removedStoragePaths = removedStoragePaths + pair.second
                                },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(32.dp)
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove photo", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                    items(newPhotoUris) { uri ->
                        Box(modifier = Modifier.size(96.dp)) {
                            AsyncImage(
                                model = uri,
                                contentDescription = "New diary photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                            IconButton(
                                onClick = { newPhotoUris = newPhotoUris - uri },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(32.dp)
                                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f), CircleShape)
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Remove photo", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
            SecondaryOutlinedButton(
                text = if (totalPhotoCount < 4) "Add Photograph" else "Maximum 4 Photos Added",
                enabled = totalPhotoCount < 4 && !isSubmitting,
                onClick = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                leadingIcon = Icons.Rounded.AddPhotoAlternate,
                modifier = Modifier.testTag("diary_add_photo_button")
            )
            if (uploadProgress != null) {
                LinearProgressIndicator(
                    progress = { uploadProgress },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (validationError != null) {
            Text(
                text = validationError.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        PrimaryActionButton(
            text = if (existing == null) "Save Diary Entry" else "Save Changes",
            isLoading = isSubmitting,
            onClick = {
                val tRes = ValidationUtils.validateDiaryTitle(title)
                val cRes = ValidationUtils.validateDiaryContent(content)
                when {
                    tRes is ValidationResult.Invalid -> validationError = tRes.message
                    cRes is ValidationResult.Invalid -> validationError = cRes.message
                    else -> {
                        validationError = null
                        onSave(
                            title,
                            content,
                            entryDateMillis,
                            privacy,
                            existingPairs.map { it.first },
                            existingPairs.map { it.second },
                            removedStoragePaths,
                            newPhotoUris
                        )
                    }
                }
            },
            modifier = Modifier.testTag("save_diary_entry_button")
        )
    }
}

@Composable
internal fun PrivacyChoiceRow(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// =============================================================================
// Screen 3: Diary Entry Details
// =============================================================================

@Composable
fun DiaryDetailsScreen(
    entry: DiaryEntry,
    isPatientOwner: Boolean,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onTogglePrivacy: (EntryPrivacy) -> Unit,
    onDelete: () -> Unit
) {
    BackHandler(onBack = onBack)

    var showDeleteConfirm by remember { mutableStateOf(false) }
    val isShared = entry.parsedPrivacy == EntryPrivacy.SHARED_WITH_CAREGIVER

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Diary Entry?") },
            text = { Text("Are you sure you want to permanently delete \"${entry.title}\"? This cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("diary_details_back_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to diary")
            }
            Text(
                text = "Diary Entry",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        HealthcareCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ValidationUtils.formatDateLong(entry.entryDate ?: entry.createdAt),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                StatusPill(
                    label = if (isShared) "Shared with Caregiver" else "Private (Only Me)",
                    containerColor = if (isShared) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                    contentColor = if (isShared) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    },
                    icon = if (isShared) Icons.Rounded.People else Icons.Rounded.Lock
                )
            }

            Text(
                text = entry.title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (entry.imageUrls.isNotEmpty()) {
                entry.imageUrls.forEachIndexed { idx, url ->
                    AsyncImage(
                        model = url,
                        contentDescription = "Diary photo ${idx + 1}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                }
            }

            Text(
                text = entry.content,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (isPatientOwner) {
            HealthcareCard {
                Text(
                    text = "Sharing & Privacy Control",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (isShared) {
                        "Your connected caregivers can currently read this diary entry. You can revoke sharing anytime."
                    } else {
                        "This diary entry is strictly private. No caregiver can see it unless you share it."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SecondaryOutlinedButton(
                    text = if (isShared) "Revoke Sharing (Make Private)" else "Share with Connected Caregivers",
                    enabled = !isSubmitting,
                    leadingIcon = if (isShared) Icons.Rounded.VisibilityOff else Icons.Rounded.People,
                    onClick = {
                        val next = if (isShared) EntryPrivacy.PRIVATE else EntryPrivacy.SHARED_WITH_CAREGIVER
                        onTogglePrivacy(next)
                    },
                    modifier = Modifier.testTag("toggle_diary_privacy_button")
                )
            }

            PrimaryActionButton(
                text = "Edit Entry",
                onClick = onEdit,
                enabled = !isSubmitting,
                leadingIcon = Icons.Rounded.Edit,
                modifier = Modifier.testTag("edit_diary_entry_button")
            )

            SecondaryOutlinedButton(
                text = "Delete Entry",
                onClick = { showDeleteConfirm = true },
                enabled = !isSubmitting,
                leadingIcon = Icons.Rounded.Delete,
                contentColor = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("delete_diary_entry_button")
            )
        }
    }
}

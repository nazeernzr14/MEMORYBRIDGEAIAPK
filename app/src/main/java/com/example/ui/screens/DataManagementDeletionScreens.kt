package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CaregiverConnection
import com.example.data.model.DataDeletionRequest
import com.example.data.model.DataExportBundle
import com.example.data.model.DataExportRequest
import com.example.data.model.DeletionExecutionResult
import com.example.data.model.DiaryEntry
import com.example.data.model.MemoryItem
import com.example.data.model.PersonalDataInventory
import com.example.data.model.Stage8Validation
import com.example.data.model.UploadedPhotoRecord
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton
import com.example.utils.LocalActivityContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ============================================================================
// SCREEN 9: DATA MANAGEMENT SCREEN
// ============================================================================

@Composable
fun DataManagementScreen(
    profile: UserProfile,
    inventory: PersonalDataInventory,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onOpenExport: () -> Unit,
    onOpenSelectiveDelete: () -> Unit,
    onOpenDeleteAccount: () -> Unit,
    onBack: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stage8_data_management_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Stage8SubScreenHeader(
                    title = stringResource(R.string.screen_data_management),
                    subtitle = stringResource(R.string.data_inventory_title),
                    onBack = onBack
                )
            }

            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Account Data Overview",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(onClick = onRefresh, enabled = !isLoading) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh inventory")
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Refresh")
                        }
                    }

                    if (isLoading) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Loading your stored records…")
                        }
                    } else {
                        if (profile.parsedRole == UserRole.PATIENT) {
                            InventoryCountRow("Memories", inventory.memories.size)
                            InventoryCountRow("Personal Diary Entries", inventory.diaryEntries.size)
                            InventoryCountRow("Important People", inventory.familyMembers.size)
                            InventoryCountRow("Medicines & Dose History", inventory.medicines.size + inventory.medicineLogs.size)
                            InventoryCountRow("Daily Routines & Logs", inventory.routines.size + inventory.routineLogs.size)
                            InventoryCountRow("Mood History", inventory.moodRecords.size)
                            InventoryCountRow("Calendar Events", inventory.events.size)
                            InventoryCountRow("Brain Game Sessions", inventory.gameSessions.size)
                            InventoryCountRow("Emergency Contacts & Safe Places", inventory.emergencyContacts.size + inventory.safePlaces.size)
                        } else {
                            Text(
                                text = "Caregiver accounts store your profile, settings, and caregiver connection records. Patient medical and personal records remain owned by each Patient.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        InventoryCountRow("Uploaded Photographs", inventory.uploadedPhotos.size)
                    }
                }
            }

            item {
                Stage8NavigationTile(
                    icon = Icons.Rounded.Download,
                    title = stringResource(R.string.data_export_button),
                    subtitle = stringResource(R.string.data_export_desc),
                    testTag = "open_export_data_button",
                    onClick = onOpenExport
                )
            }

            if (profile.parsedRole == UserRole.PATIENT || inventory.uploadedPhotos.isNotEmpty()) {
                item {
                    Stage8NavigationTile(
                        icon = Icons.Rounded.DeleteSweep,
                        title = stringResource(R.string.data_delete_selective_title),
                        subtitle = "Delete selected diary entries, memories, photos, or categories without closing your account",
                        testTag = "open_delete_personal_data_button",
                        onClick = onOpenSelectiveDelete
                    )
                }
            }

            item {
                Stage8NavigationTile(
                    icon = Icons.Rounded.DeleteForever,
                    title = stringResource(R.string.data_delete_account_title),
                    subtitle = "Permanently remove your account, personal records, photographs, and connections",
                    testTag = "open_delete_account_button",
                    isDestructive = true,
                    onClick = onOpenDeleteAccount
                )
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.data_retention_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun InventoryCountRow(label: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

// ============================================================================
// SCREEN 10: EXPORT MY DATA SCREEN (Strictly Owner-Only JSON + Zero-Permission SAF)
// ============================================================================

@Composable
fun ExportMyDataScreen(
    profile: UserProfile,
    latestBundle: DataExportBundle?,
    exportHistory: List<DataExportRequest>,
    isBusy: Boolean,
    onGenerateExport: () -> Unit,
    onSaveToUri: (Uri) -> Unit,
    onBack: () -> Unit
) {
    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onSaveToUri(uri)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stage8_export_data_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Stage8SubScreenHeader(
                    title = stringResource(R.string.screen_export_data),
                    subtitle = stringResource(R.string.data_export_desc),
                    onBack = onBack
                )
            }

            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Account: ${profile.fullName} (${profile.email})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Format: Readable UTF-8 JSON • Scoped strictly to your own UID (${profile.uid.take(8)}…)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    PrimaryActionButton(
                        text = stringResource(R.string.data_export_generate),
                        onClick = onGenerateExport,
                        leadingIcon = Icons.Rounded.Download,
                        enabled = !isBusy,
                        isLoading = isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("generate_json_export_button")
                    )

                    if (latestBundle != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "Export Ready: ${latestBundle.fileName}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = latestBundle.recordSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = { createDocumentLauncher.launch(latestBundle.fileName) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_json_export_file_button")
                        ) {
                            Icon(Icons.Rounded.SaveAlt, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.data_export_save_file))
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = latestBundle.jsonContent.take(900) +
                                    if (latestBundle.jsonContent.length > 900) "\n… (truncated preview)" else "",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }
            }

            if (exportHistory.isNotEmpty()) {
                item {
                    HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Recent Export Requests",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        exportHistory.take(5).forEach { req ->
                            val dateStr = remember(req.requestedAt) {
                                SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
                                    .format(Date(req.requestedAt))
                            }
                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                Text(
                                    text = "${req.status} • $dateStr",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = req.recordSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// SCREEN 11: DELETE PERSONAL DATA SCREEN (5 Granular Selective Options)
// ============================================================================

@Composable
fun DeletePersonalDataScreen(
    profile: UserProfile,
    inventory: PersonalDataInventory,
    deletionHistory: List<DataDeletionRequest>,
    isBusy: Boolean,
    onDeleteDiary: (List<DiaryEntry>) -> Unit,
    onDeleteMemories: (List<MemoryItem>) -> Unit,
    onDeletePhotos: (List<UploadedPhotoRecord>) -> Unit,
    onDeleteCategories: (Boolean, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onDeleteAllPersonalData: () -> Unit,
    onOpenDeleteAccount: () -> Unit,
    onBack: () -> Unit
) {
    var selectedDiaryIds by remember { mutableStateOf(setOf<String>()) }
    var selectedMemoryIds by remember { mutableStateOf(setOf<String>()) }
    var selectedPhotoIds by remember { mutableStateOf(setOf<String>()) }

    var delMedicines by remember { mutableStateOf(false) }
    var delRoutines by remember { mutableStateOf(false) }
    var delMoods by remember { mutableStateOf(false) }
    var delEvents by remember { mutableStateOf(false) }
    var delGames by remember { mutableStateOf(false) }
    var delSafePlaces by remember { mutableStateOf(false) }

    var pendingConfirmTitle by remember { mutableStateOf<String?>(null) }
    var pendingConfirmBody by remember { mutableStateOf("") }
    var pendingConfirmAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    if (pendingConfirmTitle != null) {
        AlertDialog(
            onDismissRequest = { pendingConfirmTitle = null },
            icon = {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            title = { Text(pendingConfirmTitle.orEmpty()) },
            text = { Text(pendingConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        val action = pendingConfirmAction
                        pendingConfirmTitle = null
                        action?.invoke()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_selective_delete_dialog_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirmTitle = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stage8_delete_personal_data_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Stage8SubScreenHeader(
                    title = stringResource(R.string.screen_delete_data),
                    subtitle = "Choose specific items to permanently remove while keeping your account active.",
                    onBack = onBack
                )
            }

            // 1. Delete Selected Diary Entries
            if (profile.parsedRole == UserRole.PATIENT) {
                item {
                    HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "1. Delete Selected Diary Entries (${inventory.diaryEntries.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (inventory.diaryEntries.isEmpty()) {
                            Text("No diary entries stored.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            inventory.diaryEntries.take(15).forEach { entry ->
                                val checked = entry.resolvedId in selectedDiaryIds
                                SelectableRow(
                                    label = entry.title.ifBlank { "Untitled Diary" },
                                    sublabel = entry.parsedPrivacy.displayLabel,
                                    checked = checked,
                                    onToggle = {
                                        selectedDiaryIds = if (checked) selectedDiaryIds - entry.resolvedId
                                        else selectedDiaryIds + entry.resolvedId
                                    }
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val chosen = inventory.diaryEntries.filter { it.resolvedId in selectedDiaryIds }
                                    pendingConfirmTitle = "Delete ${chosen.size} Diary Entries?"
                                    pendingConfirmBody = "Selected diary entries and their attached photos will be permanently deleted."
                                    pendingConfirmAction = {
                                        selectedDiaryIds = emptySet()
                                        onDeleteDiary(chosen)
                                    }
                                },
                                enabled = !isBusy && selectedDiaryIds.isNotEmpty(),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("delete_selected_diary_button")
                            ) {
                                Text("Delete Selected Diary Entries (${selectedDiaryIds.size})")
                            }
                        }
                    }
                }

                // 2. Delete Selected Memories
                item {
                    HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "2. Delete Selected Memories (${inventory.memories.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (inventory.memories.isEmpty()) {
                            Text("No memories stored.", style = MaterialTheme.typography.bodySmall)
                        } else {
                            inventory.memories.take(15).forEach { mem ->
                                val checked = mem.resolvedId in selectedMemoryIds
                                SelectableRow(
                                    label = mem.title.ifBlank { "Memory" },
                                    sublabel = "${mem.parsedCategory.displayLabel} • ${mem.imageUrls.size} photo(s)",
                                    checked = checked,
                                    onToggle = {
                                        selectedMemoryIds = if (checked) selectedMemoryIds - mem.resolvedId
                                        else selectedMemoryIds + mem.resolvedId
                                    }
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val chosen = inventory.memories.filter { it.resolvedId in selectedMemoryIds }
                                    pendingConfirmTitle = "Delete ${chosen.size} Memories?"
                                    pendingConfirmBody = "Selected memories and their uploaded photographs will be permanently deleted."
                                    pendingConfirmAction = {
                                        selectedMemoryIds = emptySet()
                                        onDeleteMemories(chosen)
                                    }
                                },
                                enabled = !isBusy && selectedMemoryIds.isNotEmpty(),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("delete_selected_memories_button")
                            ) {
                                Text("Delete Selected Memories (${selectedMemoryIds.size})")
                            }
                        }
                    }
                }
            }

            // 3. Delete Selected Uploaded Photographs
            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "3. Delete Selected Photographs (${inventory.uploadedPhotos.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (inventory.uploadedPhotos.isEmpty()) {
                        Text("No uploaded photographs stored.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        inventory.uploadedPhotos.take(15).forEach { photo ->
                            val checked = photo.id in selectedPhotoIds
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        selectedPhotoIds = if (checked) selectedPhotoIds - photo.id
                                        else selectedPhotoIds + photo.id
                                    }
                                )
                                AsyncImage(
                                    model = photo.imageUrl,
                                    contentDescription = photo.parentTitle,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(photo.parentTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(photo.sourceCategory.displayLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val chosen = inventory.uploadedPhotos.filter { it.id in selectedPhotoIds }
                                pendingConfirmTitle = "Delete ${chosen.size} Photographs?"
                                pendingConfirmBody = "Selected photos will be removed from Firebase Storage and unlinked from their records."
                                pendingConfirmAction = {
                                    selectedPhotoIds = emptySet()
                                    onDeletePhotos(chosen)
                                }
                            },
                            enabled = !isBusy && selectedPhotoIds.isNotEmpty(),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("delete_selected_photos_button")
                        ) {
                            Text("Delete Selected Photographs (${selectedPhotoIds.size})")
                        }
                    }
                }
            }

            // 4. Delete Selected Personal Record Categories
            if (profile.parsedRole == UserRole.PATIENT) {
                item {
                    HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "4. Delete Selected Personal Record Categories",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        SelectableRow("Medicines & Medicine Logs", "${inventory.medicines.size + inventory.medicineLogs.size} items", delMedicines) { delMedicines = it }
                        SelectableRow("Daily Routines & Completion Logs", "${inventory.routines.size + inventory.routineLogs.size} items", delRoutines) { delRoutines = it }
                        SelectableRow("Mood History", "${inventory.moodRecords.size} items", delMoods) { delMoods = it }
                        SelectableRow("Calendar Events", "${inventory.events.size} items", delEvents) { delEvents = it }
                        SelectableRow("Brain Game Sessions", "${inventory.gameSessions.size} items", delGames) { delGames = it }
                        SelectableRow("Saved Safe Places", "${inventory.safePlaces.size} items", delSafePlaces) { delSafePlaces = it }

                        val anyCat = delMedicines || delRoutines || delMoods || delEvents || delGames || delSafePlaces
                        OutlinedButton(
                            onClick = {
                                pendingConfirmTitle = "Delete Selected Record Categories?"
                                pendingConfirmBody = "All items in the checked categories will be permanently removed from your account."
                                pendingConfirmAction = {
                                    onDeleteCategories(delMedicines, delRoutines, delMoods, delEvents, delGames, delSafePlaces)
                                    delMedicines = false; delRoutines = false; delMoods = false
                                    delEvents = false; delGames = false; delSafePlaces = false
                                }
                            },
                            enabled = !isBusy && anyCat,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("delete_selected_categories_button")
                        ) {
                            Text("Delete Selected Categories")
                        }
                    }
                }

                // 5. Delete All Eligible Personal App Data
                item {
                    HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "5. Delete All Eligible Personal App Data",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "Removes all memories, diary entries, medicines, routines, moods, events, brain games, safe places, and attached photos while keeping your MemoryBridge AI login active.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                pendingConfirmTitle = "Delete All Eligible Personal Data?"
                                pendingConfirmBody = "This permanently removes ${inventory.totalRecordCount} personal records and attached photos. Your account itself will remain open."
                                pendingConfirmAction = onDeleteAllPersonalData
                            },
                            enabled = !isBusy && inventory.totalRecordCount > 0,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("delete_all_personal_data_button")
                        ) {
                            Text("Delete All Eligible Personal Data (${inventory.totalRecordCount})")
                        }
                    }
                }
            }

            // Link to Full Account Deletion + Legal Retention Notice
            item {
                Stage8NavigationTile(
                    icon = Icons.Rounded.DeleteForever,
                    title = stringResource(R.string.data_delete_account_title),
                    subtitle = "Require fresh Google re-authentication and remove account permanently",
                    testTag = "goto_delete_account_button",
                    isDestructive = true,
                    onClick = onOpenDeleteAccount
                )
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.data_retention_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            if (deletionHistory.isNotEmpty()) {
                item {
                    HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Recent Deletion Activity",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        deletionHistory.take(5).forEach { req ->
                            Text(
                                text = "${req.status}: ${req.summary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableRow(
    label: String,
    sublabel: String,
    checked: Boolean,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Checkbox(checked = checked, onCheckedChange = onToggle)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(text = sublabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ============================================================================
// SCREEN 12: DELETE ACCOUNT CONFIRMATION SCREEN (Mandatory Google Re-Auth)
// ============================================================================

@Composable
fun DeleteAccountConfirmationScreen(
    profile: UserProfile,
    connections: List<CaregiverConnection>,
    credentialManager: CredentialManager,
    reauthenticated: Boolean,
    isBusy: Boolean,
    lastResult: DeletionExecutionResult?,
    onReauthenticate: (android.content.Context) -> Unit,
    onConfirmPermanentDeletion: (String) -> Unit,
    onBack: () -> Unit
) {
    val activityContext = LocalActivityContext.current
    var typedConfirmation by rememberSaveable { mutableStateOf("") }
    var showFinalDialog by remember { mutableStateOf(false) }

    val canProceed = Stage8Validation.isAccountDeletionConfirmed(reauthenticated, typedConfirmation)

    if (showFinalDialog) {
        AlertDialog(
            onDismissRequest = { showFinalDialog = false },
            icon = {
                Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            title = { Text("Final Confirmation: Delete Account") },
            text = {
                Text("This action cannot be undone. All eligible personal data, uploaded photos, active caregiver connections (${connections.size}), and your Firebase account (${profile.email}) will be permanently deleted.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFinalDialog = false
                        onConfirmPermanentDeletion(typedConfirmation)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("final_confirm_account_delete_button")
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showFinalDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .testTag("stage8_delete_account_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Stage8SubScreenHeader(
                    title = stringResource(R.string.screen_delete_account),
                    subtitle = profile.email,
                    onBack = onBack
                )
            }

            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "What Will Be Permanently Removed",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "• Your profile, settings, and privacy preferences\n" +
                            "• All personal memories, diary entries, medicines, routines, moods, events, brain games, emergency contacts, and safe places\n" +
                            "• All uploaded photographs stored in Firebase Storage\n" +
                            "• All caregiver connections and care space memberships (${connections.size} connection(s))\n" +
                            "• Your Firebase Authentication sign-in account",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = stringResource(R.string.data_retention_notice),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Step 1: Mandatory Re-Authentication
            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.delete_reauth_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.delete_reauth_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (reauthenticated) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.delete_reauth_verified),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    } else {
                        PrimaryActionButton(
                            text = stringResource(R.string.delete_reauth_button),
                            onClick = { onReauthenticate(activityContext) },
                            leadingIcon = Icons.Rounded.VerifiedUser,
                            enabled = !isBusy,
                            isLoading = isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reauthenticate_google_button")
                        )
                    }
                }
            }

            // Step 2: Typed Confirmation + Execute
            item {
                HealthcareCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Step 2: Confirm Permanent Deletion",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = typedConfirmation,
                        onValueChange = { typedConfirmation = it.take(12) },
                        label = { Text(stringResource(R.string.delete_type_confirm_label)) },
                        placeholder = { Text("DELETE") },
                        singleLine = true,
                        enabled = reauthenticated && !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("delete_account_confirm_input")
                    )

                    if (lastResult != null && !lastResult.succeeded) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = lastResult.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = { showFinalDialog = true },
                        enabled = canProceed && !isBusy,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("delete_account_permanent_button")
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.delete_account_final_button))
                    }
                }
            }
        }
    }
}

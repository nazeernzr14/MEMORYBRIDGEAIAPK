package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.MedicineFrequency
import com.example.data.model.MedicineItem
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MedicineEditorScreen(
    existing: MedicineItem?,
    isSubmitting: Boolean,
    uploadProgress: Float?,
    onBack: () -> Unit,
    onSave: (
        medicineName: String,
        dosage: String,
        instructions: String,
        frequency: MedicineFrequency,
        reminderTimes: List<String>,
        selectedDays: List<Int>,
        startDateMillis: Long,
        endDateMillis: Long?,
        notes: String,
        isActive: Boolean,
        newPhotoUri: Uri?,
        removeExistingPhoto: Boolean
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    var medicineName by rememberSaveable(existing?.resolvedId) { mutableStateOf(existing?.medicineName.orEmpty()) }
    var dosage by rememberSaveable(existing?.resolvedId) { mutableStateOf(existing?.dosage.orEmpty()) }
    var instructions by rememberSaveable(existing?.resolvedId) { mutableStateOf(existing?.instructions.orEmpty()) }
    var frequency by rememberSaveable(existing?.resolvedId) {
        mutableStateOf(existing?.parsedFrequency ?: MedicineFrequency.ONCE_DAILY)
    }
    var reminderTimes by remember(existing?.resolvedId) {
        mutableStateOf(existing?.reminderTimes?.ifEmpty { listOf("08:00") } ?: listOf("08:00"))
    }
    var selectedDays by remember(existing?.resolvedId) {
        mutableStateOf(existing?.selectedDays?.ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) } ?: listOf(1, 2, 3, 4, 5, 6, 7))
    }
    var startDateMillis by rememberSaveable(existing?.resolvedId) {
        mutableStateOf(existing?.startDate?.toDate()?.time ?: System.currentTimeMillis())
    }
    var hasEndDate by rememberSaveable(existing?.resolvedId) { mutableStateOf(existing?.endDate != null) }
    var endDateMillis by rememberSaveable(existing?.resolvedId) {
        mutableStateOf(existing?.endDate?.toDate()?.time ?: (System.currentTimeMillis() + 30L * 86_400_000L))
    }
    var notes by rememberSaveable(existing?.resolvedId) { mutableStateOf(existing?.notes.orEmpty()) }
    var isActive by rememberSaveable(existing?.resolvedId) { mutableStateOf(existing?.isActive ?: true) }
    var newPhotoUri by remember(existing?.resolvedId) { mutableStateOf<Uri?>(null) }
    var removeExistingPhoto by rememberSaveable(existing?.resolvedId) { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    var showTimePicker by remember { mutableStateOf(false) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            newPhotoUri = uri
            removeExistingPhoto = false
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(initialHour = 8, initialMinute = 0, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Add Reminder Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val token = String.format(Locale.US, "%02d:%02d", timeState.hour, timeState.minute)
                        reminderTimes = (reminderTimes + token).distinct().sorted().take(8)
                        errorMessage = null
                        showTimePicker = false
                    },
                    modifier = Modifier.testTag("confirm_add_reminder_time_button")
                ) {
                    Text("Add Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }

    if (showStartDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = startDateMillis)
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let { startDateMillis = it }
                        showStartDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    if (showEndDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = endDateMillis)
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dateState.selectedDateMillis?.let {
                            endDateMillis = it
                            hasEndDate = true
                        }
                        showEndDatePicker = false
                    }
                ) { Text("Select") }
            },
            dismissButton = {
                TextButton(onClick = { showEndDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("medicine_editor_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Text(
                        text = if (existing == null) "Add Prescribed Medicine" else "Edit Medicine",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            item {
                HealthcareCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Enter only the medicine details prescribed by your doctor or pharmacist. MemoryBridge AI organizes reminders and never provides medical advice or changes dosages.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            item {
                HealthcareCard {
                    Text(
                        text = "Medicine Details",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedTextField(
                        value = medicineName,
                        onValueChange = { medicineName = it.take(120); errorMessage = null },
                        label = { Text("Medicine Name *") },
                        placeholder = { Text("e.g. Donepezil or Vitamin D3") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("medicine_name_input")
                    )
                    OutlinedTextField(
                        value = dosage,
                        onValueChange = { dosage = it.take(80); errorMessage = null },
                        label = { Text("Prescribed Dosage *") },
                        placeholder = { Text("e.g. 5 mg • 1 tablet") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("medicine_dosage_input")
                    )
                    OutlinedTextField(
                        value = instructions,
                        onValueChange = { instructions = it.take(500); errorMessage = null },
                        label = { Text("Instructions") },
                        placeholder = { Text("e.g. Take with a glass of water after dinner") },
                        minLines = 2,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("medicine_instructions_input")
                    )
                }
            }

            // Optional Medicine Photograph
            item {
                HealthcareCard {
                    Text(
                        text = "Medicine Photograph (Optional)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "A clear photo of the pill bottle or blister pack helps verify the right medicine.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val previewModel: Any? = when {
                        newPhotoUri != null -> newPhotoUri
                        !removeExistingPhoto && !existing?.imageUrl.isNullOrBlank() -> existing?.imageUrl
                        else -> null
                    }
                    if (previewModel != null) {
                        AsyncImage(
                            model = previewModel,
                            contentDescription = "Selected medicine photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(180.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    }
                    if (uploadProgress != null) {
                        LinearProgressIndicator(
                            progress = { uploadProgress },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SecondaryOutlinedButton(
                            text = if (previewModel == null) "Choose Photo" else "Change Photo",
                            leadingIcon = Icons.Rounded.PhotoCamera,
                            enabled = !isSubmitting,
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("medicine_pick_photo_button")
                        )
                        if (previewModel != null) {
                            SecondaryOutlinedButton(
                                text = "Remove",
                                leadingIcon = Icons.Rounded.Delete,
                                contentColor = MaterialTheme.colorScheme.error,
                                enabled = !isSubmitting,
                                onClick = {
                                    newPhotoUri = null
                                    removeExistingPhoto = true
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Frequency & Reminder Times
            item {
                HealthcareCard {
                    Text(
                        text = "Reminder Schedule",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Frequency",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MedicineFrequency.entries.forEach { freq ->
                            FilterChip(
                                selected = frequency == freq,
                                onClick = {
                                    frequency = freq
                                    if (existing == null || freq != MedicineFrequency.CUSTOM) {
                                        reminderTimes = freq.defaultTimes
                                    }
                                    if (freq != MedicineFrequency.SPECIFIC_DAYS && freq != MedicineFrequency.CUSTOM) {
                                        selectedDays = listOf(1, 2, 3, 4, 5, 6, 7)
                                    }
                                },
                                label = { Text(freq.displayLabel) },
                                modifier = Modifier.testTag("freq_chip_${freq.value}")
                            )
                        }
                    }

                    if (frequency == MedicineFrequency.SPECIFIC_DAYS || frequency == MedicineFrequency.CUSTOM) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Days of the Week",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            (1..7).forEach { dayCode ->
                                val selected = dayCode in selectedDays
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedDays = if (selected && selectedDays.size > 1) {
                                            selectedDays - dayCode
                                        } else {
                                            (selectedDays + dayCode).distinct().sorted()
                                        }
                                    },
                                    label = { Text(ValidationUtils.formatWeekdayShort(dayCode)) },
                                    modifier = Modifier.testTag("weekday_chip_$dayCode")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Reminder Times (${reminderTimes.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        reminderTimes.forEach { token ->
                            InputChip(
                                selected = true,
                                onClick = {
                                    if (reminderTimes.size > 1) {
                                        reminderTimes = reminderTimes - token
                                    }
                                },
                                label = { Text(ValidationUtils.formatTime12Hour(token)) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AccessTime,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                trailingIcon = if (reminderTimes.size > 1) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove time",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null
                            )
                        }
                    }
                    SecondaryOutlinedButton(
                        text = "Add Reminder Time",
                        leadingIcon = Icons.Rounded.Add,
                        enabled = !isSubmitting && reminderTimes.size < 8,
                        onClick = { showTimePicker = true },
                        modifier = Modifier.testTag("add_reminder_time_button")
                    )
                }
            }

            // Start & End Dates + Notes + Active switch
            item {
                HealthcareCard {
                    Text(
                        text = "Duration & Notes",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SecondaryOutlinedButton(
                        text = "Start Date: ${ValidationUtils.formatDateMillis(startDateMillis)}",
                        leadingIcon = Icons.Rounded.CalendarMonth,
                        onClick = { showStartDatePicker = true },
                        modifier = Modifier.testTag("medicine_start_date_button")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Set an End Date",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Switch(
                            checked = hasEndDate,
                            onCheckedChange = { hasEndDate = it },
                            modifier = Modifier.testTag("medicine_has_end_date_switch")
                        )
                    }
                    if (hasEndDate) {
                        SecondaryOutlinedButton(
                            text = "End Date: ${ValidationUtils.formatDateMillis(endDateMillis)}",
                            leadingIcon = Icons.Rounded.CalendarMonth,
                            onClick = { showEndDatePicker = true },
                            modifier = Modifier.testTag("medicine_end_date_button")
                        )
                    }
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(1000) },
                        label = { Text("Additional Notes (Optional)") },
                        placeholder = { Text("e.g. Prescribed by Dr. Patel • Refill monthly") },
                        minLines = 2,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("medicine_notes_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Reminders Active",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Turn off to pause alarms without deleting this medicine.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = isActive,
                            onCheckedChange = { isActive = it },
                            modifier = Modifier.testTag("medicine_active_switch")
                        )
                    }
                }
            }

            if (errorMessage != null) {
                item {
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("medicine_editor_error")
                    )
                }
            }

            item {
                PrimaryActionButton(
                    text = if (existing == null) "Save Medicine & Schedule Reminders" else "Save Changes",
                    leadingIcon = Icons.Rounded.Save,
                    isLoading = isSubmitting,
                    onClick = {
                        val nameCheck = ValidationUtils.validateMedicineName(medicineName)
                        val dosageCheck = ValidationUtils.validateDosage(dosage)
                        val instrCheck = ValidationUtils.validateMedicineInstructions(instructions)
                        val timesCheck = ValidationUtils.validateReminderTimes(reminderTimes)
                        val notesCheck = ValidationUtils.validateMedicineNotes(notes)
                        when {
                            nameCheck is ValidationResult.Invalid -> errorMessage = nameCheck.message
                            dosageCheck is ValidationResult.Invalid -> errorMessage = dosageCheck.message
                            instrCheck is ValidationResult.Invalid -> errorMessage = instrCheck.message
                            timesCheck is ValidationResult.Invalid -> errorMessage = timesCheck.message
                            notesCheck is ValidationResult.Invalid -> errorMessage = notesCheck.message
                            hasEndDate && endDateMillis < startDateMillis ->
                                errorMessage = "End date cannot be earlier than the start date."
                            else -> {
                                errorMessage = null
                                onSave(
                                    medicineName.trim(),
                                    dosage.trim(),
                                    instructions.trim(),
                                    frequency,
                                    reminderTimes,
                                    selectedDays,
                                    startDateMillis,
                                    if (hasEndDate) endDateMillis else null,
                                    notes.trim(),
                                    isActive,
                                    newPhotoUri,
                                    removeExistingPhoto
                                )
                            }
                        }
                    },
                    modifier = Modifier.testTag("save_medicine_button")
                )
            }
        }
    }
}

@Composable
fun MedicineDetailScreen(
    medicine: MedicineItem,
    isPatientOwner: Boolean,
    canCaregiverAdjustSchedule: Boolean,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onEditFull: () -> Unit,
    onOpenCaregiverScheduleEdit: () -> Unit,
    onDelete: () -> Unit
) {
    BackHandler(onBack = onBack)
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${medicine.medicineName}?") },
            text = {
                Text("This permanently deletes ${medicine.medicineName} and cancels its scheduled Android reminders. Past history logs remain preserved.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    modifier = Modifier.testTag("confirm_delete_medicine_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("medicine_detail_back_button")) {
                        Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                    Text(
                        text = "Medicine Details",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            item {
                HealthcareCard {
                    if (medicine.imageUrl.isNotBlank()) {
                        AsyncImage(
                            model = medicine.imageUrl,
                            contentDescription = "${medicine.medicineName} photograph",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(16.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Medication,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }

                    StatusPill(
                        label = if (medicine.isActive) "Active Reminders" else "Reminders Paused",
                        containerColor = if (medicine.isActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        contentColor = if (medicine.isActive) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )

                    Text(
                        text = medicine.medicineName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Prescribed Dosage: ${medicine.dosage}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (medicine.instructions.isNotBlank()) {
                        Text(
                            text = medicine.instructions,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            item {
                HealthcareCard {
                    Text(
                        text = "Schedule & Dates",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    DetailLine("Frequency", medicine.parsedFrequency.displayLabel)
                    DetailLine(
                        "Reminder Times",
                        medicine.reminderTimes.joinToString("  •  ") { ValidationUtils.formatTime12Hour(it) }
                    )
                    if (medicine.parsedFrequency == MedicineFrequency.SPECIFIC_DAYS ||
                        medicine.parsedFrequency == MedicineFrequency.CUSTOM
                    ) {
                        DetailLine(
                            "Days",
                            medicine.selectedDays.joinToString(", ") { ValidationUtils.formatWeekdayShort(it) }
                        )
                    }
                    DetailLine("Start Date", ValidationUtils.formatDateLong(medicine.startDate))
                    DetailLine(
                        "End Date",
                        medicine.endDate?.let { ValidationUtils.formatDateLong(it) } ?: "Ongoing (no end date)"
                    )
                    if (medicine.notes.isNotBlank()) {
                        DetailLine("Additional Notes", medicine.notes)
                    }
                    if (medicine.updatedByName.isNotBlank()) {
                        DetailLine("Last Updated By", medicine.updatedByName)
                    }
                }
            }

            if (isPatientOwner) {
                item {
                    PrimaryActionButton(
                        text = "Edit Medicine",
                        leadingIcon = Icons.Rounded.Edit,
                        enabled = !isSubmitting,
                        onClick = onEditFull,
                        modifier = Modifier.testTag("edit_medicine_button")
                    )
                }
                item {
                    SecondaryOutlinedButton(
                        text = "Delete Medicine",
                        leadingIcon = Icons.Rounded.Delete,
                        contentColor = MaterialTheme.colorScheme.error,
                        enabled = !isSubmitting,
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.testTag("delete_medicine_button")
                    )
                }
            } else if (canCaregiverAdjustSchedule) {
                item {
                    PrimaryActionButton(
                        text = "Adjust Reminder Schedule",
                        leadingIcon = Icons.Rounded.AccessTime,
                        enabled = !isSubmitting,
                        onClick = onOpenCaregiverScheduleEdit,
                        modifier = Modifier.testTag("caregiver_adjust_schedule_button")
                    )
                }
            } else {
                item {
                    HealthcareCard(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Read-only view. Prescribed dosage and instructions can only be modified by the patient.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CaregiverScheduleEditorDialog(
    medicine: MedicineItem,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        frequency: MedicineFrequency,
        reminderTimes: List<String>,
        selectedDays: List<Int>,
        endDateMillis: Long?,
        notes: String,
        isActive: Boolean
    ) -> Unit
) {
    var frequency by remember(medicine.resolvedId) { mutableStateOf(medicine.parsedFrequency) }
    var reminderTimes by remember(medicine.resolvedId) { mutableStateOf(medicine.reminderTimes.ifEmpty { listOf("08:00") }) }
    var selectedDays by remember(medicine.resolvedId) { mutableStateOf(medicine.selectedDays.ifEmpty { listOf(1, 2, 3, 4, 5, 6, 7) }) }
    var notes by remember(medicine.resolvedId) { mutableStateOf(medicine.notes) }
    var isActive by remember(medicine.resolvedId) { mutableStateOf(medicine.isActive) }
    var showTimePicker by remember { mutableStateOf(false) }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(initialHour = 8, initialMinute = 0, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Add Reminder Time") },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val token = String.format(Locale.US, "%02d:%02d", timeState.hour, timeState.minute)
                        reminderTimes = (reminderTimes + token).distinct().sorted().take(8)
                        showTimePicker = false
                    }
                ) { Text("Add") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Adjust Schedule: ${medicine.medicineName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Dosage (${medicine.dosage}) and prescription instructions are locked and cannot be altered by caregivers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MedicineFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = frequency == freq,
                            onClick = { frequency = freq },
                            label = { Text(freq.displayLabel) }
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    reminderTimes.forEach { token ->
                        InputChip(
                            selected = true,
                            onClick = {
                                if (reminderTimes.size > 1) reminderTimes = reminderTimes - token
                            },
                            label = { Text(ValidationUtils.formatTime12Hour(token)) }
                        )
                    }
                }
                TextButton(onClick = { showTimePicker = true }) {
                    Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                    Text(" Add Reminder Time")
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(1000) },
                    label = { Text("Caregiver Schedule Note") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Reminders Active", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isSubmitting && reminderTimes.isNotEmpty(),
                onClick = {
                    onSave(
                        frequency,
                        reminderTimes,
                        selectedDays,
                        medicine.endDate?.toDate()?.time,
                        notes.trim(),
                        isActive
                    )
                },
                modifier = Modifier.testTag("confirm_caregiver_schedule_save_button")
            ) {
                Text("Save Schedule")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

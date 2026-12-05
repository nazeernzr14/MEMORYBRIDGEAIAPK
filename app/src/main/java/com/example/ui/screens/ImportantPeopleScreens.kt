package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.speech.tts.TextToSpeech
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.FamilyMember
import com.example.data.model.RelationshipCategory
import com.example.data.model.SafetyValidation
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.ValidationResult
import com.example.utils.ValidationUtils
import com.example.utils.launchActivitySafely
import com.example.viewmodel.CollectionLoadState
import java.util.Locale

fun buildFamiliarFaceHeadline(person: FamilyMember): String {
    val cleanName = person.name.trim().ifBlank { "a loved one" }
    return if (person.parsedRelationship == RelationshipCategory.OTHER) {
        "This is $cleanName, someone important to you."
    } else {
        "This is your ${person.parsedRelationship.displayLabel.lowercase(Locale.getDefault())}, $cleanName."
    }
}

fun buildFamiliarFaceSpokenIntro(person: FamilyMember): String {
    val parts = mutableListOf(buildFamiliarFaceHeadline(person))
    val desc = person.description.trim()
    if (desc.isNotBlank()) {
        parts += if (desc.endsWith(".") || desc.endsWith("!") || desc.endsWith("?")) desc else "$desc."
    }
    val notes = person.notes.trim()
    if (notes.isNotBlank()) {
        parts += if (notes.endsWith(".") || notes.endsWith("!") || notes.endsWith("?")) notes else "$notes."
    }
    return parts.joinToString(" ")
}

fun LazyListScope.importantPeopleItems(
    state: CollectionLoadState<FamilyMember>,
    canManage: Boolean,
    onRetry: () -> Unit,
    onAddPerson: () -> Unit,
    onSelectPerson: (FamilyMember) -> Unit
) {
    item {
        HealthcareCard(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Face,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Familiar Faces & Family",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap any photograph to see who they are, read helpful notes, or hear a calm spoken introduction. Photos are manually labeled by you or your family.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (canManage) {
        item {
            PrimaryActionButton(
                text = "Add Familiar Face / Person",
                leadingIcon = Icons.Rounded.PersonAdd,
                onClick = onAddPerson,
                modifier = Modifier.testTag("add_person_button")
            )
        }
    } else {
        item {
            HealthcareCard(
                containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Familiar Faces directory (managed by the patient).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }
    }

    when (state) {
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
            if (state.items.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Groups,
                        title = "No Familiar Faces Added Yet",
                        message = if (canManage) {
                            "Add loved ones with their photo, relationship, phone number, and comforting notes so familiar faces are always one tap away."
                        } else {
                            "When the patient adds loved ones to their Familiar Faces directory, they will appear here automatically."
                        }
                    )
                }
            } else {
                // Clean 2-column visual gallery inside LazyColumn
                val rows = state.items.chunked(2)
                items(rows, key = { row -> row.joinToString("_") { it.resolvedId } }) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { person ->
                            ImportantPersonGridCard(
                                person = person,
                                onClick = { onSelectPerson(person) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportantPersonGridCard(
    person: FamilyMember,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val initials = remember(person.name) {
        person.name.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "?" }
    }

    Card(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("person_card_${person.resolvedId}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                if (person.profileImageUrl.isNotBlank()) {
                    AsyncImage(
                        model = person.profileImageUrl,
                        contentDescription = person.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Text(
                text = person.name,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            StatusPill(
                label = if (person.parsedRelationship == RelationshipCategory.OTHER) {
                    "Loved One"
                } else {
                    "Your ${person.parsedRelationship.displayLabel}"
                },
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
fun PersonDetailScreen(
    person: FamilyMember,
    canManage: Boolean,
    isSaving: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }

    var ttsReady by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.getDefault()
                engine?.setSpeechRate(0.90f)
                ttsReady = true
            }
        }
        engine
    }
    DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val identitySentence = remember(person) { buildFamiliarFaceHeadline(person) }
    val spokenIntro = remember(person) { buildFamiliarFaceSpokenIntro(person) }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Remove ${person.name}?") },
            text = {
                Text(
                    "This permanently removes ${person.name}'s profile and portrait photo from Familiar Faces."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        onDelete()
                    },
                    modifier = Modifier.testTag("confirm_delete_person_button")
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val initials = person.name.split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "?" }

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
                    modifier = Modifier.testTag("person_detail_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Familiar Faces"
                    )
                }
                Text(
                    text = "Familiar Face",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            HealthcareCard(
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(136.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (person.profileImageUrl.isNotBlank()) {
                            AsyncImage(
                                model = person.profileImageUrl,
                                contentDescription = person.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Text(
                        text = person.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("person_detail_name")
                    )

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = identitySentence,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .testTag("person_identity_sentence")
                        )
                    }

                    StatusPill(
                        label = person.parsedRelationship.displayLabel,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )

                    PrimaryActionButton(
                        text = if (isSpeaking) "Stop Spoken Introduction" else "Hear Spoken Introduction",
                        leadingIcon = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                        onClick = {
                            if (isSpeaking) {
                                tts.stop()
                                isSpeaking = false
                            } else if (ttsReady) {
                                tts.stop()
                                tts.speak(spokenIntro, TextToSpeech.QUEUE_FLUSH, null, "familiar_face_${person.resolvedId}")
                                isSpeaking = true
                            }
                        },
                        modifier = Modifier.testTag("person_hear_intro_button")
                    )
                }
            }

            if (person.phoneNumber.isNotBlank()) {
                HealthcareCard {
                    Text(
                        text = "Phone Number",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = person.phoneNumber,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    SecondaryOutlinedButton(
                        text = "Open Dialer to Call",
                        leadingIcon = Icons.Rounded.Call,
                        onClick = {
                            val dialIntent = SafetyValidation.buildDialIntent(person.phoneNumber)
                            if (dialIntent != null) {
                                context.launchActivitySafely(dialIntent)
                            }
                        },
                        modifier = Modifier.testTag("person_call_button")
                    )
                }
            }

            if (person.description.isNotBlank()) {
                HealthcareCard {
                    Text(
                        text = "About ${person.name}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = person.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (person.notes.isNotBlank()) {
                HealthcareCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                    borderColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.3f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Notes,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Important Notes",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = person.notes,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (canManage) {
                PrimaryActionButton(
                    text = "Edit Person Details",
                    leadingIcon = Icons.Rounded.Edit,
                    enabled = !isSaving,
                    onClick = onEdit,
                    modifier = Modifier.testTag("edit_person_button")
                )
                SecondaryOutlinedButton(
                    text = "Remove Person",
                    leadingIcon = Icons.Rounded.Delete,
                    contentColor = MaterialTheme.colorScheme.error,
                    enabled = !isSaving,
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.testTag("delete_person_button")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun PersonEditorScreen(
    existingPerson: FamilyMember?,
    isSaving: Boolean,
    uploadProgress: Float?,
    onBack: () -> Unit,
    onSave: (
        name: String,
        relationship: RelationshipCategory,
        phoneNumber: String,
        description: String,
        notes: String,
        keepExistingPhoto: Boolean,
        newPhotoUri: Uri?
    ) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler { if (!isSaving) onBack() }

    var name by rememberSaveable(existingPerson?.resolvedId) { mutableStateOf(existingPerson?.name.orEmpty()) }
    var selectedRelationship by rememberSaveable(existingPerson?.resolvedId) {
        mutableStateOf(existingPerson?.parsedRelationship ?: RelationshipCategory.DAUGHTER)
    }
    var phoneNumber by rememberSaveable(existingPerson?.resolvedId) { mutableStateOf(existingPerson?.phoneNumber.orEmpty()) }
    var description by rememberSaveable(existingPerson?.resolvedId) { mutableStateOf(existingPerson?.description.orEmpty()) }
    var notes by rememberSaveable(existingPerson?.resolvedId) { mutableStateOf(existingPerson?.notes.orEmpty()) }
    var keepExistingPhoto by rememberSaveable(existingPerson?.resolvedId) {
        mutableStateOf(!existingPerson?.profileImageUrl.isNullOrBlank())
    }
    var pickedPhotoUri by remember(existingPerson?.resolvedId) { mutableStateOf<Uri?>(null) }
    var validationError by rememberSaveable { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedPhotoUri = uri
            keepExistingPhoto = false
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
                    modifier = Modifier.testTag("person_editor_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Cancel editing person"
                    )
                }
                Text(
                    text = if (existingPerson == null) "Add Important Person" else "Edit Person Profile",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Portrait Photograph Card
            HealthcareCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val previewModel: Any? = pickedPhotoUri
                        ?: if (keepExistingPhoto) existingPerson?.profileImageUrl?.takeIf { it.isNotBlank() } else null

                    Box(
                        modifier = Modifier
                            .size(112.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        if (previewModel != null) {
                            AsyncImage(
                                model = previewModel,
                                contentDescription = "Profile photo preview",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                        }
                    }

                    SecondaryOutlinedButton(
                        text = if (previewModel == null) "Choose Profile Photograph" else "Change Profile Photograph",
                        leadingIcon = Icons.Rounded.AddPhotoAlternate,
                        enabled = !isSaving,
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.testTag("pick_person_photo_button")
                    )

                    if (previewModel != null) {
                        TextButton(
                            onClick = {
                                pickedPhotoUri = null
                                keepExistingPhoto = false
                                onShowMessage("Profile photograph removed.")
                            },
                            enabled = !isSaving
                        ) {
                            Text("Remove Photograph", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    if (uploadProgress != null) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Uploading portrait (${(uploadProgress * 100).toInt()}%)...",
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
            }

            HealthcareCard {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(100)
                        validationError = null
                    },
                    label = { Text("Person's Full Name") },
                    placeholder = { Text("e.g. Maya Ramirez") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("person_name_input")
                )

                Text(
                    text = "Relationship",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RelationshipCategory.entries) { rel ->
                        FilterChip(
                            selected = selectedRelationship == rel,
                            onClick = { selectedRelationship = rel },
                            label = { Text(rel.displayLabel) },
                            modifier = Modifier.testTag("relationship_chip_${rel.value.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = phoneNumber,
                    onValueChange = {
                        phoneNumber = it.take(32)
                        validationError = null
                    },
                    label = { Text("Phone Number (Optional)") },
                    placeholder = { Text("+1 555-019-2834") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("person_phone_input")
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        description = it.take(500)
                        validationError = null
                    },
                    label = { Text("Short Description") },
                    placeholder = { Text("e.g. Eldest daughter who lives nearby") },
                    minLines = 2,
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("person_description_input")
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = {
                        notes = it.take(1000)
                        validationError = null
                    },
                    label = { Text("Important Notes") },
                    placeholder = { Text("e.g. Visits every Sunday afternoon and helps with groceries") },
                    minLines = 3,
                    maxLines = 6,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("person_notes_input")
                )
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
                        modifier = Modifier.testTag("person_validation_error")
                    )
                }
            }

            PrimaryActionButton(
                text = if (existingPerson == null) "Save Person" else "Save Changes",
                leadingIcon = Icons.Rounded.Save,
                isLoading = isSaving,
                onClick = {
                    val nameCheck = ValidationUtils.validatePersonName(name)
                    val phoneCheck = ValidationUtils.validatePhoneNumber(phoneNumber)
                    val descCheck = ValidationUtils.validatePersonDescription(description)
                    val notesCheck = ValidationUtils.validatePersonNotes(notes)
                    when {
                        nameCheck is ValidationResult.Invalid -> validationError = nameCheck.message
                        phoneCheck is ValidationResult.Invalid -> validationError = phoneCheck.message
                        descCheck is ValidationResult.Invalid -> validationError = descCheck.message
                        notesCheck is ValidationResult.Invalid -> validationError = notesCheck.message
                        else -> {
                            validationError = null
                            onSave(
                                name.trim(),
                                selectedRelationship,
                                phoneNumber.trim(),
                                description.trim(),
                                notes.trim(),
                                keepExistingPhoto,
                                pickedPhotoUri
                            )
                        }
                    }
                },
                modifier = Modifier.testTag("save_person_button")
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

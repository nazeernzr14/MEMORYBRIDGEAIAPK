package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.CapturedLocation
import com.example.data.model.SafePlace
import com.example.data.model.SafePlaceType
import com.example.data.model.SafetyValidation
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.HealthcareCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.SecondaryOutlinedButton
import com.example.ui.components.StatusPill
import com.example.utils.ForegroundLocationHelper

@Composable
fun SafePlacesScreen(
    safePlaces: List<SafePlace>,
    isPatientOwner: Boolean,
    isSubmitting: Boolean,
    onAddPlace: () -> Unit,
    onEditPlace: (SafePlace) -> Unit,
    onDeletePlace: (SafePlace) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var placePendingDelete by remember { mutableStateOf<SafePlace?>(null) }

    if (placePendingDelete != null) {
        val target = placePendingDelete!!
        AlertDialog(
            onDismissRequest = { placePendingDelete = null },
            title = { Text("Delete Safe Place?") },
            text = { Text("Remove \"${target.placeName}\" from your Safe Places list?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        placePendingDelete = null
                        onDeletePlace(target)
                    },
                    modifier = Modifier.testTag("confirm_delete_safe_place_button")
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { placePendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("safe_places_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("safe_places_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Safe Places",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = "Familiar addresses like Home, Hospital, and Family homes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (isPatientOwner) {
                    PrimaryActionButton(
                        text = "Add Safe Place",
                        leadingIcon = Icons.Rounded.Add,
                        enabled = !isSubmitting,
                        onClick = onAddPlace,
                        modifier = Modifier.testTag("add_safe_place_button")
                    )
                }
            }
        }

        if (safePlaces.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Place,
                    title = "No Safe Places Saved Yet",
                    message = "Save familiar addresses such as Home, Hospital, or a Family Member's house for quick reference.",
                    modifier = Modifier.widthIn(max = 640.dp)
                )
            }
        } else {
            items(safePlaces, key = { it.placeId }) { place ->
                HealthcareCard(modifier = Modifier.widthIn(max = 640.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusPill(
                                label = place.parsedType.label,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                icon = when (place.parsedType) {
                                    SafePlaceType.HOME -> Icons.Rounded.Home
                                    SafePlaceType.HOSPITAL -> Icons.Rounded.LocalHospital
                                    else -> Icons.Rounded.LocationOn
                                }
                            )
                            Text(
                                text = place.placeName,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = place.address,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (place.hasCoordinates) {
                                Text(
                                    text = "Coordinates: ${SafetyValidation.formatCoordinates(place.latitude, place.longitude)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (place.notes.isNotBlank()) {
                                Text(
                                    text = place.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (isPatientOwner) {
                            Row {
                                IconButton(
                                    onClick = { onEditPlace(place) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit Safe Place",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { placePendingDelete = place },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Delete Safe Place",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "MemoryBridge AI never tracks your location in the background. Coordinates are saved only when you explicitly tap Use Current Location.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditSafePlaceScreen(
    existing: SafePlace?,
    isSubmitting: Boolean,
    isCapturingLocation: Boolean,
    onCaptureCurrentLocation: ((CapturedLocation?) -> Unit) -> Unit,
    onSave: (String, SafePlaceType, String, Double?, Double?, String) -> Unit,
    onCancel: () -> Unit
) {
    BackHandler { onCancel() }

    val context = LocalContext.current
    var placeName by rememberSaveable(existing?.placeId) { mutableStateOf(existing?.placeName.orEmpty()) }
    var placeType by rememberSaveable(existing?.placeId) { mutableStateOf(existing?.parsedType ?: SafePlaceType.HOME) }
    var address by rememberSaveable(existing?.placeId) { mutableStateOf(existing?.address.orEmpty()) }
    var latitude by rememberSaveable(existing?.placeId) { mutableStateOf(existing?.latitude) }
    var longitude by rememberSaveable(existing?.placeId) { mutableStateOf(existing?.longitude) }
    var notes by rememberSaveable(existing?.placeId) { mutableStateOf(existing?.notes.orEmpty()) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showLocationRationale by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            onCaptureCurrentLocation { captured ->
                if (captured != null) {
                    latitude = captured.latitude
                    longitude = captured.longitude
                    if (address.isBlank()) {
                        address = captured.address
                    }
                }
            }
        }
    }

    if (showLocationRationale) {
        AlertDialog(
            onDismissRequest = { showLocationRationale = false },
            title = { Text("Use Foreground Location Once?") },
            text = {
                Text(
                    "Allow foreground location access to fill in this Safe Place's address and coordinates once. MemoryBridge AI never tracks your location in the background."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLocationRationale = false
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    },
                    modifier = Modifier.testTag("confirm_location_rationale_button")
                ) {
                    Text("Allow Once")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocationRationale = false }) {
                    Text("Enter Manually")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("add_edit_safe_place_screen"),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier.widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onCancel,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    Text(
                        text = if (existing == null) "Add Safe Place" else "Edit Safe Place",
                        style = MaterialTheme.typography.headlineSmall
                    )
                }

                HealthcareCard {
                    OutlinedTextField(
                        value = placeName,
                        onValueChange = {
                            placeName = it
                            validationError = null
                        },
                        label = { Text("Place Name *") },
                        placeholder = { Text("e.g., My Home, City Hospital") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("safe_place_name_input")
                    )

                    Text(
                        text = "Place Type",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SafePlaceType.entries.forEach { type ->
                            FilterChip(
                                selected = placeType == type,
                                onClick = { placeType = type },
                                label = { Text(type.label) },
                                modifier = Modifier.heightIn(min = 44.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = address,
                        onValueChange = {
                            address = it
                            validationError = null
                        },
                        label = { Text("Address *") },
                        placeholder = { Text("Street, city, or familiar landmark") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("safe_place_address_input")
                    )

                    SecondaryOutlinedButton(
                        text = if (isCapturingLocation) "Capturing Location…" else "Use Current Location (Optional)",
                        leadingIcon = Icons.Rounded.MyLocation,
                        enabled = !isCapturingLocation,
                        onClick = {
                            if (ForegroundLocationHelper.hasForegroundLocationPermission(context)) {
                                onCaptureCurrentLocation { captured ->
                                    if (captured != null) {
                                        latitude = captured.latitude
                                        longitude = captured.longitude
                                        if (address.isBlank()) {
                                            address = captured.address
                                        }
                                    }
                                }
                            } else {
                                showLocationRationale = true
                            }
                        },
                        modifier = Modifier.testTag("capture_safe_place_location_button")
                    )

                    if (latitude != null && longitude != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Coordinates: ${SafetyValidation.formatCoordinates(latitude, longitude)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(onClick = {
                                latitude = null
                                longitude = null
                            }) {
                                Text("Clear GPS")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Helpful Notes (Optional)") },
                        placeholder = { Text("e.g., Blue front door, gate code with family") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("safe_place_notes_input")
                    )

                    if (validationError != null) {
                        Text(
                            text = validationError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    PrimaryActionButton(
                        text = if (existing == null) "Save Safe Place" else "Update Safe Place",
                        isLoading = isSubmitting,
                        onClick = {
                            val err = SafetyValidation.validateSafePlace(placeName, address, latitude, longitude)
                            if (err != null) {
                                validationError = err
                            } else {
                                onSave(placeName, placeType, address, latitude, longitude, notes)
                            }
                        },
                        modifier = Modifier.testTag("save_safe_place_button")
                    )
                }
            }
        }
    }
}

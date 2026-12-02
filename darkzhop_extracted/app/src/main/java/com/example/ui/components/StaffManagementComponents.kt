package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.MarkOsPermission
import com.example.data.model.MarkOsPermissionRegistry
import com.example.data.model.StaffEntity
import com.example.data.util.ImageStorageManager
import com.example.ui.screens.catalog.AddPhotoModalSheet
import com.example.ui.viewmodel.PosViewModel
import kotlinx.coroutines.launch
import java.security.MessageDigest

/**
 * Manage Staff Dialog (Board S Screen 5).
 * Owner-controlled staff directory with search, active status, role chips, and 3-dots actions.
 */
@Composable
fun ManageStaffDialog(
    viewModel: PosViewModel,
    onDismiss: () -> Unit,
    cloudUiState: com.example.data.cloud.CloudConnectionUiState? = null,
    cloudViewModel: com.example.ui.viewmodel.CloudConnectionViewModel? = null
) {
    val staffList by viewModel.staffList.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    var showAddStaffDialog by remember { mutableStateOf(false) }
    var editingStaffForPermissions by remember { mutableStateOf<StaffEntity?>(null) }
    val hasCloudBusiness = cloudUiState?.activeBusinessId != null && cloudViewModel != null
    var selectedTab by remember(hasCloudBusiness) { mutableIntStateOf(if (hasCloudBusiness) 0 else 1) }

    val filteredStaff = remember(searchQuery, staffList) {
        if (searchQuery.isBlank()) {
            staffList
        } else {
            val q = searchQuery.trim().lowercase()
            staffList.filter {
                it.name.lowercase().contains(q) || it.phone.contains(q) || it.role.lowercase().contains(q)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFF8FAFC))
                .testTag("manage_staff_screen"),
            color = Color(0xFFF8FAFC)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Header Bar
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = Color.White,
                    shadowElevation = 1.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onDismiss, modifier = Modifier.testTag("btn_close_manage_staff")) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = Color(0xFF0F172A),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Text(
                                text = "Manage Staff",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color(0xFF0F172A)
                            )
                        }

                        if (hasCloudBusiness) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selectedTab == 0) Color(0xFF4F46E5) else Color(0xFFF1F5F9),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { selectedTab = 0 }
                                        .testTag("tab_cloud_team_access")
                                ) {
                                    Text(
                                        text = "Cloud Team (${cloudUiState!!.businessMembers.size})",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = if (selectedTab == 0) Color.White else Color(0xFF475569),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selectedTab == 1) Color(0xFF4F46E5) else Color(0xFFF1F5F9),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { selectedTab = 1 }
                                        .testTag("tab_pos_attendants")
                                ) {
                                    Text(
                                        text = "POS Attendants (${staffList.size})",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        color = if (selectedTab == 1) Color.White else Color(0xFF475569),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (hasCloudBusiness && selectedTab == 0) {
                    CloudTeamAccessTabContent(
                        cloudUiState = cloudUiState!!,
                        cloudViewModel = cloudViewModel!!,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (hasCloudBusiness) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFEEF2FF)
                            ) {
                                Text(
                                    text = "POS Attendants are used for bill attribution, Cash Share, and attendance on this terminal—separate from Cloud Team login access.",
                                    fontSize = 12.sp,
                                    color = Color(0xFF3730A3),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp)
                                )
                            }
                        }

                        // Search & "+ Add Staff" Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search staff by name or mobile...", fontSize = 13.sp) },
                                leadingIcon = {
                                    Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF64748B), modifier = Modifier.size(18.dp))
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0xFF4F46E5),
                                    unfocusedBorderColor = Color(0xFFCBD5E1),
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("input_search_staff")
                            )

                            Button(
                                onClick = { showAddStaffDialog = true },
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("btn_add_staff_open"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Staff", fontWeight = FontWeight.Bold)
                            }
                        }

                        // Staff List
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (filteredStaff.isEmpty()) {
                                item {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(32.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "No staff members found",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(0xFF94A3B8)
                                        )
                                    }
                                }
                            } else {
                                items(filteredStaff) { staff ->
                                    StaffListItemCard(
                                        staff = staff,
                                        onEditPermissions = {
                                            editingStaffForPermissions = staff
                                        },
                                        onClockIn = {
                                            viewModel.clockInStaff(staff.id, staff.name, staff.role, "Today")
                                        },
                                        onClockOut = {
                                            viewModel.clockOutStaff(staff.id)
                                        },
                                        onToggleBreak = { onBreak ->
                                            viewModel.toggleStaffBreak(staff.id, onBreak)
                                        },
                                        onDelete = {
                                            viewModel.deleteStaff(staff.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddStaffDialog) {
        AddStaffViaOtpDialog(
            viewModel = viewModel,
            onDismiss = { showAddStaffDialog = false }
        )
    }

    editingStaffForPermissions?.let { staffToEdit ->
        EditStaffPermissionsDialog(
            staff = staffToEdit,
            onSave = { newRole, perms ->
                viewModel.updateStaffPermissions(staffToEdit.id, newRole, perms)
                editingStaffForPermissions = null
            },
            onDismiss = { editingStaffForPermissions = null }
        )
    }
}

@Composable
private fun StaffListItemCard(
    staff: StaffEntity,
    onEditPermissions: () -> Unit,
    onClockIn: () -> Unit,
    onClockOut: () -> Unit,
    onToggleBreak: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    var showActionMenu by remember { mutableStateOf(false) }
    val enabledPermCount = remember(staff.permissionsJson, staff.role) {
        MarkOsPermissionRegistry.parseLocalStaffPermissionsJson(staff.permissionsJson, staff.role).size
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("staff_card_${staff.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFEDE9FE)),
                    contentAlignment = Alignment.Center
                ) {
                    if (staff.photoUri.isNotBlank()) {
                        val imageModel: Any = remember(staff.photoUri) {
                            val file = java.io.File(staff.photoUri)
                            if (file.exists()) file else staff.photoUri
                        }
                        AsyncImage(
                            model = imageModel,
                            contentDescription = staff.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                        )
                    } else {
                        Text(
                            text = staff.name.firstOrNull()?.toString()?.uppercase() ?: "S",
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF7C3AED),
                            fontSize = 18.sp
                        )
                    }
                }

                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = staff.name,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF0F172A)
                        )

                        // Role Pill
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = when (staff.role) {
                                "Owner" -> Color(0xFFEFF6FF)
                                "Manager" -> Color(0xFFF3E8FF)
                                else -> Color(0xFFF1F5F9)
                            }
                        ) {
                            Text(
                                text = staff.role,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                                color = when (staff.role) {
                                    "Owner" -> Color(0xFF1D4ED8)
                                    "Manager" -> Color(0xFF7E22CE)
                                    else -> Color(0xFF475569)
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = staff.phone.ifBlank { "+91 98450 12345" },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF64748B)
                    )
                    Text(
                        text = if (staff.role.equals("Owner", ignoreCase = true)) {
                            "Full Owner Access"
                        } else {
                            "$enabledPermCount/${MarkOsPermission.entries.size} permissions"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = Color(0xFF4F46E5)
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Status Pill (Active green / On Break orange)
                Surface(
                    shape = RoundedCornerShape(100.dp),
                    color = if (staff.status == "Active") Color(0xFFDCFCE7) else Color(0xFFFEF3C7)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (staff.status == "Active") Color(0xFF16A34A) else Color(0xFFD97706))
                        )
                        Text(
                            text = staff.status,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = if (staff.status == "Active") Color(0xFF166534) else Color(0xFF92400E)
                        )
                    }
                }

                // 3-dots Menu
                Box {
                    IconButton(
                        onClick = { showActionMenu = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Options",
                            tint = Color(0xFF64748B)
                        )
                    }

                    DropdownMenu(
                        expanded = showActionMenu,
                        onDismissRequest = { showActionMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit Access & Permissions", fontWeight = FontWeight.SemiBold, color = Color(0xFF4F46E5)) },
                            onClick = {
                                onEditPermissions()
                                showActionMenu = false
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Clock In") },
                            onClick = {
                                onClockIn()
                                showActionMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Clock Out") },
                            onClick = {
                                onClockOut()
                                showActionMenu = false
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (staff.status == "On Break") "End Break (Resume)" else "Start Break") },
                            onClick = {
                                onToggleBreak(staff.status != "On Break")
                                showActionMenu = false
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Delete Staff", color = Color(0xFFEF4444)) },
                            onClick = {
                                onDelete()
                                showActionMenu = false
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Add Staff via OTP Stepper Dialog (Board S Screen 6).
 * Stepper:
 * Step 1: Details (Staff Name, Mobile, Role, Permissions checkboxes)
 * Step 2: Verify OTP
 * Step 3: Create Access (Set 4-digit PIN)
 */
@Composable
fun AddStaffViaOtpDialog(
    viewModel: PosViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var currentStep by remember { mutableIntStateOf(1) }

    var staffName by remember { mutableStateOf("") }
    var mobileNumber by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf("Cashier") }
    var staffPhotoPath by remember { mutableStateOf("") }
    var showAddPhotoSheet by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    // Granular owner-controlled permissions initialized from the selected role template
    var selectedPermissions by remember {
        mutableStateOf(MarkOsPermissionRegistry.defaultPermissionsForRoleName("Cashier"))
    }

    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            coroutineScope.launch {
                val saved = ImageStorageManager.importAndPersistImage(
                    context = context,
                    sourceUri = uri,
                    isStaffPhoto = true,
                    previousFilePathToCleanup = staffPhotoPath
                )
                if (saved != null) staffPhotoPath = saved
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { captured: Boolean ->
        val uri = pendingCameraUri
        if (captured && uri != null) {
            coroutineScope.launch {
                val saved = ImageStorageManager.importAndPersistImage(
                    context = context,
                    sourceUri = uri,
                    isStaffPhoto = true,
                    previousFilePathToCleanup = staffPhotoPath
                )
                if (saved != null) staffPhotoPath = saved
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        if (granted) {
            try {
                val (_, uri) = ImageStorageManager.createTempCameraCaptureUri(context)
                pendingCameraUri = uri
                cameraLauncher.launch(uri)
            } catch (e: Exception) {
                Toast.makeText(context, "Camera launch failed", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Camera permission denied. Choose from Gallery instead.", Toast.LENGTH_SHORT).show()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 700.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White)
                .testTag("dialog_add_staff_otp"),
            color = Color.White,
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Add Staff",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFF0F172A)
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF64748B))
                    }
                }

                // Stepper: 1 Details • 2 OTP Status • 3 Create Access
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StepPill(step = 1, title = "Details", isActive = currentStep == 1, isDone = currentStep > 1)
                    HorizontalDivider(modifier = Modifier.weight(1f).padding(horizontal = 4.dp), color = Color(0xFFCBD5E1))
                    StepPill(step = 2, title = "OTP Status", isActive = currentStep == 2, isDone = currentStep > 2)
                    HorizontalDivider(modifier = Modifier.weight(1f).padding(horizontal = 4.dp), color = Color(0xFFCBD5E1))
                    StepPill(step = 3, title = "Create Access", isActive = currentStep == 3, isDone = false)
                }

                when (currentStep) {
                    1 -> {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Optional Staff Photo Picker
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFEEF2FF))
                                        .clickable { showAddPhotoSheet = true }
                                        .testTag("staff_photo_picker_box"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (staffPhotoPath.isNotBlank()) {
                                        AsyncImage(
                                            model = java.io.File(staffPhotoPath),
                                            contentDescription = "Staff Photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.CameraAlt,
                                            contentDescription = "Add Staff Photo",
                                            tint = Color(0xFF4F46E5),
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (staffPhotoPath.isNotBlank()) "Staff Photo Attached" else "Add Staff Photo (Optional)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F172A)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = if (staffPhotoPath.isNotBlank()) "Tap to replace" else "Camera or Gallery",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFF4F46E5),
                                            modifier = Modifier.clickable { showAddPhotoSheet = true }
                                        )
                                        if (staffPhotoPath.isNotBlank()) {
                                            Text(
                                                text = "• Remove",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFFEF4444),
                                                modifier = Modifier.clickable {
                                                    ImageStorageManager.deletePersistedImage(staffPhotoPath)
                                                    staffPhotoPath = ""
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Step 1: Details
                            OutlinedTextField(
                                value = staffName,
                                onValueChange = {
                                    staffName = it
                                    errorMessage = null
                                },
                                label = { Text("Staff Name *") },
                                placeholder = { Text("e.g. Neha Kapoor") },
                                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = Color(0xFF64748B)) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_add_staff_name")
                            )

                            OutlinedTextField(
                                value = mobileNumber,
                                onValueChange = {
                                    mobileNumber = it
                                    errorMessage = null
                                },
                                label = { Text("Mobile Number *") },
                                placeholder = { Text("+91 98450 56789") },
                                leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null, tint = Color(0xFF64748B)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_add_staff_phone")
                            )

                            // Owner-Controlled Granular Role Template + Module Permissions Editor
                            AccessPermissionsEditor(
                                selectedRoleLabel = selectedRole,
                                roleTemplateOptions = listOf("Cashier", "Manager", "Accountant", "Attendee", "Owner"),
                                selectedPermissions = selectedPermissions,
                                onRoleTemplateSelected = { nextRole, replacePermissions ->
                                    selectedRole = nextRole
                                    if (replacePermissions) {
                                        selectedPermissions = MarkOsPermissionRegistry.defaultPermissionsForRoleName(nextRole)
                                    }
                                },
                                onPermissionsChanged = { nextPerms ->
                                    selectedPermissions = nextPerms
                                }
                            )
                        }

                        if (errorMessage != null) {
                            Text(text = errorMessage!!, color = Color(0xFFE11D48), style = MaterialTheme.typography.bodySmall)
                        }

                        Button(
                            onClick = {
                                if (staffName.isBlank()) {
                                    errorMessage = "Please enter staff name"
                                    return@Button
                                }
                                if (mobileNumber.isBlank()) {
                                    errorMessage = "Please enter mobile number"
                                    return@Button
                                }
                                currentStep = 2
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_send_staff_otp"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
                        ) {
                            Text("Continue", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    2 -> {
                        // Step 2: Honest Deferred OTP Status (No fake/simulated OTP codes)
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFEF3C7),
                            border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "OTP Authentication — Deferred (Later Update)",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = Color(0xFF92400E)
                                )
                                Text(
                                    text = "External SMS OTP gateway is not configured in this offline build. Proceed to Step 3 to assign a local 4-digit PIN for $staffName ($mobileNumber).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF78350F)
                                )
                            }
                        }

                        Button(
                            onClick = { currentStep = 3 },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_verify_staff_otp"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
                        ) {
                            Text("Proceed to Set PIN", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }

                    3 -> {
                        // Step 3: Create Access (Set 4-digit PIN)
                        Text(
                            text = "Set 4-Digit Access PIN",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF0F172A)
                        )

                        OutlinedTextField(
                            value = pin,
                            onValueChange = { if (it.length <= 4) pin = it },
                            label = { Text("4-Digit PIN") },
                            placeholder = { Text("••••") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("input_staff_pin")
                        )

                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { if (it.length <= 4) confirmPin = it },
                            label = { Text("Confirm PIN") },
                            placeholder = { Text("••••") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("input_staff_confirm_pin")
                        )

                        if (errorMessage != null) {
                            Text(text = errorMessage!!, color = Color(0xFFE11D48), style = MaterialTheme.typography.bodySmall)
                        }

                        Button(
                            onClick = {
                                if (pin.length < 4) {
                                    errorMessage = "Please enter a 4-digit PIN"
                                    return@Button
                                }
                                if (pin != confirmPin) {
                                    errorMessage = "PINs do not match"
                                    return@Button
                                }

                                val resolvedPerms = if (selectedRole.equals("Owner", ignoreCase = true)) {
                                    MarkOsPermission.ALL_KEYS
                                } else {
                                    MarkOsPermissionRegistry.resolveWithDependencies(selectedPermissions)
                                }

                                viewModel.addStaff(
                                    name = staffName.trim(),
                                    phone = mobileNumber.trim(),
                                    role = selectedRole,
                                    permissions = resolvedPerms.toList(),
                                    pin = pin,
                                    salary = 24000.0,
                                    photoUri = staffPhotoPath
                                )
                                viewModel.showCustomSnackbar("Staff member '$staffName' registered successfully!")
                                onDismiss()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("btn_save_staff_access"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
                        ) {
                            Text("Create Access & Save Staff", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }

    if (showAddPhotoSheet) {
        AddPhotoModalSheet(
            onTakePhoto = {
                showAddPhotoSheet = false
                val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                if (hasPerm) {
                    try {
                        val (_, uri) = ImageStorageManager.createTempCameraCaptureUri(context)
                        pendingCameraUri = uri
                        cameraLauncher.launch(uri)
                    } catch (e: Exception) {
                        Toast.makeText(context, "Camera launch failed", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            },
            onChooseFromGallery = {
                showAddPhotoSheet = false
                galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDismiss = { showAddPhotoSheet = false }
        )
    }
}

@Composable
private fun StepPill(step: Int, title: String, isActive: Boolean, isDone: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(
                    if (isDone) Color(0xFF16A34A)
                    else if (isActive) Color(0xFF4F46E5)
                    else Color(0xFFE2E8F0)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isDone) {
                Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            } else {
                Text(
                    text = "$step",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (isActive) Color.White else Color(0xFF64748B)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = if (isActive || isDone) Color(0xFF0F172A) else Color(0xFF94A3B8)
        )
    }
}

@Composable
private fun EditStaffPermissionsDialog(
    staff: StaffEntity,
    onSave: (newRole: String, permissions: Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedRole by remember(staff.id) { mutableStateOf(staff.role.ifBlank { "Cashier" }) }
    var selectedPermissions by remember(staff.id) {
        mutableStateOf(
            MarkOsPermissionRegistry.parseLocalStaffPermissionsJson(
                permissionsJson = staff.permissionsJson,
                roleName = staff.role
            )
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 700.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.White)
                .testTag("dialog_edit_staff_permissions"),
            color = Color.White,
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Edit Access & Permissions",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "${staff.name} • ${staff.phone.ifBlank { staff.role }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B)
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF64748B))
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AccessPermissionsEditor(
                        selectedRoleLabel = selectedRole,
                        roleTemplateOptions = listOf("Cashier", "Manager", "Accountant", "Attendee", "Owner"),
                        selectedPermissions = selectedPermissions,
                        onRoleTemplateSelected = { nextRole, replacePermissions ->
                            selectedRole = nextRole
                            if (replacePermissions) {
                                selectedPermissions = MarkOsPermissionRegistry.defaultPermissionsForRoleName(nextRole)
                            }
                        },
                        onPermissionsChanged = { nextPerms ->
                            selectedPermissions = nextPerms
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = {
                            val resolved = if (selectedRole.equals("Owner", ignoreCase = true)) {
                                MarkOsPermission.ALL_KEYS
                            } else {
                                MarkOsPermissionRegistry.resolveWithDependencies(selectedPermissions)
                            }
                            onSave(selectedRole, resolved)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_save_edited_staff_permissions"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4F46E5))
                    ) {
                        Text("Save Permissions", fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

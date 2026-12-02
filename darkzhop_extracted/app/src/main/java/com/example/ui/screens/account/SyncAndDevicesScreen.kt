package com.example.ui.screens.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.cloud.CloudAccountStatus
import com.example.data.cloud.CloudBackendTarget
import com.example.data.cloud.CloudBackupStatus
import com.example.data.cloud.CloudBusinessRegistrationDraft
import com.example.data.cloud.CloudConnectionState
import com.example.data.cloud.CloudConnectionUiState
import com.example.data.cloud.CloudDataSourceOrigin
import com.example.data.cloud.CloudDatabaseStatus
import com.example.data.cloud.CloudEmulatorSettings
import com.example.data.cloud.CloudUserPrivateContact
import com.example.data.cloud.CloudUserProfile
import com.example.data.cloud.DeviceSyncStatus
import com.example.data.cloud.LocalDatabaseStatus
import com.example.data.model.StoreSettingsEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.components.MarkOsElevatedCard
import com.example.ui.components.MarkOsElevationTokens
import com.example.ui.theme.LocalPosStrings
import com.example.ui.theme.PosLocalizedStrings

// Approved Mark OS visual palette for Sync & Devices
private val CloudIndigo = Color(0xFF4F46E5)
private val CloudDeepIndigo = Color(0xFF3730A3)
private val CloudNavy = Color(0xFF20283A)
private val CloudCanvas = Color(0xFFF5F6FA)
private val CloudPrimaryText = Color(0xFF161C2A)
private val CloudSecondaryText = Color(0xFF566277)
private val CloudDivider = Color(0xFFE5EAF2)
private val StatusGreenText = Color(0xFF065F46)
private val StatusGreenBg = Color(0xFFE9F6EF)
private val StatusAmberText = Color(0xFF92400E)
private val StatusAmberBg = Color(0xFFFEF3C7)
private val StatusRedText = Color(0xFFB91C1C)
private val StatusRedBg = Color(0xFFFEE2E2)
private val StatusIndigoText = Color(0xFF3730A3)
private val StatusIndigoBg = Color(0xFFEEF2FF)
private val StatusSlateText = Color(0xFF475569)
private val StatusSlateBg = Color(0xFFF1F5F9)

/**
 * Dedicated Account -> Sync & Devices screen implementing Phase 2D:
 * - Mark OS Cloud account connection card (native Google Sign-In & Sign-Out)
 * - Independent real-state Connection Status list (Local DB, Cloud Account, Cloud DB, Backup, Sync)
 * - Explicit profile creation/verification confirmation
 * - Local Device & Backup card preserving Sync Preference & local backup entry
 * - Debug-only non-sensitive diagnostics, synthetic 4-document business registration test,
 *   and explicit isolated emulator target switcher.
 */
@Composable
fun SyncAndDevicesScreen(
    uiState: CloudConnectionUiState,
    storeSettings: StoreSettingsEntity,
    syncPreferenceEnabled: Boolean,
    onToggleSyncPreference: (Boolean) -> Unit,
    onContinueWithGoogle: () -> Unit,
    onVerifyCloudDatabase: () -> Unit,
    onRequestCreateOrUpdateProfile: () -> Unit,
    onConfirmCreateOrUpdateProfile: (String, String?, String?) -> Unit,
    onDismissProfileConfirmDialog: () -> Unit,
    onOpenRegisterBusiness: () -> Unit,
    onDismissRegisterBusiness: () -> Unit,
    onConfirmRegisterBusiness: (CloudBusinessRegistrationDraft) -> Unit,
    onSelectActiveBusiness: (String) -> Unit,
    onSelectActiveOutlet: (String) -> Unit,
    onRetryLastAction: () -> Unit,
    onSignOut: () -> Unit,
    onOpenLocalBackup: () -> Unit,
    onRegisterSyntheticBusiness: () -> Unit,
    onConfigureDebugEmulator: (Boolean, String, Int, Int) -> Unit,
    modifier: Modifier = Modifier,
    onAcceptInvitation: (String) -> Unit = {},
    onRefreshInvitations: () -> Unit = {},
    onOpenTeamManagement: (() -> Unit)? = null,
    onSyncNow: () -> Unit = {},
    onRequestLocalToCloudImport: () -> Unit = {},
    onDismissLocalToCloudImport: () -> Unit = {},
    onConfirmLocalToCloudImport: () -> Unit = {}
) {
    val strings = LocalPosStrings.current
    val localStoreName = storeSettings.storeName
    val appLanguageCode = storeSettings.languageCode
    var showSyntheticBusinessConfirm by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(CloudCanvas),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .testTag("sync_and_devices_screen"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Mark OS Cloud Account Card (Phase 2D)
            item(key = "cloud_account_card") {
                MarkOsCloudAccountCard(
                    uiState = uiState,
                    strings = strings,
                    onContinueWithGoogle = onContinueWithGoogle,
                    onVerifyCloudDatabase = onVerifyCloudDatabase,
                    onRequestCreateOrUpdateProfile = onRequestCreateOrUpdateProfile,
                    onRetryLastAction = onRetryLastAction,
                    onSignOut = onSignOut
                )
            }

            // 1B. Pending Phone-Bound Staff Invitations (Phase 4B)
            if (uiState.isSignedIn && uiState.pendingInvitations.isNotEmpty()) {
                item(key = "pending_staff_invitations_card") {
                    PendingStaffInvitationsCard(
                        uiState = uiState,
                        onAcceptInvitation = onAcceptInvitation,
                        onRefreshInvitations = onRefreshInvitations
                    )
                }
            }

            // 2. Customer-Facing Cloud Business Account & Multi-Business Selector (Phase 3)
            if (uiState.isSignedIn) {
                item(key = "cloud_business_account_card") {
                    CloudBusinessAccountCard(
                        uiState = uiState,
                        localStoreName = localStoreName,
                        onOpenRegisterBusiness = onOpenRegisterBusiness,
                        onSelectBusiness = onSelectActiveBusiness,
                        onSelectOutlet = onSelectActiveOutlet,
                        onOpenTeamManagement = onOpenTeamManagement
                    )
                }
            }

            // 3. Independent Connection Status Section (Phase 2D Section 14 + Phase 5 live sync telemetry)
            item(key = "connection_status_card") {
                ConnectionStatusCard(
                    uiState = uiState,
                    strings = strings,
                    onSyncNow = onSyncNow
                )
            }

            // 4. Local Device, Identity Boundary, Owner Local-to-Cloud Import & Encrypted Backup Card
            item(key = "local_device_backup_card") {
                LocalDeviceAndBackupCard(
                    uiState = uiState,
                    localStoreName = localStoreName,
                    syncPreferenceEnabled = syncPreferenceEnabled,
                    onToggleSyncPreference = onToggleSyncPreference,
                    onOpenLocalBackup = onOpenLocalBackup,
                    onRequestLocalToCloudImport = onRequestLocalToCloudImport,
                    strings = strings
                )
            }

            // 5. Debug-Only Diagnostics, Synthetic Business Identity Preparation & Emulator Target
            if (BuildConfig.DEBUG) {
                item(key = "debug_dev_tools_card") {
                    DebugCloudDevelopmentCard(
                        uiState = uiState,
                        onOpenSyntheticBusinessConfirm = { showSyntheticBusinessConfirm = true },
                        onConfigureDebugEmulator = onConfigureDebugEmulator
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Explicit User Confirmation before Creating/Updating /users/{uid} & /users/{uid}/private/contact
    if (uiState.showProfileCreateConfirmDialog) {
        val account = uiState.authenticatedAccount
        val initialDisplayName = remember(uiState.userProfile?.displayName, account?.displayName, storeSettings.cashierName) {
            uiState.userProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: account?.displayName?.takeIf { it.isNotBlank() }
                ?: storeSettings.cashierName.takeIf { it.isNotBlank() && !it.equals("Owner", ignoreCase = true) }
                ?: "Mark OS User"
        }
        val initialPhone = remember(uiState.privateContact?.phone, storeSettings.storePhone) {
            uiState.privateContact?.phone?.takeIf { it.isNotBlank() }
                ?: storeSettings.storePhone.takeIf { it.isNotBlank() }
                ?: ""
        }
        var ownerDisplayName by remember(uiState.showProfileCreateConfirmDialog) {
            mutableStateOf(initialDisplayName)
        }
        var ownerPrivatePhone by remember(uiState.showProfileCreateConfirmDialog) {
            mutableStateOf(initialPhone)
        }

        AlertDialog(
            onDismissRequest = onDismissProfileConfirmDialog,
            title = {
                Text(
                    text = if (uiState.userProfileExistsOnServer == true) {
                        strings.refreshCloudProfile
                    } else {
                        strings.createCloudProfile
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = CloudPrimaryText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "This writes only your cloud user profile (/users/{uid}) and owner-only private contact (/users/{uid}/private/contact), then verifies it from the server.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = CloudSecondaryText
                    )
                    OutlinedTextField(
                        value = ownerDisplayName,
                        onValueChange = { ownerDisplayName = it.take(CloudUserProfile.MAX_DISPLAY_NAME_LENGTH) },
                        label = { Text("Owner / User Display Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_display_name_input")
                    )
                    OutlinedTextField(
                        value = ownerPrivatePhone,
                        onValueChange = { ownerPrivatePhone = it.take(CloudUserPrivateContact.MAX_PHONE_LENGTH) },
                        label = { Text("Private Contact Phone (Optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_private_phone_input")
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CloudCanvas,
                        border = BorderStroke(1.dp, CloudDivider)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            account?.email?.takeIf { it.isNotBlank() }?.let { email ->
                                Text(
                                    text = "Private Email: $email",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CloudSecondaryText
                                )
                            }
                            Text(
                                text = "Preferred Language: $appLanguageCode",
                                style = MaterialTheme.typography.bodySmall,
                                color = CloudSecondaryText
                            )
                            Text(
                                text = "Email and phone remain owner-only. Local Room POS data will NOT be uploaded.",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = CloudDeepIndigo
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onConfirmCreateOrUpdateProfile(
                            appLanguageCode,
                            ownerDisplayName.trim().takeIf { it.isNotEmpty() },
                            ownerPrivatePhone.trim().takeIf { it.isNotEmpty() }
                        )
                    },
                    enabled = ownerDisplayName.trim().isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = CloudIndigo),
                    modifier = Modifier.testTag("confirm_create_cloud_profile_button")
                ) {
                    Text(strings.confirm)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissProfileConfirmDialog) {
                    Text(strings.cancel, color = CloudSecondaryText)
                }
            },
            shape = RoundedCornerShape(16.dp)
        )
    }

    // Customer-Facing Business Registration Review & Confirmation Dialog (Phase 3.3)
    if (uiState.showBusinessRegistrationDialog) {
        val draft = uiState.businessRegistrationDraft
        if (draft != null) {
            CloudBusinessRegistrationDialog(
                initialDraft = draft,
                onDismiss = onDismissRegisterBusiness,
                onConfirmRegister = onConfirmRegisterBusiness
            )
        }
    }

    // Phase 8: Explicit Owner-Only Local-to-Cloud Import Confirmation Wizard Dialog
    if (uiState.showLocalToCloudImportDialog) {
        LocalToCloudImportDialog(
            uiState = uiState,
            onDismiss = onDismissLocalToCloudImport,
            onConfirmImport = onConfirmLocalToCloudImport
        )
    }

    // Debug-Only Synthetic 4-Document Atomic Business Registration Confirmation (Phase 2C Section 10)
    if (BuildConfig.DEBUG && showSyntheticBusinessConfirm) {
        AlertDialog(
            onDismissRequest = { showSyntheticBusinessConfirm = false },
            title = {
                Text(
                    text = "Test Atomic Business Identity",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = CloudPrimaryText
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Executes the Phase 1C four-document atomic WriteBatch using synthetic development metadata only:",
                        style = MaterialTheme.typography.bodySmall,
                        color = CloudSecondaryText
                    )
                    Text(
                        text = "1. /businesses/{businessId}\n2. /businesses/{businessId}/members/{uid}\n3. /businesses/{businessId}/outlets/{outletId}\n4. /users/{uid}/businessMemberships/{businessId}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = CloudPrimaryText
                    )
                    Text(
                        text = "No local Room store profile, products, sales, customers, or expenses will be read or uploaded.",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = CloudDeepIndigo
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSyntheticBusinessConfirm = false
                        onRegisterSyntheticBusiness()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CloudIndigo),
                    modifier = Modifier.testTag("confirm_synthetic_business_button")
                ) {
                    Text("Run Atomic Batch")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSyntheticBusinessConfirm = false }) {
                    Text(strings.cancel, color = CloudSecondaryText)
                }
            },
            shape = RoundedCornerShape(16.dp)
        )
    }
}

@Composable
private fun MarkOsCloudAccountCard(
    uiState: CloudConnectionUiState,
    strings: PosLocalizedStrings,
    onContinueWithGoogle: () -> Unit,
    onVerifyCloudDatabase: () -> Unit,
    onRequestCreateOrUpdateProfile: () -> Unit,
    onRetryLastAction: () -> Unit,
    onSignOut: () -> Unit
) {
    MarkOsElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mark_os_cloud_account_card"),
        elevation = MarkOsElevationTokens.HeroCardElevation
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Navy Mark OS Cloud Header Banner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(CloudNavy, Color(0xFF28334A))
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(CloudIndigo.copy(alpha = 0.28f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (uiState.isServerDatabaseVerified) {
                                Icons.Outlined.CloudDone
                            } else if (!uiState.isNetworkOnline && !uiState.backendTarget.isEmulator) {
                                Icons.Outlined.CloudOff
                            } else {
                                Icons.Outlined.Cloud
                            },
                            contentDescription = strings.markOsCloudTitle,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.markOsCloudTitle,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            ),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.markOsCloudSubtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = Color.White.copy(alpha = 0.82f)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val account = uiState.authenticatedAccount

                if (account == null) {
                    // Signed-Out State (Exact Phase 2D Section 13 wording)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountCircle,
                                contentDescription = strings.cloudAccountLabel,
                                tint = CloudSecondaryText,
                                modifier = Modifier.size(26.dp)
                            )
                            Column {
                                Text(
                                    text = strings.cloudAccountLabel,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp
                                    ),
                                    color = CloudPrimaryText
                                )
                                Text(
                                    text = strings.cloudNotSignedIn,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                    color = CloudSecondaryText,
                                    modifier = Modifier.testTag("cloud_account_signed_out_label")
                                )
                            }
                        }

                        OverallConnectionBadge(uiState.overallState, strings)
                    }

                    val canAttemptSignIn = !uiState.isAuthLoading &&
                        uiState.overallState != CloudConnectionState.CLOUD_CONFIGURATION_UNAVAILABLE

                    Button(
                        onClick = onContinueWithGoogle,
                        enabled = canAttemptSignIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("continue_with_google_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CloudIndigo,
                            contentColor = Color.White,
                            disabledContainerColor = CloudIndigo.copy(alpha = 0.45f),
                            disabledContentColor = Color.White.copy(alpha = 0.85f)
                        )
                    ) {
                        if (uiState.isAuthLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = strings.signingInWithGoogle,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.continueWithGoogle,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                        }
                    }
                } else {
                    // Authenticated Account Information (Genuine FirebaseUser data only)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(StatusIndigoBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (account.displayName ?: account.email ?: "M")
                                    .trim()
                                    .firstOrNull()
                                    ?.uppercaseChar()
                                    ?.toString() ?: "M",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = CloudDeepIndigo
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = account.displayName ?: strings.cloudAccountLabel,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                ),
                                color = CloudPrimaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("cloud_account_display_name")
                            )
                            if (!account.email.isNullOrBlank()) {
                                Text(
                                    text = account.email,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                    color = CloudSecondaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("cloud_account_email")
                                )
                            }
                            Text(
                                text = "Firebase UID: ${account.shortUidPreview}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CloudSecondaryText
                            )
                        }
                        OverallConnectionBadge(uiState.overallState, strings)
                    }

                    // Server-confirmed profile summary (never shown from cache!)
                    if (uiState.userProfile != null && uiState.userProfileDataOrigin == CloudDataSourceOrigin.SERVER) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusGreenBg,
                            border = BorderStroke(1.dp, StatusGreenText.copy(alpha = 0.2f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CloudDone,
                                    contentDescription = null,
                                    tint = StatusGreenText,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Server-confirmed Cloud Profile",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = StatusGreenText
                                    )
                                    Text(
                                        text = "${uiState.userProfile.displayName} • Language: ${uiState.userProfile.preferredLanguage.uppercase()} • Businesses: ${uiState.businessMemberships.size}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = StatusGreenText.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }

                    // Primary Firestore Verification & Profile Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onVerifyCloudDatabase,
                            enabled = !uiState.isDatabaseOperationInProgress,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("verify_cloud_database_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CloudIndigo,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            if (uiState.isDatabaseOperationInProgress) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.verifyCloudDatabase,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onRequestCreateOrUpdateProfile,
                            enabled = !uiState.isDatabaseOperationInProgress,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("create_or_refresh_profile_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CloudIndigo.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = if (uiState.userProfileExistsOnServer == true) {
                                    strings.refreshCloudProfile
                                } else {
                                    strings.createCloudProfile
                                },
                                color = CloudDeepIndigo,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Explicit Cloud Sign-Out Action
                    OutlinedButton(
                        onClick = onSignOut,
                        enabled = !uiState.isAuthLoading && !uiState.isDatabaseOperationInProgress,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("cloud_sign_out_button"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CloudDivider)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = strings.cloudSignOut,
                            tint = StatusRedText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.cloudSignOut,
                            color = StatusRedText,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp
                        )
                    }
                }

                // Actionable Status / Error / Retry Banner (honest, concise, zero sensitive leakage)
                if (!uiState.statusMessage.isNullOrBlank() || !uiState.actionGuidance.isNullOrBlank()) {
                    val isErrorBanner = uiState.lastError != null ||
                        uiState.overallState == CloudConnectionState.PERMISSION_DENIED ||
                        uiState.overallState == CloudConnectionState.CONFIGURATION_ERROR ||
                        uiState.overallState == CloudConnectionState.AUTHENTICATION_EXPIRED
                    val bannerBg = when {
                        uiState.overallState == CloudConnectionState.CLOUD_DATABASE_CONNECTION_VERIFIED -> StatusGreenBg
                        isErrorBanner -> StatusRedBg
                        else -> StatusIndigoBg
                    }
                    val bannerFg = when {
                        uiState.overallState == CloudConnectionState.CLOUD_DATABASE_CONNECTION_VERIFIED -> StatusGreenText
                        isErrorBanner -> StatusRedText
                        else -> StatusIndigoText
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = bannerBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("cloud_status_message_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            uiState.statusMessage?.let { msg ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isErrorBanner) Icons.Outlined.ErrorOutline else Icons.Outlined.Security,
                                        contentDescription = null,
                                        tint = bannerFg,
                                        modifier = Modifier
                                            .padding(top = 1.dp)
                                            .size(16.dp)
                                    )
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.Medium,
                                            fontSize = 12.5.sp
                                        ),
                                        color = bannerFg
                                    )
                                }
                            }
                            uiState.actionGuidance?.let { guide ->
                                Text(
                                    text = guide,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = bannerFg.copy(alpha = 0.88f)
                                )
                            }
                            if (uiState.canRetryLastFailure) {
                                TextButton(
                                    onClick = onRetryLastAction,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("cloud_retry_button")
                                ) {
                                    Text(
                                        text = strings.retry,
                                        color = bannerFg,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.5.sp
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
private fun ConnectionStatusCard(
    uiState: CloudConnectionUiState,
    strings: PosLocalizedStrings,
    onSyncNow: () -> Unit
) {
    MarkOsElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cloud_connection_status_card"),
        elevation = MarkOsElevationTokens.StandardCardElevation
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.connectionStatusTitle,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    color = CloudPrimaryText
                )
                if (uiState.isSignedIn && uiState.activeBusinessId != null && uiState.activeOutletId != null) {
                    TextButton(
                        onClick = onSyncNow,
                        enabled = !uiState.isManualSyncInProgress,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("cloud_sync_now_button")
                    ) {
                        if (uiState.isManualSyncInProgress) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = CloudIndigo
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Sync,
                                contentDescription = "Sync now",
                                tint = CloudIndigo,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = if (uiState.isManualSyncInProgress) "Syncing…" else "Sync Now",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CloudIndigo
                        )
                    }
                }
            }

            ConnectionStatusRow(
                icon = Icons.Outlined.Storage,
                label = strings.localDatabaseLabel,
                statusText = when (uiState.localDatabaseStatus) {
                    LocalDatabaseStatus.AVAILABLE -> strings.statusAvailable
                },
                badgeBg = StatusGreenBg,
                badgeFg = StatusGreenText,
                testTag = "status_local_database"
            )

            HorizontalDivider(color = CloudDivider, thickness = 0.75.dp)

            val (accountText, accountBg, accountFg) = when (uiState.cloudAccountStatus) {
                CloudAccountStatus.CONNECTED -> Triple(strings.statusConnected, StatusGreenBg, StatusGreenText)
                CloudAccountStatus.SIGNING_IN -> Triple(strings.signingInWithGoogle, StatusIndigoBg, StatusIndigoText)
                CloudAccountStatus.NOT_CONNECTED -> Triple(strings.statusNotConnected, StatusSlateBg, StatusSlateText)
                CloudAccountStatus.EXPIRED -> Triple(strings.statusAuthExpired, StatusAmberBg, StatusAmberText)
                CloudAccountStatus.CONFIGURATION_ERROR -> Triple(strings.statusConfigError, StatusRedBg, StatusRedText)
                CloudAccountStatus.UNAVAILABLE -> Triple(strings.statusUnavailable, StatusSlateBg, StatusSlateText)
            }
            ConnectionStatusRow(
                icon = Icons.Outlined.AccountCircle,
                label = strings.cloudAccountStatusLabel,
                statusText = accountText,
                badgeBg = accountBg,
                badgeFg = accountFg,
                testTag = "status_cloud_account"
            )

            HorizontalDivider(color = CloudDivider, thickness = 0.75.dp)

            val (dbText, dbBg, dbFg) = when (uiState.cloudDatabaseStatus) {
                CloudDatabaseStatus.VERIFIED -> Triple(strings.statusVerified, StatusGreenBg, StatusGreenText)
                CloudDatabaseStatus.CONNECTING -> Triple(strings.statusConnecting, StatusIndigoBg, StatusIndigoText)
                CloudDatabaseStatus.AWAITING_AUTHORIZATION -> Triple(strings.statusAwaitingAuthorization, StatusAmberBg, StatusAmberText)
                CloudDatabaseStatus.PERMISSION_DENIED -> Triple(strings.statusPermissionDenied, StatusRedBg, StatusRedText)
                CloudDatabaseStatus.OFFLINE -> Triple(strings.statusOffline, StatusAmberBg, StatusAmberText)
                CloudDatabaseStatus.SERVICE_UNAVAILABLE -> Triple(strings.statusServiceUnavailable, StatusRedBg, StatusRedText)
                CloudDatabaseStatus.CONFIGURATION_ERROR -> Triple(strings.statusConfigError, StatusRedBg, StatusRedText)
                CloudDatabaseStatus.UNAVAILABLE -> Triple(strings.statusUnavailable, StatusSlateBg, StatusSlateText)
            }
            ConnectionStatusRow(
                icon = Icons.Outlined.Cloud,
                label = strings.cloudDatabaseLabel,
                statusText = dbText,
                badgeBg = dbBg,
                badgeFg = dbFg,
                testTag = "status_cloud_database"
            )

            HorizontalDivider(color = CloudDivider, thickness = 0.75.dp)

            val (backupText, backupBg, backupFg) = when (uiState.cloudBackupStatus) {
                CloudBackupStatus.NOT_ENABLED -> Triple(strings.statusNotEnabled, StatusSlateBg, StatusSlateText)
                CloudBackupStatus.SYNCING -> Triple("Syncing…", StatusIndigoBg, StatusIndigoText)
                CloudBackupStatus.PENDING_CHANGES -> Triple(
                    "Pending (${uiState.pendingUnsyncedChangesCount})",
                    StatusAmberBg,
                    StatusAmberText
                )
                CloudBackupStatus.OFFLINE_QUEUED -> Triple(
                    "Queued Offline (${uiState.pendingUnsyncedChangesCount})",
                    StatusAmberBg,
                    StatusAmberText
                )
                CloudBackupStatus.SYNC_ERROR -> Triple(
                    "Sync Error (${uiState.failedSyncChangesCount})",
                    StatusRedBg,
                    StatusRedText
                )
                CloudBackupStatus.SYNCED -> Triple(
                    if (uiState.syncedRecordsCount > 0) "Synced (${uiState.syncedRecordsCount})" else "Synced",
                    StatusGreenBg,
                    StatusGreenText
                )
            }
            ConnectionStatusRow(
                icon = Icons.Outlined.Backup,
                label = strings.cloudBackupLabel,
                statusText = backupText,
                badgeBg = backupBg,
                badgeFg = backupFg,
                testTag = "status_cloud_backup"
            )

            HorizontalDivider(color = CloudDivider, thickness = 0.75.dp)

            val (syncText, syncBg, syncFg) = when (uiState.deviceSyncStatus) {
                DeviceSyncStatus.NOT_ENABLED -> Triple(strings.statusNotEnabled, StatusSlateBg, StatusSlateText)
                DeviceSyncStatus.CONNECTING -> Triple(strings.statusConnecting, StatusIndigoBg, StatusIndigoText)
                DeviceSyncStatus.REALTIME_ACTIVE -> Triple("Real-Time Active", StatusGreenBg, StatusGreenText)
                DeviceSyncStatus.OFFLINE -> Triple(strings.statusOffline, StatusAmberBg, StatusAmberText)
                DeviceSyncStatus.PAUSED_PERMISSION -> Triple("Paused (Permission)", StatusRedBg, StatusRedText)
                DeviceSyncStatus.ERROR -> Triple("Sync Error", StatusRedBg, StatusRedText)
            }
            ConnectionStatusRow(
                icon = Icons.Outlined.Devices,
                label = strings.deviceSyncLabel,
                statusText = syncText,
                badgeBg = syncBg,
                badgeFg = syncFg,
                testTag = "status_device_sync"
            )

            if (uiState.lastSyncedEpochMs != null || !uiState.syncStatusDetail.isNullOrBlank()) {
                val formattedTime = uiState.lastSyncedEpochMs?.let { ts ->
                    SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(ts))
                }
                val summaryLine = buildString {
                    if (formattedTime != null) append("Last server sync: $formattedTime")
                    if (!uiState.syncStatusDetail.isNullOrBlank()) {
                        if (isNotEmpty()) append(" • ")
                        append(uiState.syncStatusDetail)
                    }
                }
                Text(
                    text = summaryLine,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                    color = CloudSecondaryText,
                    modifier = Modifier.testTag("cloud_sync_summary_text")
                )
            }
        }
    }
}

@Composable
private fun ConnectionStatusRow(
    icon: ImageVector,
    label: String,
    statusText: String,
    badgeBg: Color,
    badgeFg: Color,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = CloudSecondaryText,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 13.5.sp
            ),
            color = CloudPrimaryText,
            modifier = Modifier.weight(1f)
        )
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = badgeBg
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp
                ),
                color = badgeFg,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun LocalDeviceAndBackupCard(
    uiState: CloudConnectionUiState,
    localStoreName: String,
    syncPreferenceEnabled: Boolean,
    onToggleSyncPreference: (Boolean) -> Unit,
    onOpenLocalBackup: () -> Unit,
    onRequestLocalToCloudImport: () -> Unit,
    strings: PosLocalizedStrings
) {
    MarkOsElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        elevation = MarkOsElevationTokens.StandardCardElevation
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = strings.localDeviceAndBackupTitle,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                color = CloudPrimaryText
            )

            // Local POS store identity separation notice
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CloudCanvas,
                border = BorderStroke(1.dp, CloudDivider)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Storefront,
                        contentDescription = null,
                        tint = CloudDeepIndigo,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Local Store: ${localStoreName.ifBlank { "My POS Store" }}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            ),
                            color = CloudPrimaryText
                        )
                        Text(
                            text = "Offline-first Room database stays authoritative on this device. Signing into a cloud account never auto-uploads local store records.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = CloudSecondaryText
                        )
                    }
                }
            }

            //Sync Preference Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Sync,
                    contentDescription = null,
                    tint = CloudSecondaryText,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Multi-Device Cloud Sync",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.5.sp
                        ),
                        color = CloudPrimaryText
                    )
                    Text(
                        text = if (syncPreferenceEnabled) {
                            "Automatic cloud sync enabled for active workspace"
                        } else {
                            "Paused on this device (local queue active)"
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = CloudSecondaryText
                    )
                }
                Switch(
                    checked = syncPreferenceEnabled,
                    onCheckedChange = onToggleSyncPreference,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = CloudIndigo
                    ),
                    modifier = Modifier.testTag("sync_switch")
                )
            }

            // Phase 8: Explicit Owner-Only Local-to-Cloud Import Wizard Entry
            if (uiState.isSignedIn && uiState.isOwnerOfActiveBusiness && !uiState.activeBusinessId.isNullOrBlank()) {
                HorizontalDivider(color = CloudDivider, thickness = 0.75.dp)

                uiState.lastLocalImportResult?.let { res ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StatusGreenBg,
                        border = BorderStroke(1.dp, StatusGreenText.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = "Last import: ${res.newlyImportedCount} newly imported, ${res.skippedAlreadyImportedCount} already present (${res.outboxQueuedCount} queued for cloud sync).",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            color = StatusGreenText,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp)
                                .testTag("local_to_cloud_import_summary_banner")
                        )
                    }
                }

                OutlinedButton(
                    onClick = onRequestLocalToCloudImport,
                    enabled = !uiState.isImportingLocalData,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("open_local_to_cloud_import_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CloudIndigo.copy(alpha = 0.45f))
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Backup,
                        contentDescription = "Import Local Store Data to Cloud",
                        tint = CloudIndigo,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (uiState.isImportingLocalData) {
                            "Importing Local Data…"
                        } else {
                            "Import Local Store Data to Cloud (Owner)"
                        },
                        color = CloudDeepIndigo,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    )
                }
            }

            HorizontalDivider(color = CloudDivider, thickness = 0.75.dp)

            // Preserved Local Encrypted Backup access
            OutlinedButton(
                onClick = onOpenLocalBackup,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("open_local_backup_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CloudDivider)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = strings.openEncryptedLocalBackup,
                    tint = CloudDeepIndigo,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.openEncryptedLocalBackup,
                    color = CloudPrimaryText,
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.5.sp
                )
            }
        }
    }
}

@Composable
private fun LocalToCloudImportDialog(
    uiState: CloudConnectionUiState,
    onDismiss: () -> Unit,
    onConfirmImport: () -> Unit
) {
    val preview = uiState.localImportPreview
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("local_to_cloud_import_dialog"),
        title = {
            Text(
                text = "Import Local Store Data to Cloud",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = CloudPrimaryText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Explicitly copy pre-cloud records from this device's Local-Only Room database into your active cloud workspace (${uiState.activeBusinessDisplayTitle.ifBlank { "Active Business" }}).",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = CloudSecondaryText
                )

                if (preview == null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = CloudIndigo
                        )
                        Text(
                            text = "Inspecting local store database…",
                            style = MaterialTheme.typography.bodySmall,
                            color = CloudPrimaryText
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = CloudCanvas,
                        border = BorderStroke(1.dp, CloudDivider)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Source: ${preview.sourceLocalStoreName} → Target: ${preview.targetCloudBusinessName}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = CloudDeepIndigo
                            )
                            Text(
                                text = "• Catalogue: ${preview.categoriesCount} categories, ${preview.productsCount} products, ${preview.variantsCount} variants, ${preview.rawMaterialsCount} raw materials",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = CloudPrimaryText
                            )
                            Text(
                                text = "• Sales & Credit: ${preview.salesCount} bills, ${preview.customersCount} customers, ${preview.customerPaymentsCount} payments, ${preview.salesReturnsCount} returns",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = CloudPrimaryText
                            )
                            Text(
                                text = "• Procurement & Expenses: ${preview.purchasesAndExpensesCount} invoices/expenses, ${preview.expenseVendorsCount} vendors, ${preview.expensePaymentsCount} settlements",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = CloudPrimaryText
                            )
                            Text(
                                text = "• Team, Cash & Loyalty: ${preview.staffCount} staff, ${preview.cashSessionsCount} cash sessions, ${preview.loyaltyTransactionsCount} loyalty entries",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = CloudPrimaryText
                            )
                            HorizontalDivider(color = CloudDivider, thickness = 0.75.dp)
                            Text(
                                text = "Total eligible: ${preview.totalEligibleRecords} • Already imported: ${preview.alreadyImportedRecords} • Remaining to import: ${preview.remainingToImportCount}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = CloudPrimaryText
                            )
                        }
                    }
                }

                Text(
                    text = "Safe & Idempotent: Local printer/Bluetooth hardware settings and device-only file URIs are excluded. Running import again skips already-imported records with zero duplicates.",
                    style = MaterialTheme.typography.labelSmall,
                    color = CloudSecondaryText
                )

                uiState.localImportError?.takeIf { it.isNotBlank() }?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = StatusRedText
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirmImport,
                enabled = !uiState.isImportingLocalData && (preview == null || preview.hasAnyLocalDataToImport),
                colors = ButtonDefaults.buttonColors(containerColor = CloudIndigo),
                modifier = Modifier.testTag("confirm_local_to_cloud_import_button")
            ) {
                Text(
                    text = if (uiState.isImportingLocalData) "Importing…" else "Confirm & Import to Cloud"
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !uiState.isImportingLocalData
            ) {
                Text("Cancel", color = CloudSecondaryText)
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
private fun DebugCloudDevelopmentCard(
    uiState: CloudConnectionUiState,
    onOpenSyntheticBusinessConfirm: () -> Unit,
    onConfigureDebugEmulator: (Boolean, String, Int, Int) -> Unit
) {
    val diag = uiState.diagnostics
    var hostInput by remember(uiState.emulatorSettings.host) {
        mutableStateOf(uiState.emulatorSettings.host)
    }
    var authPortInput by remember(uiState.emulatorSettings.authPort) {
        mutableStateOf(uiState.emulatorSettings.authPort.toString())
    }
    var firestorePortInput by remember(uiState.emulatorSettings.firestorePort) {
        mutableStateOf(uiState.emulatorSettings.firestorePort.toString())
    }

    MarkOsElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("debug_cloud_diagnostics_card"),
        elevation = MarkOsElevationTokens.LowLiftElevation,
        border = BorderStroke(1.dp, CloudIndigo.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Development Diagnostics (Debug Only)",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    color = CloudDeepIndigo
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (uiState.backendTarget.isEmulator) StatusAmberBg else StatusIndigoBg
                ) {
                    Text(
                        text = if (uiState.backendTarget.isEmulator) "EMULATOR" else "LIVE DEV",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (uiState.backendTarget.isEmulator) StatusAmberText else StatusIndigoText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Non-sensitive technical diagnostics only (zero tokens/credentials/PII)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                DiagnosticRow("Environment", diag.environmentLabel)
                DiagnosticRow("Project ID", diag.projectId ?: "Not configured")
                DiagnosticRow("Firestore DB", "${diag.firestoreDatabaseId ?: "—"} (${diag.region ?: "—"})")
                DiagnosticRow("State", uiState.overallState.name)
                DiagnosticRow("Data Origin", diag.dataSourceOrigin.name)
                diag.lastOperation?.let { DiagnosticRow("Last Operation", it) }
                diag.lastErrorCode?.let { DiagnosticRow("Last Error Code", it) }
            }

            HorizontalDivider(color = CloudDivider, thickness = 0.75.dp)

            // Synthetic 4-document Atomic Business Identity Test Action (never auto-run)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Atomic Business Identity Contract (Synthetic Dev Test)",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = CloudPrimaryText
                )
                uiState.syntheticBusinessDraft?.let { draft ->
                    Text(
                        text = "Draft ID: ${draft.businessId} / ${draft.outletId}\n${draft.statusMessage.orEmpty()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CloudSecondaryText
                    )
                }
                OutlinedButton(
                    onClick = onOpenSyntheticBusinessConfirm,
                    enabled = uiState.isSignedIn && !uiState.isDatabaseOperationInProgress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("synthetic_business_register_button"),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CloudIndigo.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "Test 4-Doc Atomic Business Registration",
                        color = CloudDeepIndigo,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }
            }

            HorizontalDivider(color = CloudDivider, thickness = 0.75.dp)

            // Explicit Isolated Debug Emulator Switch (Phase 2E Section 17)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Use Local Firebase Emulator Suite",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = CloudPrimaryText
                    )
                    Text(
                        text = "Isolated debug app instance. Never sends emulator data to live Firebase.",
                        style = MaterialTheme.typography.labelSmall,
                        color = CloudSecondaryText
                    )
                }
                Switch(
                    checked = uiState.backendTarget == CloudBackendTarget.LOCAL_EMULATOR_DEBUG,
                    onCheckedChange = { enableEmulator ->
                        val parsedAuth = authPortInput.toIntOrNull()
                            ?: CloudEmulatorSettings.DEFAULT_AUTH_EMULATOR_PORT
                        val parsedFs = firestorePortInput.toIntOrNull()
                            ?: CloudEmulatorSettings.DEFAULT_FIRESTORE_EMULATOR_PORT
                        onConfigureDebugEmulator(enableEmulator, hostInput, parsedAuth, parsedFs)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = CloudIndigo
                    ),
                    modifier = Modifier.testTag("debug_emulator_switch")
                )
            }

            if (uiState.backendTarget == CloudBackendTarget.LOCAL_EMULATOR_DEBUG) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = hostInput,
                        onValueChange = { hostInput = it },
                        label = { Text("Host", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = authPortInput,
                        onValueChange = { authPortInput = it.filter(Char::isDigit).take(5) },
                        label = { Text("Auth", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.9f)
                    )
                    OutlinedTextField(
                        value = firestorePortInput,
                        onValueChange = { firestorePortInput = it.filter(Char::isDigit).take(5) },
                        label = { Text("DB", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.9f)
                    )
                }
                TextButton(
                    onClick = {
                        val parsedAuth = authPortInput.toIntOrNull()
                            ?: CloudEmulatorSettings.DEFAULT_AUTH_EMULATOR_PORT
                        val parsedFs = firestorePortInput.toIntOrNull()
                            ?: CloudEmulatorSettings.DEFAULT_FIRESTORE_EMULATOR_PORT
                        onConfigureDebugEmulator(true, hostInput, parsedAuth, parsedFs)
                    },
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text("Apply Emulator Host/Ports", color = CloudIndigo, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = CloudSecondaryText
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = CloudPrimaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun OverallConnectionBadge(
    state: CloudConnectionState,
    strings: PosLocalizedStrings
) {
    val (label, bg, fg) = when (state) {
        CloudConnectionState.CLOUD_DATABASE_CONNECTION_VERIFIED ->
            Triple(strings.statusVerified, StatusGreenBg, StatusGreenText)
        CloudConnectionState.AUTHENTICATION_IN_PROGRESS,
        CloudConnectionState.CLOUD_CONNECTION_IN_PROGRESS ->
            Triple(strings.statusConnecting, StatusIndigoBg, StatusIndigoText)
        CloudConnectionState.AUTHENTICATED,
        CloudConnectionState.DATABASE_AUTHORIZATION_PENDING ->
            Triple(strings.statusAwaitingAuthorization, StatusAmberBg, StatusAmberText)
        CloudConnectionState.PERMISSION_DENIED ->
            Triple(strings.statusPermissionDenied, StatusRedBg, StatusRedText)
        CloudConnectionState.AUTHENTICATION_EXPIRED ->
            Triple(strings.statusAuthExpired, StatusAmberBg, StatusAmberText)
        CloudConnectionState.OFFLINE ->
            Triple(strings.statusOffline, StatusAmberBg, StatusAmberText)
        CloudConnectionState.CLOUD_SERVICE_UNAVAILABLE ->
            Triple(strings.statusServiceUnavailable, StatusRedBg, StatusRedText)
        CloudConnectionState.CONFIGURATION_ERROR ->
            Triple(strings.statusConfigError, StatusRedBg, StatusRedText)
        CloudConnectionState.CLOUD_CONFIGURATION_UNAVAILABLE ->
            Triple(strings.statusUnavailable, StatusSlateBg, StatusSlateText)
        CloudConnectionState.CONFIGURED_NOT_AUTHENTICATED ->
            Triple(strings.statusNotConnected, StatusSlateBg, StatusSlateText)
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        modifier = Modifier.testTag("cloud_overall_status_badge")
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp
            ),
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cloud.CloudBusinessInvitation
import com.example.data.cloud.CloudBusinessMember
import com.example.data.cloud.CloudBusinessRole
import com.example.data.cloud.CloudConnectionUiState
import com.example.data.cloud.CloudInvitationStatus
import com.example.data.cloud.CloudMembershipStatus
import com.example.data.cloud.CloudOutlet
import com.example.data.cloud.CloudOutletScope
import com.example.data.cloud.PhoneNumberNormalizer
import com.example.ui.viewmodel.CloudConnectionViewModel

private val TeamIndigo = Color(0xFF4F46E5)
private val TeamDeepIndigo = Color(0xFF3730A3)
private val TeamPrimary = Color(0xFF0F172A)
private val TeamSecondary = Color(0xFF64748B)
private val TeamBorder = Color(0xFFE2E8F0)
private val TeamGreenBg = Color(0xFFECFDF5)
private val TeamGreenText = Color(0xFF065F46)
private val TeamAmberBg = Color(0xFFFEF3C7)
private val TeamAmberText = Color(0xFF92400E)
private val TeamRedBg = Color(0xFFFEE2E2)
private val TeamRedText = Color(0xFFB91C1C)

/**
 * Phase 4B Cloud Team Access & Phone-Bound Staff Invitation tab rendered inside ManageStaffDialog.
 * Strictly separated from local Cash Share / `StaffEntity` POS attendants.
 */
@Composable
fun CloudTeamAccessTabContent(
    cloudUiState: CloudConnectionUiState,
    cloudViewModel: CloudConnectionViewModel,
    modifier: Modifier = Modifier
) {
    val isOwner = cloudUiState.isOwnerOfActiveBusiness
    val canManage = cloudUiState.canManageTeamAccess
    val outlets = cloudUiState.activeBusinessOutlets
    val members = cloudUiState.businessMembers
    val sentInvitations = cloudUiState.sentInvitations
    val pendingSent = sentInvitations.filter { it.status == CloudInvitationStatus.PENDING.name }
    val historyInvites = sentInvitations.filter { it.status != CloudInvitationStatus.PENDING.name }

    var showInviteDialog by remember { mutableStateOf(false) }
    var editingMember by remember { mutableStateOf<CloudBusinessMember?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("cloud_team_access_tab"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Active Business + RBAC Summary & Actions
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = Color.White,
            border = BorderStroke(1.dp, TeamBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = cloudUiState.activeBusinessDisplayTitle.ifBlank { "Active Cloud Business" },
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = TeamPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Your cloud role: ${cloudUiState.activeRole?.name ?: "MEMBER"}",
                            fontSize = 12.sp,
                            color = TeamSecondary
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (canManage) {
                            OutlinedButton(
                                onClick = { cloudViewModel.refreshBusinessTeamAccess() },
                                enabled = !cloudUiState.isLoadingTeamAccess,
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .testTag("btn_refresh_cloud_team")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = "Refresh Team",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (isOwner) {
                            Button(
                                onClick = {
                                    cloudViewModel.clearTeamAccessMessages()
                                    showInviteDialog = true
                                },
                                enabled = !cloudUiState.isSubmittingTeamAction,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = TeamIndigo),
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .testTag("btn_open_invite_cloud_staff")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Invite Staff", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                        }
                    }
                }

                if (!isOwner) {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFF1F5F9)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = TeamSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Only the business OWNER can send phone invitations or edit staff permissions.",
                                fontSize = 12.sp,
                                color = TeamSecondary
                            )
                        }
                    }
                }
            }
        }

        cloudUiState.teamAccessError?.let { err ->
            Surface(shape = RoundedCornerShape(10.dp), color = TeamRedBg) {
                Text(
                    text = err,
                    color = TeamRedText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                )
            }
        }
        cloudUiState.teamAccessFeedback?.let { msg ->
            Surface(shape = RoundedCornerShape(10.dp), color = TeamGreenBg) {
                Text(
                    text = msg,
                    color = TeamGreenText,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                )
            }
        }

        if (cloudUiState.isLoadingTeamAccess && members.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = TeamIndigo)
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Section 1: Pending Invitations
                if (pendingSent.isNotEmpty()) {
                    item(key = "header_pending_invites") {
                        Text(
                            text = "Pending Invitations (${pendingSent.size})",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp,
                            color = TeamPrimary
                        )
                    }
                    items(pendingSent, key = { "inv_${it.invitationId}" }) { inv ->
                        SentInvitationCard(
                            invitation = inv,
                            isOwner = isOwner,
                            isSubmitting = cloudUiState.isSubmittingTeamAction,
                            onRevoke = { cloudViewModel.revokePendingInvitation(inv.invitationId) }
                        )
                    }
                }

                // Section 2: Authorized Cloud Members
                item(key = "header_cloud_members") {
                    Text(
                        text = "Authorized Cloud Team (${members.size})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.5.sp,
                        color = TeamPrimary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                if (members.isEmpty()) {
                    item(key = "empty_cloud_members") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, TeamBorder)
                        ) {
                            Text(
                                text = if (canManage) {
                                    "No team members loaded yet. Tap Invite Staff to add managers, cashiers, or accountants."
                                } else {
                                    "Team roster is visible to Owners and Managers."
                                },
                                fontSize = 13.sp,
                                color = TeamSecondary,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(members, key = { "mem_${it.userId}" }) { member ->
                        CloudMemberRowCard(
                            member = member,
                            currentUid = cloudUiState.authenticatedAccount?.uid.orEmpty(),
                            outlets = outlets,
                            isOwner = isOwner,
                            isSubmitting = cloudUiState.isSubmittingTeamAction,
                            onEditAccess = { editingMember = member },
                            onToggleRevoke = {
                                val targetStatus = if (member.status == CloudMembershipStatus.REVOKED.name) {
                                    CloudMembershipStatus.ACTIVE
                                } else {
                                    CloudMembershipStatus.REVOKED
                                }
                                cloudViewModel.updateStaffMemberAccess(
                                    memberUid = member.userId,
                                    newRole = CloudBusinessRole.parseOrDefault(member.role),
                                    newOutletScope = CloudOutletScope.parseOrDefault(member.outletScope),
                                    newAssignedOutletIds = member.assignedOutletIds,
                                    newStatus = targetStatus
                                )
                            }
                        )
                    }
                }

                if (historyInvites.isNotEmpty()) {
                    item(key = "header_past_invites") {
                        Text(
                            text = "Past Invitations (${historyInvites.size})",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.5.sp,
                            color = TeamSecondary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(historyInvites, key = { "hist_${it.invitationId}" }) { inv ->
                        SentInvitationCard(
                            invitation = inv,
                            isOwner = false,
                            isSubmitting = false,
                            onRevoke = {}
                        )
                    }
                }
            }
        }
    }

    if (showInviteDialog) {
        InviteCloudStaffDialog(
            outlets = outlets,
            defaultOutletId = cloudUiState.activeOutletId,
            onDismiss = { showInviteDialog = false },
            onSendInvite = { name, phone, role, scope, outletIds, permissions, customized ->
                cloudViewModel.sendStaffInvitation(
                    invitedName = name,
                    rawPhoneInput = phone,
                    role = role,
                    outletScope = scope,
                    assignedOutletIds = outletIds,
                    permissions = permissions,
                    permissionsCustomized = customized
                )
                showInviteDialog = false
            }
        )
    }

    editingMember?.let { target ->
        EditCloudMemberAccessDialog(
            member = target,
            outlets = outlets,
            onDismiss = { editingMember = null },
            onSave = { role, scope, outletIds, status, permissions, customized ->
                cloudViewModel.updateStaffMemberAccess(
                    memberUid = target.userId,
                    newRole = role,
                    newOutletScope = scope,
                    newAssignedOutletIds = outletIds,
                    newStatus = status,
                    newPermissions = permissions,
                    permissionsCustomized = customized
                )
                editingMember = null
            }
        )
    }
}

@Composable
private fun SentInvitationCard(
    invitation: CloudBusinessInvitation,
    isOwner: Boolean,
    isSubmitting: Boolean,
    onRevoke: () -> Unit
) {
    val isPending = invitation.status == CloudInvitationStatus.PENDING.name
    val isAccepted = invitation.status == CloudInvitationStatus.ACCEPTED.name
    val badgeBg = when {
        isPending -> TeamAmberBg
        isAccepted -> TeamGreenBg
        else -> Color(0xFFF1F5F9)
    }
    val badgeText = when {
        isPending -> TeamAmberText
        isAccepted -> TeamGreenText
        else -> TeamSecondary
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, TeamBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sent_invite_card_${invitation.invitationId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Badge,
                contentDescription = null,
                tint = TeamDeepIndigo,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${invitation.invitedName} • ${PhoneNumberNormalizer.formatForDisplay(invitation.invitedPhoneE164)}",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    color = TeamPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val scopeLabel = if (invitation.outletScope == CloudOutletScope.ALL_OUTLETS.name) {
                    "All Outlets"
                } else {
                    "${invitation.assignedOutletIds.size} Assigned Outlet${if (invitation.assignedOutletIds.size == 1) "" else "s"}"
                }
                val permSummary = if (invitation.permissionsCustomized || invitation.permissions.isNotEmpty()) {
                    " • ${invitation.permissions.size} custom perms"
                } else {
                    ""
                }
                Text(
                    text = "${invitation.role} • $scopeLabel$permSummary",
                    fontSize = 12.sp,
                    color = TeamSecondary
                )
            }

            Surface(shape = RoundedCornerShape(999.dp), color = badgeBg) {
                Text(
                    text = invitation.status,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            if (isOwner && isPending) {
                TextButton(
                    onClick = onRevoke,
                    enabled = !isSubmitting,
                    modifier = Modifier.testTag("revoke_invite_${invitation.invitationId}")
                ) {
                    Text("Cancel", color = TeamRedText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun CloudMemberRowCard(
    member: CloudBusinessMember,
    currentUid: String,
    outlets: List<CloudOutlet>,
    isOwner: Boolean,
    isSubmitting: Boolean,
    onEditAccess: () -> Unit,
    onToggleRevoke: () -> Unit
) {
    val isSelf = member.userId == currentUid
    val isMemberOwner = member.role == CloudBusinessRole.OWNER.name
    val isRevoked = member.status == CloudMembershipStatus.REVOKED.name
    val uidPreview = if (member.userId.length <= 12) member.userId else "${member.userId.take(6)}...${member.userId.takeLast(4)}"
    val outletNames = if (member.outletScope == CloudOutletScope.ALL_OUTLETS.name) {
        "All Outlets"
    } else {
        val matched = outlets.filter { it.outletId in member.assignedOutletIds }.map { it.code.ifBlank { it.name } }
        if (matched.isNotEmpty()) matched.joinToString(", ") else "${member.assignedOutletIds.size} Outlet(s)"
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.White,
        border = BorderStroke(1.dp, if (isRevoked) TeamRedBg else TeamBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("cloud_member_card_${member.userId}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val memberRoleEnum = CloudBusinessRole.parseOrDefault(member.role)
            val effectiveCount = com.example.data.model.MarkOsPermissionRegistry.effectivePermissionsForCloudMember(
                role = memberRoleEnum,
                storedPermissions = member.permissions,
                permissionsCustomized = member.permissionsCustomized
            ).size

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isSelf) "You ($uidPreview)" else "Member $uidPreview",
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = TeamPrimary
                    )
                    Text(
                        text = if (isMemberOwner) {
                            "Scope: All Outlets • Full Owner Access"
                        } else if (member.permissionsCustomized) {
                            "Scope: $outletNames • $effectiveCount Custom Permissions"
                        } else {
                            "Scope: $outletNames • $effectiveCount Template Permissions"
                        },
                        fontSize = 12.sp,
                        color = TeamSecondary
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFEEF2FF)
                    ) {
                        Text(
                            text = member.role,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = TeamDeepIndigo,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isRevoked) TeamRedBg else TeamGreenBg
                    ) {
                        Text(
                            text = member.status,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isRevoked) TeamRedText else TeamGreenText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (isOwner && !isSelf && !isMemberOwner) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onEditAccess,
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .testTag("edit_member_${member.userId}")
                    ) {
                        Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Edit Access & Permissions", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onToggleRevoke,
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .heightIn(min = 42.dp)
                            .testTag("toggle_revoke_member_${member.userId}")
                    ) {
                        Icon(
                            imageVector = if (isRevoked) Icons.Outlined.Restore else Icons.Outlined.Block,
                            contentDescription = null,
                            tint = if (isRevoked) TeamGreenText else TeamRedText,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isRevoked) "Restore" else "Suspend",
                            color = if (isRevoked) TeamGreenText else TeamRedText,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InviteCloudStaffDialog(
    outlets: List<CloudOutlet>,
    defaultOutletId: String?,
    onDismiss: () -> Unit,
    onSendInvite: (
        String,
        String,
        CloudBusinessRole,
        CloudOutletScope,
        List<String>,
        List<String>,
        Boolean
    ) -> Unit
) {
    var invitedName by remember { mutableStateOf("") }
    var rawPhone by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(CloudBusinessRole.CASHIER) }
    var selectedPermissions by remember {
        mutableStateOf(
            com.example.data.model.MarkOsPermissionRegistry.defaultPermissionsForRole(CloudBusinessRole.CASHIER)
        )
    }
    var selectedScope by remember { mutableStateOf(CloudOutletScope.ASSIGNED_OUTLETS) }
    var selectedOutletIds by remember {
        mutableStateOf(
            listOfNotNull(defaultOutletId ?: outlets.firstOrNull()?.outletId).toSet()
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    val roleLabels = remember { listOf("MANAGER", "CASHIER", "ACCOUNTANT") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.PersonAdd, contentDescription = null, tint = TeamIndigo)
                Text("Invite Staff & Permissions", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Only a user who signs in and verifies this exact mobile number can accept this invitation with the permissions below.",
                    fontSize = 12.sp,
                    color = TeamSecondary
                )

                OutlinedTextField(
                    value = invitedName,
                    onValueChange = {
                        invitedName = it.take(80)
                        validationError = null
                    },
                    label = { Text("Staff Member Name *") },
                    placeholder = { Text("e.g. Rohan Kumar") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invite_staff_name_input")
                )

                OutlinedTextField(
                    value = rawPhone,
                    onValueChange = { raw ->
                        rawPhone = raw.filter { it.isDigit() || it == '+' || it == ' ' }.take(15)
                        validationError = null
                    },
                    label = { Text("Mobile Number (+91 or E.164) *") },
                    placeholder = { Text("98765 43210") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("invite_staff_phone_input")
                )

                Text("Outlet Access Scope *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TeamPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedScope == CloudOutletScope.ASSIGNED_OUTLETS,
                        onClick = { selectedScope = CloudOutletScope.ASSIGNED_OUTLETS },
                        label = { Text("Assigned Outlets", fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = selectedScope == CloudOutletScope.ALL_OUTLETS,
                        onClick = { selectedScope = CloudOutletScope.ALL_OUTLETS },
                        label = { Text("All Outlets", fontSize = 12.sp) }
                    )
                }

                if (selectedScope == CloudOutletScope.ASSIGNED_OUTLETS && outlets.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        outlets.forEach { outlet ->
                            val checked = outlet.outletId in selectedOutletIds
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedOutletIds = if (checked) {
                                            selectedOutletIds - outlet.outletId
                                        } else {
                                            selectedOutletIds + outlet.outletId
                                        }
                                    }
                                    .padding(vertical = 2.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedOutletIds = if (isChecked) {
                                            selectedOutletIds + outlet.outletId
                                        } else {
                                            selectedOutletIds - outlet.outletId
                                        }
                                    }
                                )
                                Icon(Icons.Outlined.Storefront, contentDescription = null, modifier = Modifier.size(16.dp), tint = TeamSecondary)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("${outlet.name} (${outlet.code})", fontSize = 13.sp, color = TeamPrimary)
                            }
                        }
                    }
                }

                HorizontalDivider(color = TeamBorder)

                AccessPermissionsEditor(
                    selectedRoleLabel = selectedRole.name,
                    roleTemplateOptions = roleLabels,
                    selectedPermissions = selectedPermissions,
                    onRoleTemplateSelected = { roleLabel, replacePerms ->
                        val parsed = CloudBusinessRole.parseOrDefault(roleLabel)
                        selectedRole = parsed
                        if (replacePerms) {
                            selectedPermissions = com.example.data.model.MarkOsPermissionRegistry.defaultPermissionsForRole(parsed)
                        }
                    },
                    onPermissionsChanged = { next ->
                        selectedPermissions = next
                    }
                )

                validationError?.let { err ->
                    Text(err, color = TeamRedText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = invitedName.trim()
                    val normalizedPhone = PhoneNumberNormalizer.normalizeToE164(rawPhone)
                    when {
                        cleanName.length < 2 -> validationError = "Enter staff name (at least 2 characters)."
                        normalizedPhone == null -> validationError = PhoneNumberNormalizer.validateIndianMobileInput(rawPhone)
                            ?: "Enter a valid mobile number."
                        selectedScope == CloudOutletScope.ASSIGNED_OUTLETS && selectedOutletIds.isEmpty() ->
                            validationError = "Select at least one outlet."
                        else -> {
                            val resolvedPerms = com.example.data.model.MarkOsPermissionRegistry
                                .resolveWithDependencies(selectedPermissions)
                                .sorted()
                            val isCustom = resolvedPerms.toSet() !=
                                com.example.data.model.MarkOsPermissionRegistry.defaultPermissionsForRole(selectedRole)
                            onSendInvite(
                                cleanName,
                                normalizedPhone,
                                selectedRole,
                                selectedScope,
                                if (selectedScope == CloudOutletScope.ALL_OUTLETS) emptyList() else selectedOutletIds.toList(),
                                resolvedPerms,
                                isCustom
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = TeamIndigo),
                modifier = Modifier.testTag("confirm_send_cloud_invite")
            ) {
                Text("Send Invite")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TeamSecondary) }
        }
    )
}

@Composable
private fun EditCloudMemberAccessDialog(
    member: CloudBusinessMember,
    outlets: List<CloudOutlet>,
    onDismiss: () -> Unit,
    onSave: (
        CloudBusinessRole,
        CloudOutletScope,
        List<String>,
        CloudMembershipStatus,
        List<String>,
        Boolean
    ) -> Unit
) {
    val initialRole = remember(member.userId) { CloudBusinessRole.parseOrDefault(member.role) }
    var role by remember(member.userId) { mutableStateOf(initialRole) }
    var selectedPermissions by remember(member.userId, member.permissions, member.permissionsCustomized) {
        mutableStateOf(
            com.example.data.model.MarkOsPermissionRegistry.effectivePermissionsForCloudMember(
                role = initialRole,
                storedPermissions = member.permissions,
                permissionsCustomized = member.permissionsCustomized
            )
        )
    }
    var scope by remember(member.userId) { mutableStateOf(CloudOutletScope.parseOrDefault(member.outletScope)) }
    var assignedIds by remember(member.userId) {
        mutableStateOf(
            member.assignedOutletIds.toSet().ifEmpty {
                outlets.firstOrNull()?.outletId?.let { setOf(it) } ?: emptySet()
            }
        )
    }
    var status by remember(member.userId) { mutableStateOf(CloudMembershipStatus.parseOrDefault(member.status)) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val roleLabels = remember { listOf("MANAGER", "CASHIER", "ACCOUNTANT") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Access & Permissions", fontWeight = FontWeight.Bold, fontSize = 17.sp) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Outlet Scope", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TeamPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = scope == CloudOutletScope.ASSIGNED_OUTLETS,
                        onClick = { scope = CloudOutletScope.ASSIGNED_OUTLETS },
                        label = { Text("Assigned Outlets", fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = scope == CloudOutletScope.ALL_OUTLETS,
                        onClick = { scope = CloudOutletScope.ALL_OUTLETS },
                        label = { Text("All Outlets", fontSize = 12.sp) }
                    )
                }

                if (scope == CloudOutletScope.ASSIGNED_OUTLETS && outlets.isNotEmpty()) {
                    outlets.forEach { outlet ->
                        val checked = outlet.outletId in assignedIds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    assignedIds = if (checked) assignedIds - outlet.outletId else assignedIds + outlet.outletId
                                }
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    assignedIds = if (isChecked) assignedIds + outlet.outletId else assignedIds - outlet.outletId
                                }
                            )
                            Text("${outlet.name} (${outlet.code})", fontSize = 13.sp)
                        }
                    }
                }

                HorizontalDivider(color = TeamBorder)
                Text("Access Status", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = TeamPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = status == CloudMembershipStatus.ACTIVE,
                        onClick = { status = CloudMembershipStatus.ACTIVE },
                        label = { Text("ACTIVE", fontSize = 12.sp) }
                    )
                    FilterChip(
                        selected = status == CloudMembershipStatus.REVOKED,
                        onClick = { status = CloudMembershipStatus.REVOKED },
                        label = { Text("REVOKED", fontSize = 12.sp) }
                    )
                }

                HorizontalDivider(color = TeamBorder)

                AccessPermissionsEditor(
                    selectedRoleLabel = role.name,
                    roleTemplateOptions = roleLabels,
                    selectedPermissions = selectedPermissions,
                    onRoleTemplateSelected = { roleLabel, replacePerms ->
                        val parsed = CloudBusinessRole.parseOrDefault(roleLabel)
                        role = parsed
                        if (replacePerms) {
                            selectedPermissions = com.example.data.model.MarkOsPermissionRegistry.defaultPermissionsForRole(parsed)
                        }
                    },
                    onPermissionsChanged = { next ->
                        selectedPermissions = next
                    }
                )

                validationError?.let {
                    Text(it, color = TeamRedText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (scope == CloudOutletScope.ASSIGNED_OUTLETS && assignedIds.isEmpty()) {
                        validationError = "Select at least one outlet."
                    } else {
                        val resolvedPerms = com.example.data.model.MarkOsPermissionRegistry
                            .resolveWithDependencies(selectedPermissions)
                            .sorted()
                        val isCustom = resolvedPerms.toSet() !=
                            com.example.data.model.MarkOsPermissionRegistry.defaultPermissionsForRole(role)
                        onSave(
                            role,
                            scope,
                            if (scope == CloudOutletScope.ALL_OUTLETS) emptyList() else assignedIds.toList(),
                            status,
                            resolvedPerms,
                            isCustom
                        )
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = TeamIndigo),
                modifier = Modifier.testTag("confirm_edit_member_access")
            ) {
                Text("Save Permissions")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TeamSecondary) }
        }
    )
}

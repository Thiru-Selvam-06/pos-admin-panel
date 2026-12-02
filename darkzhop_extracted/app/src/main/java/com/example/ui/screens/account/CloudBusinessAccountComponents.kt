package com.example.ui.screens.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.data.cloud.CloudBusiness
import com.example.data.cloud.CloudBusinessRegistrationDraft
import com.example.data.cloud.CloudConnectionUiState
import com.example.data.cloud.CloudUserBusinessMembershipIndex
import com.example.ui.components.MarkOsElevatedCard
import com.example.ui.components.MarkOsElevationTokens

private val BizIndigo = Color(0xFF4F46E5)
private val BizDeepIndigo = Color(0xFF3730A3)
private val BizCanvas = Color(0xFFF5F6FA)
private val BizPrimaryText = Color(0xFF161C2A)
private val BizSecondaryText = Color(0xFF566277)
private val BizDivider = Color(0xFFE5EAF2)
private val BizGreenBg = Color(0xFFE9F6EF)
private val BizGreenText = Color(0xFF065F46)
private val BizAmberBg = Color(0xFFFEF3C7)
private val BizAmberText = Color(0xFF92400E)
private val BizIndigoBg = Color(0xFFEEF2FF)

/**
 * Customer-facing Phase 3 Cloud Business Account card displayed in `Account -> Sync & Devices`
 * once the merchant is signed in with Google.
 *
 * Supports:
 * - New merchant / local-only merchant linking: pre-filled Business Registration CTA.
 * - Returning merchant with 1 business: active business & outlet summary.
 * - Returning merchant with multiple businesses: clean active business switcher & outlet selector.
 */
@Composable
fun CloudBusinessAccountCard(
    uiState: CloudConnectionUiState,
    localStoreName: String,
    onOpenRegisterBusiness: () -> Unit,
    onSelectBusiness: (String) -> Unit,
    onSelectOutlet: (String) -> Unit,
    onOpenTeamManagement: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (!uiState.isSignedIn) return

    val activeMemberships = uiState.activeMemberships
    val activeMembership = uiState.activeMembership
    val activeBusiness = uiState.activeBusiness
    val activeOutlets = uiState.activeBusinessOutlets
    val activeOutlet = uiState.activeOutlet
    var showBusinessSwitcher by remember(activeMemberships.size, uiState.activeBusinessId) {
        mutableStateOf(uiState.needsBusinessSelection)
    }

    MarkOsElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("cloud_business_account_card"),
        elevation = MarkOsElevationTokens.StandardCardElevation
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Business,
                        contentDescription = "Cloud Business Account",
                        tint = BizDeepIndigo,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Cloud Business Account",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = BizPrimaryText
                    )
                }

                if (activeMembership != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = BizGreenBg
                    ) {
                        Text(
                            text = activeMembership.role,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = BizGreenText,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                } else if (activeMemberships.size > 1) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = BizAmberBg
                    ) {
                        Text(
                            text = "${activeMemberships.size} Businesses",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = BizAmberText,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (uiState.isRegisteringBusiness || uiState.isLoadingBusinessContext) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = BizIndigo
                    )
                    Text(
                        text = if (uiState.isRegisteringBusiness) {
                            "Registering your business atomically in Mark OS Cloud..."
                        } else {
                            "Loading authorized business and outlets from server..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = BizSecondaryText
                    )
                }
            }

            when {
                // Case 1: Authenticated merchant has no active cloud business yet
                activeMemberships.isEmpty() -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BizCanvas,
                        border = BorderStroke(1.dp, BizDivider)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "No cloud business registered yet",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                ),
                                color = BizPrimaryText
                            )
                            Text(
                                text = "Register \"${localStoreName.ifBlank { "My Store" }}\" or a new business to establish your Mark OS Cloud business identity with OWNER access. Your local products, bills, and customer records stay strictly on this device.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                color = BizSecondaryText
                            )
                        }
                    }

                    Button(
                        onClick = onOpenRegisterBusiness,
                        enabled = !uiState.isDatabaseOperationInProgress && !uiState.isRegisteringBusiness,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("register_cloud_business_button"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BizIndigo)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddBusiness,
                            contentDescription = "Register Business in Cloud",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Register Business in Cloud",
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                    }
                }

                // Case 2: Returning merchant has 1+ active memberships
                else -> {
                    if (activeMembership != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = BizIndigoBg.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, BizIndigo.copy(alpha = 0.2f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = activeBusiness?.displayName
                                        ?.ifBlank { activeMembership.businessDisplayName }
                                        ?: activeMembership.businessDisplayName,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp
                                    ),
                                    color = BizPrimaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitleParts = buildList {
                                    activeBusiness?.businessType?.takeIf { it.isNotBlank() }?.let { add(it) }
                                    activeBusiness?.gstin?.takeIf { it.isNotBlank() }?.let { add("GSTIN: $it") }
                                    activeBusiness?.currencyCode?.takeIf { it.isNotBlank() }?.let { add(it) }
                                }
                                if (subtitleParts.isNotEmpty()) {
                                    Text(
                                        text = subtitleParts.joinToString(" • "),
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                        color = BizSecondaryText
                                    )
                                }
                                activeOutlet?.let { outlet ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Storefront,
                                            contentDescription = "Active Outlet",
                                            tint = BizDeepIndigo,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Active Outlet: ${outlet.name} (${outlet.code})",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = BizDeepIndigo
                                        )
                                    }
                                }
                            }
                        }
                    } else if (uiState.needsBusinessSelection) {
                        Text(
                            text = "Select the business you want to activate on this device:",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = BizAmberText
                        )
                    }

                    // Outlet Selector when the active business has multiple authorized outlets
                    if (activeOutlets.size > 1) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Authorized Outlets",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = BizSecondaryText
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                activeOutlets.forEach { outlet ->
                                    val selected = outlet.outletId == (activeOutlet?.outletId)
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectOutlet(outlet.outletId) },
                                        label = {
                                            Text(
                                                text = "${outlet.name} (${outlet.code})",
                                                maxLines = 1
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = BizIndigoBg,
                                            selectedLabelColor = BizDeepIndigo
                                        ),
                                        modifier = Modifier.testTag("select_outlet_${outlet.outletId}")
                                    )
                                }
                            }
                        }
                    }

                    // Multi-business selection / switcher
                    if (activeMemberships.size > 1 && showBusinessSwitcher) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Your Cloud Businesses (${activeMemberships.size})",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = BizSecondaryText
                            )
                            activeMemberships.forEach { membership ->
                                BusinessMembershipSelectionRow(
                                    membership = membership,
                                    isSelected = membership.businessId == uiState.activeBusinessId,
                                    onSelect = {
                                        onSelectBusiness(membership.businessId)
                                        showBusinessSwitcher = false
                                    }
                                )
                            }
                        }
                    }

                    // Actions row: Switch Business (when >1) + Register Another Business
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (activeMemberships.size > 1) {
                            OutlinedButton(
                                onClick = { showBusinessSwitcher = !showBusinessSwitcher },
                                enabled = !uiState.isDatabaseOperationInProgress && !uiState.isRegisteringBusiness,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("toggle_business_switcher_button"),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, BizIndigo.copy(alpha = 0.45f))
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SwapHoriz,
                                    contentDescription = "Switch Business",
                                    tint = BizDeepIndigo,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (showBusinessSwitcher) "Hide List" else "Switch Business",
                                    color = BizDeepIndigo,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp,
                                    maxLines = 1
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenRegisterBusiness,
                            enabled = !uiState.isDatabaseOperationInProgress && !uiState.isRegisteringBusiness,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("register_another_business_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BizDivider)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddBusiness,
                                contentDescription = "Register New Business",
                                tint = BizPrimaryText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "New Business",
                                color = BizPrimaryText,
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp,
                                maxLines = 1
                            )
                        }
                    }

                    if (onOpenTeamManagement != null && uiState.canManageTeamAccess) {
                        OutlinedButton(
                            onClick = onOpenTeamManagement,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("cloud_card_team_access_button"),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BizIndigo.copy(alpha = 0.35f))
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Group,
                                contentDescription = "Team & Cloud Invitations",
                                tint = BizDeepIndigo,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Manage Team & Staff Invitations (${uiState.businessMembers.size})",
                                color = BizDeepIndigo,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Displays pending phone-bound staff invitations inside `Account -> Sync & Devices` so even
 * existing merchants or signed-in users can accept new store invitations atomically without
 * overwriting any existing business ownership.
 */
@Composable
fun PendingStaffInvitationsCard(
    uiState: CloudConnectionUiState,
    onAcceptInvitation: (String) -> Unit,
    onRefreshInvitations: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!uiState.isSignedIn) return
    val pending = uiState.pendingInvitations
    if (pending.isEmpty() && uiState.teamAccessFeedback == null && uiState.teamAccessError == null) {
        return
    }

    MarkOsElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sync_pending_invitations_card"),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Badge,
                        contentDescription = "Pending Staff Invitations",
                        tint = BizDeepIndigo,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Staff Invitations (${pending.size})",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = BizPrimaryText
                    )
                }
                TextButton(
                    onClick = onRefreshInvitations,
                    enabled = !uiState.isLoadingTeamAccess && !uiState.isSubmittingTeamAction,
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Refresh Invitations",
                        tint = BizDeepIndigo,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Refresh", color = BizDeepIndigo, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            uiState.teamAccessError?.let { err ->
                Surface(shape = RoundedCornerShape(8.dp), color = Color(0xFFFEE2E2)) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB91C1C),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    )
                }
            }
            uiState.teamAccessFeedback?.let { msg ->
                Surface(shape = RoundedCornerShape(8.dp), color = BizGreenBg) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodySmall,
                        color = BizGreenText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp)
                    )
                }
            }

            pending.forEach { invite ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BizIndigoBg.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, BizIndigo.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = invite.businessDisplayName,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp,
                                    color = BizPrimaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val scopeDesc = if (invite.outletScope == "ALL_OUTLETS") {
                                    "All Outlets"
                                } else {
                                    "${invite.assignedOutletIds.size} Assigned Outlet${if (invite.assignedOutletIds.size == 1) "" else "s"}"
                                }
                                Text(
                                    text = "Invited as ${invite.invitedName} • $scopeDesc",
                                    fontSize = 12.sp,
                                    color = BizSecondaryText
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = BizIndigo
                            ) {
                                Text(
                                    text = invite.role,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        Button(
                            onClick = { onAcceptInvitation(invite.invitationId) },
                            enabled = !uiState.isSubmittingTeamAction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("sync_accept_invite_${invite.invitationId}"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BizIndigo)
                        ) {
                            if (uiState.isSubmittingTeamAction) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Accepting...", fontWeight = FontWeight.SemiBold)
                            } else {
                                Text("Accept & Join Business", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BusinessMembershipSelectionRow(
    membership: CloudUserBusinessMembershipIndex,
    isSelected: Boolean,
    onSelect: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (isSelected) BizIndigoBg else BizCanvas,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) BizIndigo else BizDivider
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onSelect)
            .testTag("select_business_${membership.businessId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = membership.businessDisplayName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp
                    ),
                    color = BizPrimaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Role: ${membership.role}",
                    style = MaterialTheme.typography.labelSmall,
                    color = BizSecondaryText
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = "Selected business",
                    tint = BizIndigo,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

/**
 * Customer-facing Business Registration review & confirmation modal (Phase 3.3).
 * Pre-filled from existing local StoreSettingsEntity, strictly validated against `firestore.rules`,
 * and explicitly confirms that local Room POS records are NOT uploaded automatically.
 */
@Composable
fun CloudBusinessRegistrationDialog(
    initialDraft: CloudBusinessRegistrationDraft,
    onDismiss: () -> Unit,
    onConfirmRegister: (CloudBusinessRegistrationDraft) -> Unit
) {
    var businessName by remember(initialDraft.businessId) { mutableStateOf(initialDraft.displayName) }
    var legalName by remember(initialDraft.businessId) { mutableStateOf(initialDraft.legalName.orEmpty()) }
    var businessType by remember(initialDraft.businessId) { mutableStateOf(initialDraft.businessType.orEmpty()) }
    var gstin by remember(initialDraft.businessId) { mutableStateOf(initialDraft.gstin.orEmpty()) }
    var businessPhone by remember(initialDraft.businessId) { mutableStateOf(initialDraft.businessPhone.orEmpty()) }
    var businessEmail by remember(initialDraft.businessId) { mutableStateOf(initialDraft.businessEmail.orEmpty()) }
    var businessAddress by remember(initialDraft.businessId) { mutableStateOf(initialDraft.businessAddress.orEmpty()) }
    var outletName by remember(initialDraft.businessId) { mutableStateOf(initialDraft.primaryOutletName) }
    var outletCode by remember(initialDraft.businessId) { mutableStateOf(initialDraft.primaryOutletCode) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Register Business in Cloud",
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = BizPrimaryText
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Review your store details pre-filled from this device. Confirming creates your cloud business, OWNER membership, and primary outlet atomically.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = BizSecondaryText
                )

                OutlinedTextField(
                    value = businessName,
                    onValueChange = {
                        businessName = it.take(100)
                        validationError = null
                    },
                    label = { Text("Business / Store Name *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_business_name_input")
                )

                // Quick Business Type chips + custom field
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Business Type (Optional)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = BizSecondaryText
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CloudBusinessRegistrationDraft.SUGGESTED_BUSINESS_TYPES.forEach { typeOption ->
                            FilterChip(
                                selected = businessType.equals(typeOption, ignoreCase = true),
                                onClick = {
                                    businessType = if (businessType.equals(typeOption, ignoreCase = true)) {
                                        ""
                                    } else {
                                        typeOption
                                    }
                                },
                                label = { Text(typeOption, fontSize = 12.sp) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = legalName,
                    onValueChange = { legalName = it.take(140) },
                    label = { Text("Legal Business Name (Optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_legal_name_input")
                )

                OutlinedTextField(
                    value = gstin,
                    onValueChange = { gstin = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(15) },
                    label = { Text("GSTIN / Tax ID (Optional, max 15)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_gstin_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = businessPhone,
                        onValueChange = { businessPhone = it.take(CloudBusiness.MAX_BUSINESS_PHONE_LENGTH) },
                        label = { Text("Phone") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("reg_business_phone_input")
                    )
                    OutlinedTextField(
                        value = outletCode,
                        onValueChange = {
                            outletCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' }.take(24)
                            validationError = null
                        },
                        label = { Text("Outlet Code *") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(0.8f)
                            .testTag("reg_outlet_code_input")
                    )
                }

                OutlinedTextField(
                    value = businessEmail,
                    onValueChange = { businessEmail = it.take(CloudBusiness.MAX_BUSINESS_EMAIL_LENGTH) },
                    label = { Text("Business Email (Optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_business_email_input")
                )

                OutlinedTextField(
                    value = businessAddress,
                    onValueChange = { businessAddress = it.take(CloudBusiness.MAX_BUSINESS_ADDRESS_LENGTH) },
                    label = { Text("Business Address (Optional)") },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_business_address_input")
                )

                OutlinedTextField(
                    value = outletName,
                    onValueChange = {
                        outletName = it.take(100)
                        validationError = null
                    },
                    label = { Text("Primary Outlet Name *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reg_outlet_name_input")
                )

                validationError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = Color(0xFFB91C1C)
                    )
                }

                HorizontalDivider(color = BizDivider, thickness = 0.75.dp)

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = BizCanvas,
                    border = BorderStroke(1.dp, BizDivider)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = BizDeepIndigo,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Only this business profile and primary outlet are registered in Firestore. Your local products, bills, customers, and financial records will NOT be uploaded.",
                            style = MaterialTheme.typography.labelSmall,
                            color = BizDeepIndigo
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedName = businessName.trim()
                    val trimmedOutletName = outletName.trim()
                    val trimmedOutletCode = outletCode.trim().uppercase()
                    when {
                        trimmedName.isEmpty() -> validationError = "Please enter your business or store name."
                        trimmedOutletName.isEmpty() -> validationError = "Please enter your primary outlet name."
                        trimmedOutletCode.isEmpty() -> validationError = "Please enter an outlet code (e.g. MAIN)."
                        else -> {
                            val cleanGstin = gstin.trim().uppercase().takeIf { it.isNotEmpty() }
                            val inferredStateCode = cleanGstin
                                ?.take(2)
                                ?.takeIf { it.length == 2 && it.all(Char::isDigit) }
                                ?: initialDraft.primaryOutletStateCode
                            onConfirmRegister(
                                initialDraft.copy(
                                    displayName = trimmedName,
                                    legalName = legalName.trim().takeIf { it.isNotEmpty() },
                                    gstin = cleanGstin,
                                    businessType = businessType.trim().takeIf { it.isNotEmpty() },
                                    businessPhone = businessPhone.trim().takeIf { it.isNotEmpty() },
                                    businessEmail = businessEmail.trim().takeIf { it.isNotEmpty() },
                                    businessAddress = businessAddress.trim().takeIf { it.isNotEmpty() },
                                    primaryOutletName = trimmedOutletName,
                                    primaryOutletCode = trimmedOutletCode,
                                    primaryOutletStateCode = inferredStateCode
                                )
                            )
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BizIndigo),
                modifier = Modifier.testTag("confirm_register_business_button")
            ) {
                Text("Confirm & Register")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = BizSecondaryText)
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

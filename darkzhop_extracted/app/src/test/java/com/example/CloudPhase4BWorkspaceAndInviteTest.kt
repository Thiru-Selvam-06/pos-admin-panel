package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.AuthenticatedCloudAccount
import com.example.data.cloud.CloudAppSessionMode
import com.example.data.cloud.CloudBusiness
import com.example.data.cloud.CloudBusinessInvitation
import com.example.data.cloud.CloudBusinessMember
import com.example.data.cloud.CloudBusinessRole
import com.example.data.cloud.CloudConnectionUiState
import com.example.data.cloud.CloudInvitationStatus
import com.example.data.cloud.CloudMembershipStatus
import com.example.data.cloud.CloudOutletScope
import com.example.data.cloud.CloudStaffInviteDraft
import com.example.data.cloud.CloudTeamAccessRepository
import com.example.data.cloud.CloudUserBusinessMembershipIndex
import com.example.data.local.PosDatabase
import com.example.data.model.ProductEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CloudPhase4BWorkspaceAndInviteTest {

    @After
    fun tearDown() {
        PosDatabase.closeInactiveDatabasesExcept("__none__")
    }

    @Test
    fun validateAndBuildInvitePayload_enforcesPhoneE164NonOwnerRoleAndOutletScope() {
        val validAllOutlets = CloudTeamAccessRepository.validateAndBuildInvitePayload(
            inviterUid = "owner_uid_1",
            draft = CloudStaffInviteDraft(
                businessId = "biz_alpha",
                businessDisplayName = "Alpha Bakery",
                ownerUserId = "owner_uid_1",
                invitedName = "Rohan Sharma",
                rawPhoneInput = "98765 43210",
                role = CloudBusinessRole.MANAGER,
                outletScope = CloudOutletScope.ALL_OUTLETS,
                assignedOutletIds = listOf("out_1")
            ),
            invitationId = "inv_fixed_01"
        )
        assertTrue(validAllOutlets.isSuccess)
        val payload = validAllOutlets.getOrThrow()
        assertEquals("+919876543210", payload.normalizedPhoneE164)
        assertEquals("Rohan Sharma", payload.cleanedName)
        assertEquals(CloudBusinessRole.MANAGER, payload.role)
        assertEquals(CloudOutletScope.ALL_OUTLETS, payload.outletScope)
        // ALL_OUTLETS must clear assignedOutletIds so Firestore rule parity stays exact
        assertTrue(payload.assignedOutletIds.isEmpty())
        assertEquals(emptyList<String>(), payload.documentMap["assignedOutletIds"])
        assertEquals("PENDING", payload.documentMap["status"])

        val validAssignedOutlets = CloudTeamAccessRepository.validateAndBuildInvitePayload(
            inviterUid = "owner_uid_1",
            draft = CloudStaffInviteDraft(
                businessId = "biz_alpha",
                businessDisplayName = "Alpha Bakery",
                ownerUserId = "owner_uid_1",
                invitedName = "Priya Nair",
                rawPhoneInput = "+91 98765 00002",
                role = CloudBusinessRole.CASHIER,
                outletScope = CloudOutletScope.ASSIGNED_OUTLETS,
                assignedOutletIds = listOf("out_main", "out_kiosk", "out_main")
            ),
            invitationId = "inv_fixed_02"
        )
        assertTrue(validAssignedOutlets.isSuccess)
        assertEquals(listOf("out_main", "out_kiosk"), validAssignedOutlets.getOrThrow().assignedOutletIds)

        // Reject OWNER role escalation
        val ownerRoleAttempt = CloudTeamAccessRepository.validateAndBuildInvitePayload(
            inviterUid = "owner_uid_1",
            draft = CloudStaffInviteDraft(
                businessId = "biz_alpha",
                businessDisplayName = "Alpha Bakery",
                ownerUserId = "owner_uid_1",
                invitedName = "Bad Escalation",
                rawPhoneInput = "9876543210",
                role = CloudBusinessRole.OWNER,
                outletScope = CloudOutletScope.ALL_OUTLETS,
                assignedOutletIds = emptyList()
            )
        )
        assertTrue(ownerRoleAttempt.isFailure)

        // Reject ASSIGNED_OUTLETS without any selected outlet
        val missingAssignedOutlets = CloudTeamAccessRepository.validateAndBuildInvitePayload(
            inviterUid = "owner_uid_1",
            draft = CloudStaffInviteDraft(
                businessId = "biz_alpha",
                businessDisplayName = "Alpha Bakery",
                ownerUserId = "owner_uid_1",
                invitedName = "Asha",
                rawPhoneInput = "9876543210",
                role = CloudBusinessRole.CASHIER,
                outletScope = CloudOutletScope.ASSIGNED_OUTLETS,
                assignedOutletIds = emptyList()
            )
        )
        assertTrue(missingAssignedOutlets.isFailure)

        // Reject invalid mobile number and short name
        val invalidPhone = CloudTeamAccessRepository.validateAndBuildInvitePayload(
            inviterUid = "owner_uid_1",
            draft = CloudStaffInviteDraft(
                businessId = "biz_alpha",
                businessDisplayName = "Alpha Bakery",
                ownerUserId = "owner_uid_1",
                invitedName = "Asha",
                rawPhoneInput = "12345",
                role = CloudBusinessRole.ACCOUNTANT,
                outletScope = CloudOutletScope.ALL_OUTLETS,
                assignedOutletIds = emptyList()
            )
        )
        assertTrue(invalidPhone.isFailure)

        val shortName = CloudTeamAccessRepository.validateAndBuildInvitePayload(
            inviterUid = "owner_uid_1",
            draft = CloudStaffInviteDraft(
                businessId = "biz_alpha",
                businessDisplayName = "Alpha Bakery",
                ownerUserId = "owner_uid_1",
                invitedName = "A",
                rawPhoneInput = "9876543210",
                role = CloudBusinessRole.ACCOUNTANT,
                outletScope = CloudOutletScope.ALL_OUTLETS,
                assignedOutletIds = emptyList()
            )
        )
        assertTrue(shortName.isFailure)
    }

    @Test
    fun posDatabase_isolatesLocalModeAuthGateAccountsBusinessesAndOutlets() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()

        val localScope = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.LOCAL_ONLY,
            uid = null,
            businessId = null,
            outletId = null
        )
        val authGateScope = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTH_REQUIRED,
            uid = "uid_1",
            businessId = "biz_a",
            outletId = "out_a"
        )
        val uid1BizAOutA = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_1",
            businessId = "biz_a",
            outletId = "out_a"
        )
        val uid1BizAOutB2 = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_1",
            businessId = "biz_a",
            outletId = "out_b2"
        )
        val uid1BizBOutB = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_1",
            businessId = "biz_b",
            outletId = "out_b"
        )
        val uid2BizAOutA = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_2",
            businessId = "biz_a",
            outletId = "out_a"
        )

        assertEquals(PosDatabase.SCOPE_LOCAL_ONLY, localScope)
        assertEquals(PosDatabase.LOCAL_ONLY_DB_NAME, PosDatabase.resolveDatabaseNameForScope(localScope))
        assertEquals(PosDatabase.AUTH_GATE_DB_NAME, PosDatabase.resolveDatabaseNameForScope(authGateScope))
        assertNotEquals(
            PosDatabase.resolveDatabaseNameForScope(uid1BizAOutA),
            PosDatabase.resolveDatabaseNameForScope(uid1BizAOutB2)
        )
        assertNotEquals(
            PosDatabase.resolveDatabaseNameForScope(uid1BizAOutA),
            PosDatabase.resolveDatabaseNameForScope(uid1BizBOutB)
        )
        assertNotEquals(
            PosDatabase.resolveDatabaseNameForScope(uid1BizAOutA),
            PosDatabase.resolveDatabaseNameForScope(uid2BizAOutA)
        )

        // Write a real product only into Business A (uid_1, biz_a, out_a)
        val dbA = PosDatabase.setActiveWorkspaceScope(context, uid1BizAOutA)
        dbA.productDao().insertProduct(
            ProductEntity(
                sku = "SKU-ISO-1",
                name = "Tenant A Espresso",
                category = "Coffee",
                sellingPrice = 140.0
            )
        )
        assertEquals(1, dbA.productDao().getAllProducts().first().size)

        // Verify zero rows leak to Outlet 2, Business B, Account 2, Auth Gate, or Local-Only
        val otherScopes = listOf(uid1BizAOutB2, uid1BizBOutB, uid2BizAOutA, authGateScope, localScope)
        otherScopes.forEach { scope ->
            val otherDb = PosDatabase.getDatabaseForScope(context, scope)
            assertEquals("Expected zero leakage for scope $scope", 0, otherDb.productDao().getAllProducts().first().size)
        }

        // Clean switch back verifies Business A keeps its own data and closes inactive DBs cleanly
        PosDatabase.setActiveWorkspaceScope(context, uid1BizAOutA)
        PosDatabase.closeInactiveDatabasesExcept(uid1BizAOutA)
        assertEquals(1, PosDatabase.getInstance(context).productDao().getAllProducts().first().size)
    }

    @Test
    fun uiStateRoleOwnershipAndPendingInviteRouting_behaveDeterministically() {
        val ownerAccount = AuthenticatedCloudAccount(
            uid = "uid_owner",
            displayName = "Owner",
            email = null,
            isEmailVerified = false,
            providerIds = listOf("phone"),
            phoneNumber = "+919876543210"
        )

        val ownerState = CloudConnectionUiState(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            authenticatedAccount = ownerAccount,
            userProfileExistsOnServer = true,
            activeBusinessId = "biz_1",
            activeBusiness = CloudBusiness(
                id = "biz_1",
                businessId = "biz_1",
                ownerUserId = "uid_owner",
                displayName = "Owner Roasters"
            ),
            businessMemberships = listOf(
                CloudUserBusinessMembershipIndex(
                    businessId = "biz_1",
                    businessDisplayName = "Owner Roasters",
                    role = CloudBusinessRole.OWNER.name,
                    status = CloudMembershipStatus.ACTIVE.name
                )
            )
        )
        assertEquals(CloudBusinessRole.OWNER, ownerState.activeRole)
        assertTrue(ownerState.isOwnerOfActiveBusiness)
        assertTrue(ownerState.canManageTeamAccess)
        assertEquals("Owner Roasters", ownerState.activeBusinessDisplayTitle)

        // Manager can view/manage non-owner team screen affordance, not owner-only status
        val managerState = ownerState.copy(
            authenticatedAccount = ownerAccount.copy(uid = "uid_manager"),
            businessMemberships = listOf(
                CloudUserBusinessMembershipIndex(
                    businessId = "biz_1",
                    businessDisplayName = "Owner Roasters",
                    role = CloudBusinessRole.MANAGER.name,
                    status = CloudMembershipStatus.ACTIVE.name
                )
            ),
            businessMembers = listOf(
                CloudBusinessMember(
                    businessId = "biz_1",
                    userId = "uid_manager",
                    role = CloudBusinessRole.MANAGER.name,
                    status = CloudMembershipStatus.ACTIVE.name
                )
            )
        )
        assertEquals(CloudBusinessRole.MANAGER, managerState.activeRole)
        assertFalse(managerState.isOwnerOfActiveBusiness)
        assertTrue(managerState.canManageTeamAccess)

        // Cashier cannot manage team access
        val cashierState = managerState.copy(
            authenticatedAccount = ownerAccount.copy(uid = "uid_cashier"),
            businessMemberships = listOf(
                CloudUserBusinessMembershipIndex(
                    businessId = "biz_1",
                    businessDisplayName = "Owner Roasters",
                    role = CloudBusinessRole.CASHIER.name,
                    status = CloudMembershipStatus.ACTIVE.name
                )
            ),
            businessMembers = emptyList()
        )
        assertEquals(CloudBusinessRole.CASHIER, cashierState.activeRole)
        assertFalse(cashierState.isOwnerOfActiveBusiness)
        assertFalse(cashierState.canManageTeamAccess)

        // Invited staff with zero active memberships yet and a pending invite sees Post-Auth Setup
        val invitedJoinerState = CloudConnectionUiState(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            authenticatedAccount = ownerAccount.copy(uid = "uid_joiner", displayName = "Rohan"),
            userProfileExistsOnServer = true,
            businessMemberships = emptyList(),
            pendingInvitations = listOf(
                CloudBusinessInvitation(
                    id = "inv_1",
                    invitationId = "inv_1",
                    businessId = "biz_1",
                    ownerUserId = "uid_owner",
                    businessDisplayName = "Owner Roasters",
                    invitedPhoneE164 = "+919876543210",
                    invitedName = "Rohan",
                    role = CloudBusinessRole.CASHIER.name,
                    outletScope = CloudOutletScope.ALL_OUTLETS.name,
                    status = CloudInvitationStatus.PENDING.name
                )
            ),
            postAuthSetupDismissed = false
        )
        assertTrue(invitedJoinerState.hasPendingInvitations)
        assertTrue(invitedJoinerState.shouldShowPostAuthSetup)
        assertNull(invitedJoinerState.activeRole)
    }
}

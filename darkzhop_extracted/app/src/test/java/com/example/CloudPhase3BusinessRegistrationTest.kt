package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.AuthenticatedCloudAccount
import com.example.data.cloud.CloudBusiness
import com.example.data.cloud.CloudBusinessRegistrationDraft
import com.example.data.cloud.CloudBusinessRegistrationRepository
import com.example.data.cloud.CloudBusinessRole
import com.example.data.cloud.CloudConnectionUiState
import com.example.data.cloud.CloudMembershipStatus
import com.example.data.cloud.CloudOutlet
import com.example.data.cloud.CloudOutletStatus
import com.example.data.cloud.CloudUserBusinessMembershipIndex
import com.example.data.model.StoreSettingsEntity
import com.example.ui.viewmodel.CloudConnectionViewModel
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
class CloudPhase3BusinessRegistrationTest {

    @Test
    fun fromLocalStoreSettings_prefillsAllMerchantFieldsAndInfersStateCodeFromGstin() {
        val localSettings = StoreSettingsEntity(
            storeName = "  Kaveri Supermart  ",
            storeAddress = "42 Anna Salai, Chennai 600002",
            storePhone = "+919876543210",
            storeEmail = "billing@kaverimart.example",
            taxId = "33aaacr5055k1z5",
            currencySymbol = "₹",
            languageCode = "ta"
        )

        val draft = CloudBusinessRegistrationDraft.fromLocalStoreSettings(
            settings = localSettings,
            stableBusinessId = "biz_stable_001",
            stableOutletId = "out_stable_001"
        )

        assertEquals("biz_stable_001", draft.businessId)
        assertEquals("out_stable_001", draft.outletId)
        assertEquals("Kaveri Supermart", draft.displayName)
        assertEquals("33AAACR5055K1Z5", draft.gstin)
        assertEquals("33", draft.primaryOutletStateCode)
        assertEquals("+919876543210", draft.businessPhone)
        assertEquals("billing@kaverimart.example", draft.businessEmail)
        assertEquals("42 Anna Salai, Chennai 600002", draft.businessAddress)
        assertEquals("INR", draft.currencyCode)
        assertEquals("IN", draft.countryCode)
        assertEquals("Main Outlet", draft.primaryOutletName)
        assertEquals("MAIN", draft.primaryOutletCode)
    }

    @Test
    fun buildAtomicBatchPayloads_includesOptionalPhase3FieldsAndEnforcesFirestoreRuleBounds() {
        val validDraft = CloudBusinessRegistrationDraft(
            businessId = "biz_phase3_valid",
            outletId = "out_phase3_valid",
            displayName = "Kaveri Supermart",
            legalName = "Kaveri Retail Enterprises",
            gstin = "33aaacr5055k1z5",
            businessType = "Grocery & Supermarket",
            businessPhone = "+919876543210",
            businessEmail = "billing@kaverimart.example",
            businessAddress = "42 Anna Salai, Chennai 600002",
            primaryOutletName = "Anna Salai Main",
            primaryOutletCode = "main-01",
            primaryOutletStateCode = "33"
        )

        val bundleResult = CloudBusinessRegistrationRepository.buildAtomicBatchPayloads(
            ownerUid = "uid_owner_phase3",
            draft = validDraft
        )
        assertTrue(bundleResult.isSuccess)
        val bundle = bundleResult.getOrThrow()

        assertEquals("businesses/biz_phase3_valid", bundle.businessPath)
        assertEquals("businesses/biz_phase3_valid/members/uid_owner_phase3", bundle.foundingMemberPath)
        assertEquals("businesses/biz_phase3_valid/outlets/out_phase3_valid", bundle.primaryOutletPath)
        assertEquals("users/uid_owner_phase3/businessMemberships/biz_phase3_valid", bundle.membershipIndexPath)

        assertEquals("Grocery & Supermarket", bundle.businessPayload["businessType"])
        assertEquals("+919876543210", bundle.businessPayload["businessPhone"])
        assertEquals("billing@kaverimart.example", bundle.businessPayload["businessEmail"])
        assertEquals("42 Anna Salai, Chennai 600002", bundle.businessPayload["businessAddress"])
        assertEquals("33AAACR5055K1Z5", bundle.businessPayload["gstin"])
        assertEquals("OWNER", bundle.foundingMemberPayload["role"])
        assertEquals("ALL_OUTLETS", bundle.foundingMemberPayload["outletScope"])
        assertEquals("MAIN-01", bundle.primaryOutletPayload["code"])

        // Reject oversized businessType (>48)
        val oversizedType = validDraft.copy(
            businessType = "A".repeat(CloudBusiness.MAX_BUSINESS_TYPE_LENGTH + 1)
        )
        assertTrue(
            CloudBusinessRegistrationRepository.buildAtomicBatchPayloads("uid_owner_phase3", oversizedType).isFailure
        )

        // Reject oversized businessAddress (>300)
        val oversizedAddress = validDraft.copy(
            businessAddress = "B".repeat(CloudBusiness.MAX_BUSINESS_ADDRESS_LENGTH + 1)
        )
        assertTrue(
            CloudBusinessRegistrationRepository.buildAtomicBatchPayloads("uid_owner_phase3", oversizedAddress).isFailure
        )
    }

    @Test
    fun pendingDraftIds_persistAcrossRepositoryInstancesAndClearCleanly() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val repo1 = CloudBusinessRegistrationRepository(context)
        repo1.clearPendingDraftIds("uid_retry_test")

        val firstAttemptIds = repo1.getOrCreatePendingDraftIds("uid_retry_test")
        // Simulate new repository instance after app restart mid-retry
        val repo2 = CloudBusinessRegistrationRepository(context)
        val retryAttemptIds = repo2.getOrCreatePendingDraftIds("uid_retry_test")

        assertEquals(firstAttemptIds, retryAttemptIds)

        // After confirmed registration or sign-out, clearing generates fresh IDs for future registrations
        repo2.clearPendingDraftIds("uid_retry_test")
        val nextRegistrationIds = repo2.getOrCreatePendingDraftIds("uid_retry_test")
        assertNotEquals(firstAttemptIds.first, nextRegistrationIds.first)
        assertNotEquals(firstAttemptIds.second, nextRegistrationIds.second)
        repo2.clearPendingDraftIds("uid_retry_test")
    }

    @Test
    fun resolveInitialActiveBusinessId_handlesReturningSingleMultiAndRevokedMemberships() {
        val bizA = CloudUserBusinessMembershipIndex(
            userId = "uid_1",
            businessId = "biz_alpha",
            businessDisplayName = "Alpha Mart",
            role = CloudBusinessRole.OWNER.name,
            status = CloudMembershipStatus.ACTIVE.name
        )
        val bizB = CloudUserBusinessMembershipIndex(
            userId = "uid_1",
            businessId = "biz_beta",
            businessDisplayName = "Beta Cafe",
            role = CloudBusinessRole.MANAGER.name,
            status = CloudMembershipStatus.ACTIVE.name
        )
        val bizRevoked = CloudUserBusinessMembershipIndex(
            userId = "uid_1",
            businessId = "biz_revoked",
            businessDisplayName = "Old Store",
            role = CloudBusinessRole.CASHIER.name,
            status = CloudMembershipStatus.REVOKED.name
        )

        // 0 businesses -> null (prompt business registration)
        assertNull(CloudConnectionViewModel.resolveInitialActiveBusinessId(null, emptyList()))

        // 1 active business -> auto-selected
        assertEquals(
            "biz_alpha",
            CloudConnectionViewModel.resolveInitialActiveBusinessId(null, listOf(bizA, bizRevoked))
        )

        // Multiple active businesses with no saved selection -> null (explicit user selection required)
        assertNull(
            CloudConnectionViewModel.resolveInitialActiveBusinessId(null, listOf(bizA, bizB))
        )

        // Multiple active businesses with valid saved selection -> restored
        assertEquals(
            "biz_beta",
            CloudConnectionViewModel.resolveInitialActiveBusinessId("biz_beta", listOf(bizA, bizB))
        )

        // Saved business was revoked -> never selected
        assertNull(
            CloudConnectionViewModel.resolveInitialActiveBusinessId("biz_revoked", listOf(bizA, bizB, bizRevoked))
        )
    }

    @Test
    fun resolveInitialActiveOutletId_andUiStateHelpers_selectActiveOutletProperly() {
        val outletMain = CloudOutlet(
            businessId = "biz_alpha",
            outletId = "out_main",
            name = "Main Outlet",
            code = "MAIN",
            status = CloudOutletStatus.ACTIVE.name
        )
        val outletBranch = CloudOutlet(
            businessId = "biz_alpha",
            outletId = "out_branch",
            name = "Branch 2",
            code = "BR02",
            status = CloudOutletStatus.ACTIVE.name
        )
        val outletArchived = CloudOutlet(
            businessId = "biz_alpha",
            outletId = "out_old",
            name = "Closed Outlet",
            code = "OLD",
            status = CloudOutletStatus.ARCHIVED.name
        )

        assertEquals(
            "out_branch",
            CloudConnectionViewModel.resolveInitialActiveOutletId(
                preferredOutletId = "out_branch",
                outlets = listOf(outletMain, outletBranch, outletArchived)
            )
        )
        assertEquals(
            "out_main",
            CloudConnectionViewModel.resolveInitialActiveOutletId(
                preferredOutletId = "out_old",
                outlets = listOf(outletMain, outletBranch, outletArchived)
            )
        )

        val multiBizState = CloudConnectionUiState(
            authenticatedAccount = AuthenticatedCloudAccount(
                uid = "uid_1",
                displayName = "Merchant",
                email = "merchant@example.com",
                isEmailVerified = true,
                providerIds = listOf("google.com")
            ),
            businessMemberships = listOf(
                CloudUserBusinessMembershipIndex(
                    userId = "uid_1",
                    businessId = "biz_1",
                    businessDisplayName = "Store One",
                    role = "OWNER",
                    status = "ACTIVE"
                ),
                CloudUserBusinessMembershipIndex(
                    userId = "uid_1",
                    businessId = "biz_2",
                    businessDisplayName = "Store Two",
                    role = "OWNER",
                    status = "ACTIVE"
                )
            ),
            activeBusinessId = null
        )
        assertTrue(multiBizState.needsBusinessSelection)
        assertEquals(2, multiBizState.activeMemberships.size)
        assertFalse(multiBizState.copy(activeBusinessId = "biz_1").needsBusinessSelection)
    }
}

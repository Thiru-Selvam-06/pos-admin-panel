package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.AuthEntryDestination
import com.example.data.cloud.AuthenticatedCloudAccount
import com.example.data.cloud.CloudAppSessionMode
import com.example.data.cloud.CloudBusinessRole
import com.example.data.cloud.CloudConnectionUiState
import com.example.data.cloud.CloudFailureCategory
import com.example.data.cloud.CloudFirestoreErrorClassifier
import com.example.data.cloud.CloudMembershipStatus
import com.example.data.cloud.CloudSessionGateStore
import com.example.data.cloud.CloudUserBusinessMembershipIndex
import com.example.data.cloud.PhoneNumberNormalizer
import com.example.ui.viewmodel.CloudConnectionViewModel
import com.google.firebase.FirebaseNetworkException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CloudPhase4AAuthAndLogoutTest {

    @Test
    fun phoneNumberNormalizer_normalizesValidIndianMobileFormatsToE164() {
        assertEquals("+919876500001", PhoneNumberNormalizer.normalizeToE164("9876500001"))
        assertEquals("+919876500001", PhoneNumberNormalizer.normalizeToE164("98765 00001"))
        assertEquals("+919876500001", PhoneNumberNormalizer.normalizeToE164("09876500001"))
        assertEquals("+919876500001", PhoneNumberNormalizer.normalizeToE164("91-98765-00001"))
        assertEquals("+919876500001", PhoneNumberNormalizer.normalizeToE164("+91 98765 00001"))
        assertEquals("+91 98765 00001", PhoneNumberNormalizer.formatForDisplay("+919876500001"))
        assertNull(PhoneNumberNormalizer.validateIndianMobileInput("98765 00001"))
    }

    @Test
    fun phoneNumberNormalizer_rejectsInvalidIndianNumbersAndSanitizesPastedOtp() {
        assertNull(PhoneNumberNormalizer.normalizeToE164(""))
        assertNull(PhoneNumberNormalizer.normalizeToE164("1234567890")) // Indian mobile must start 6-9
        assertNull(PhoneNumberNormalizer.normalizeToE164("98765")) // Too short
        assertNull(PhoneNumberNormalizer.normalizeToE164("+915123456789")) // Invalid leading digit for +91

        assertNotNull(PhoneNumberNormalizer.validateIndianMobileInput(""))
        assertNotNull(PhoneNumberNormalizer.validateIndianMobileInput("5123456789"))
        assertNotNull(PhoneNumberNormalizer.validateIndianMobileInput("98765"))

        // Clipboard paste sanitization: strips spaces/dashes/text and clamps to 6 digits
        assertEquals("482910", PhoneNumberNormalizer.sanitizeOtpInput("Code: 482-910 (Mark OS)"))
        assertEquals("123456", PhoneNumberNormalizer.sanitizeOtpInput("123456789"))
    }

    @Test
    fun sessionGateStore_defaultsToAuthRequiredAndPersistsExplicitLogoutAcrossRestart() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = CloudSessionGateStore(context)

        // Fresh install -> AUTH_REQUIRED
        assertEquals(CloudAppSessionMode.AUTH_REQUIRED, store.readSessionMode())
        assertFalse(store.hasRecordedAuthenticatedSession())

        // Authenticate -> AUTHENTICATED + recorded flag + active workspace saved
        store.recordAuthenticatedSession("uid_owner_phase4a")
        store.writeLastActiveWorkspace(businessId = "biz_alpha", outletId = "out_main")
        assertEquals(CloudAppSessionMode.AUTHENTICATED, store.readSessionMode())
        assertTrue(store.hasRecordedAuthenticatedSession())
        assertEquals("biz_alpha", store.readLastActiveBusinessId())

        // Explicit Logout -> AUTH_REQUIRED + clears active workspace IDs, keeps isolation marker
        store.recordExplicitLogout()
        assertEquals(CloudAppSessionMode.AUTH_REQUIRED, store.readSessionMode())
        assertNull(store.readLastActiveBusinessId())
        assertTrue(store.hasRecordedAuthenticatedSession())

        // Cold restart simulation with null Firebase currentUser MUST remain AUTH_REQUIRED
        val restartedMode = CloudConnectionViewModel.resolveInitialSessionMode(
            persistedMode = store.readSessionMode(),
            currentFirebaseAccount = null
        )
        assertEquals(CloudAppSessionMode.AUTH_REQUIRED, restartedMode)
    }

    @Test
    fun resolveInitialSessionMode_restoresAuthenticatedSessionWhenFirebaseUserPresent() {
        val phoneAccount = AuthenticatedCloudAccount(
            uid = "uid_returning_phone",
            displayName = null,
            email = null,
            isEmailVerified = false,
            providerIds = listOf("phone"),
            phoneNumber = "+919876500001"
        )

        assertTrue(phoneAccount.hasPhoneProvider)
        assertFalse(phoneAccount.hasGoogleProvider)
        assertEquals("+919876500001", phoneAccount.primaryIdentityLabel)

        val restoredMode = CloudConnectionViewModel.resolveInitialSessionMode(
            persistedMode = CloudAppSessionMode.AUTH_REQUIRED,
            currentFirebaseAccount = phoneAccount
        )
        assertEquals(CloudAppSessionMode.AUTHENTICATED, restoredMode)

        // Explicit local-only without Firebase user stays LOCAL_ONLY
        val localMode = CloudConnectionViewModel.resolveInitialSessionMode(
            persistedMode = CloudAppSessionMode.LOCAL_ONLY,
            currentFirebaseAccount = null
        )
        assertEquals(CloudAppSessionMode.LOCAL_ONLY, localMode)
    }

    @Test
    fun uiStateRouting_distinguishesAuthGateLocalOnlyNewUserAndReturningMultiBusiness() {
        // 1. Logged out -> Auth Gate visible
        val loggedOut = CloudConnectionUiState(
            sessionMode = CloudAppSessionMode.AUTH_REQUIRED,
            authenticatedAccount = null
        )
        assertTrue(loggedOut.shouldShowAuthGate)
        assertFalse(loggedOut.shouldShowPostAuthSetup)

        // 2. Local-only -> Auth Gate bypassed cleanly
        val localOnly = CloudConnectionUiState(
            sessionMode = CloudAppSessionMode.LOCAL_ONLY,
            authenticatedAccount = null
        )
        assertFalse(localOnly.shouldShowAuthGate)
        assertFalse(localOnly.shouldShowPostAuthSetup)

        // 3. First-time phone user without saved profile display name -> Post-auth setup required
        val newPhoneUser = CloudConnectionUiState(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            authenticatedAccount = AuthenticatedCloudAccount(
                uid = "uid_new_staff",
                displayName = null,
                email = null,
                isEmailVerified = false,
                providerIds = listOf("phone"),
                phoneNumber = "+919876500002"
            ),
            userProfileExistsOnServer = false,
            userProfile = null,
            postAuthSetupDismissed = false
        )
        assertFalse(newPhoneUser.shouldShowAuthGate)
        assertTrue(newPhoneUser.needsProfileDisplayNameCompletion)
        assertTrue(newPhoneUser.shouldShowPostAuthSetup)

        // 4. Returning multi-business user with no activeBusinessId -> Post-auth workspace picker shown
        val multiBizUser = CloudConnectionUiState(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            authenticatedAccount = AuthenticatedCloudAccount(
                uid = "uid_multi_owner",
                displayName = "Owner",
                email = "owner@example.com",
                isEmailVerified = true,
                providerIds = listOf("google.com")
            ),
            userProfileExistsOnServer = true,
            businessMemberships = listOf(
                CloudUserBusinessMembershipIndex(
                    businessId = "biz_1",
                    businessDisplayName = "Store One",
                    role = CloudBusinessRole.OWNER.name,
                    status = CloudMembershipStatus.ACTIVE.name
                ),
                CloudUserBusinessMembershipIndex(
                    businessId = "biz_2",
                    businessDisplayName = "Store Two",
                    role = CloudBusinessRole.CASHIER.name,
                    status = CloudMembershipStatus.ACTIVE.name
                )
            ),
            activeBusinessId = null,
            postAuthSetupDismissed = false
        )
        assertTrue(multiBizUser.needsBusinessSelection)
        assertTrue(multiBizUser.shouldShowPostAuthSetup)
    }

    @Test
    fun classifyPhoneAuthException_mapsCustomerFriendlyErrorsWithoutTechnicalJargon() {
        val networkErr = CloudFirestoreErrorClassifier.classifyPhoneAuthException(
            FirebaseNetworkException("network unreachable")
        )
        assertEquals(CloudFailureCategory.NETWORK_INTERRUPTED, networkErr.category)
        assertFalse(networkErr.userMessage.contains("Firebase", ignoreCase = true))

        val invalidCode = CloudFirestoreErrorClassifier.classifyPhoneAuthException(
            RuntimeException("INVALID_VERIFICATION_CODE")
        )
        assertEquals("INVALID_VERIFICATION_CODE", invalidCode.code)
        assertTrue(invalidCode.userMessage.contains("6-digit", ignoreCase = true))

        val expired = CloudFirestoreErrorClassifier.classifyPhoneAuthException(
            RuntimeException("SESSION_EXPIRED")
        )
        assertEquals("SESSION_EXPIRED", expired.code)
        assertTrue(expired.userMessage.contains("expired", ignoreCase = true))

        val rateLimited = CloudFirestoreErrorClassifier.classifyPhoneAuthException(
            RuntimeException("TOO_MANY_REQUESTS")
        )
        assertEquals(CloudFailureCategory.UNAVAILABLE, rateLimited.category)

        val alreadyInUse = CloudFirestoreErrorClassifier.classifyPhoneAuthException(
            RuntimeException("CREDENTIAL_ALREADY_IN_USE")
        )
        assertEquals(CloudFailureCategory.DOCUMENT_CONFLICT, alreadyInUse.category)
    }

    @Test
    fun cloudViewModel_localOnlyAndFullLogoutResetWorkspaceAndStopListeners() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val vm = CloudConnectionViewModel(context)
        val mainLooper = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
        mainLooper.idle()

        // Start in AUTH_REQUIRED -> enter local-only
        vm.continueInLocalOnlyMode()
        mainLooper.idle()
        assertEquals(CloudAppSessionMode.LOCAL_ONLY, vm.uiState.value.sessionMode)
        assertFalse(vm.uiState.value.shouldShowAuthGate)

        // Register listener hook and verify explicit Logout stops hooks, resets gate to AUTH_REQUIRED,
        // and calls workspace reset callback.
        var listenerStopped = false
        var workspaceResetCalled = false
        vm.registerActiveCloudListenerStopHook { listenerStopped = true }

        vm.performFullLogout(onWorkspaceReset = { workspaceResetCalled = true })
        val deadline = System.currentTimeMillis() + 5_000L
        while (!workspaceResetCalled && System.currentTimeMillis() < deadline) {
            mainLooper.idleFor(100L, java.util.concurrent.TimeUnit.MILLISECONDS)
            Thread.sleep(20L)
        }
        mainLooper.idle()

        assertTrue(listenerStopped)
        assertTrue(workspaceResetCalled)
        assertEquals(CloudAppSessionMode.AUTH_REQUIRED, vm.uiState.value.sessionMode)
        assertEquals(AuthEntryDestination.WELCOME, vm.uiState.value.authEntryDestination)
        assertNull(vm.uiState.value.authenticatedAccount)
        assertNull(vm.uiState.value.activeBusinessId)
        assertTrue(vm.uiState.value.shouldShowAuthGate)
    }
}

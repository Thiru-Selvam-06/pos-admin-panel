package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.AuthenticatedCloudAccount
import com.example.data.cloud.CloudAccountStatus
import com.example.data.cloud.CloudBackendTarget
import com.example.data.cloud.CloudBusinessRegistrationDraft
import com.example.data.cloud.CloudBusinessRegistrationRepository
import com.example.data.cloud.CloudConnectionState
import com.example.data.cloud.CloudConnectionStateResolver
import com.example.data.cloud.CloudDataSourceOrigin
import com.example.data.cloud.CloudDatabaseStatus
import com.example.data.cloud.CloudEmulatorSettings
import com.example.data.cloud.CloudEnvironment
import com.example.data.cloud.CloudEnvironmentResolver
import com.example.data.cloud.CloudFailureCategory
import com.example.data.cloud.CloudFirestoreErrorClassifier
import com.example.data.cloud.CloudProjectAllowlist
import com.example.data.cloud.CloudUserPrivateContact
import com.example.data.cloud.CloudUserProfile
import com.example.data.cloud.CloudUserProfileRepository
import com.example.data.cloud.CloudWebClientIdProvider
import com.example.data.cloud.LocalDatabaseStatus
import com.example.data.cloud.MarkOsCloudFoundation
import com.example.data.cloud.OperationType
import com.example.data.local.PosDatabase
import com.example.data.model.ProductEntity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CloudPhase2ConnectionTest {

    private lateinit var context: android.content.Context
    private var localDb: PosDatabase? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        MarkOsCloudFoundation.resetForTesting()
    }

    @After
    fun tearDown() {
        localDb?.close()
        MarkOsCloudFoundation.resetForTesting()
    }

    @Test
    fun debugFirebaseConfiguration_resolvesProjectAndGeneratedWebClientIdWithoutHardcoding() {
        val snapshot = MarkOsCloudFoundation.initialize(context)
        val config = snapshot.configStatus

        assertEquals(CloudProjectAllowlist.APPROVED_DEV_PROJECT_ID, config.projectId)
        assertEquals("(default)", config.firestoreDatabaseId)
        assertEquals("asia-south1", config.firestoreRegion)
        assertTrue(config.hasDefaultWebClientId)
        assertTrue(config.isComplete)

        val resolvedClientId = CloudWebClientIdProvider.resolveDefaultWebClientId(context)
        assertNotNull(resolvedClientId)
        assertTrue(resolvedClientId!!.endsWith(".apps.googleusercontent.com"))
    }

    @Test
    fun stateResolver_neverMarksConnectedOrVerifiedWithoutServerConfirmedFirestoreOperation() {
        val completeConfig = CloudEnvironmentResolver.evaluateConfiguration(
            environment = CloudEnvironment.DEVELOPMENT,
            isFirebaseAppInitialized = true,
            googleAppId = "1:512795073997:android:bb049a0109b72d08a47884",
            projectId = CloudProjectAllowlist.APPROVED_DEV_PROJECT_ID,
            apiKey = "test-api-key",
            firestoreDatabaseId = "(default)",
            storageBucket = "pos-development-7fa10.firebasestorage.app",
            defaultWebClientId = "test-web-client-id"
        )
        val sampleUser = AuthenticatedCloudAccount(
            uid = "uid_merchant_01",
            displayName = "Merchant Owner",
            email = "merchant@example.com",
            isEmailVerified = true,
            providerIds = listOf("google.com")
        )

        // 1. SDK initialized + internet online + signed out != Connected
        val signedOut = CloudConnectionStateResolver.resolve(
            configStatus = completeConfig,
            isEmulatorTarget = false,
            isNetworkOnline = true,
            isAuthLoading = false,
            isDatabaseOperationInProgress = false,
            authenticatedAccount = null,
            hasVerifiedServerOperation = false,
            dataSourceOrigin = CloudDataSourceOrigin.NONE,
            lastError = null
        )
        assertEquals(CloudConnectionState.CONFIGURED_NOT_AUTHENTICATED, signedOut.overallState)
        assertEquals(LocalDatabaseStatus.AVAILABLE, signedOut.localDatabaseStatus)
        assertEquals(CloudAccountStatus.NOT_CONNECTED, signedOut.cloudAccountStatus)
        assertEquals(CloudDatabaseStatus.AWAITING_AUTHORIZATION, signedOut.cloudDatabaseStatus)

        // 2. Signed in + cached data ONLY must NOT report CLOUD_DATABASE_CONNECTION_VERIFIED
        val cacheOnly = CloudConnectionStateResolver.resolve(
            configStatus = completeConfig,
            isEmulatorTarget = false,
            isNetworkOnline = true,
            isAuthLoading = false,
            isDatabaseOperationInProgress = false,
            authenticatedAccount = sampleUser,
            hasVerifiedServerOperation = true,
            dataSourceOrigin = CloudDataSourceOrigin.CACHE,
            lastError = null
        )
        assertEquals(CloudConnectionState.DATABASE_AUTHORIZATION_PENDING, cacheOnly.overallState)
        assertEquals(CloudAccountStatus.CONNECTED, cacheOnly.cloudAccountStatus)
        assertEquals(CloudDatabaseStatus.AWAITING_AUTHORIZATION, cacheOnly.cloudDatabaseStatus)

        // 3. Signed in + genuine server response -> CLOUD_DATABASE_CONNECTION_VERIFIED
        val serverVerified = CloudConnectionStateResolver.resolve(
            configStatus = completeConfig,
            isEmulatorTarget = false,
            isNetworkOnline = true,
            isAuthLoading = false,
            isDatabaseOperationInProgress = false,
            authenticatedAccount = sampleUser,
            hasVerifiedServerOperation = true,
            dataSourceOrigin = CloudDataSourceOrigin.SERVER,
            lastError = null
        )
        assertEquals(CloudConnectionState.CLOUD_DATABASE_CONNECTION_VERIFIED, serverVerified.overallState)
        assertEquals(CloudDatabaseStatus.VERIFIED, serverVerified.cloudDatabaseStatus)

        // 4. Offline -> OFFLINE while LocalDatabaseStatus stays AVAILABLE
        val offline = CloudConnectionStateResolver.resolve(
            configStatus = completeConfig,
            isEmulatorTarget = false,
            isNetworkOnline = false,
            isAuthLoading = false,
            isDatabaseOperationInProgress = false,
            authenticatedAccount = sampleUser,
            hasVerifiedServerOperation = false,
            dataSourceOrigin = CloudDataSourceOrigin.NONE,
            lastError = null
        )
        assertEquals(CloudConnectionState.OFFLINE, offline.overallState)
        assertEquals(LocalDatabaseStatus.AVAILABLE, offline.localDatabaseStatus)
        assertEquals(CloudDatabaseStatus.OFFLINE, offline.cloudDatabaseStatus)

        // 5. PERMISSION_DENIED -> permanent error, not verified
        val permissionError = CloudFirestoreErrorClassifier.classifyFirestoreCode(
            code = FirebaseFirestoreException.Code.PERMISSION_DENIED,
            operationType = OperationType.GET,
            sanitizedPath = "users/uid_..._01"
        )
        assertTrue(permissionError.isPermanent)
        val denied = CloudConnectionStateResolver.resolve(
            configStatus = completeConfig,
            isEmulatorTarget = false,
            isNetworkOnline = true,
            isAuthLoading = false,
            isDatabaseOperationInProgress = false,
            authenticatedAccount = sampleUser,
            hasVerifiedServerOperation = false,
            dataSourceOrigin = CloudDataSourceOrigin.NONE,
            lastError = permissionError
        )
        assertEquals(CloudConnectionState.PERMISSION_DENIED, denied.overallState)
        assertEquals(CloudDatabaseStatus.PERMISSION_DENIED, denied.cloudDatabaseStatus)

        // 6. UNAUTHENTICATED -> AUTHENTICATION_EXPIRED
        val unauthError = CloudFirestoreErrorClassifier.classifyFirestoreCode(
            code = FirebaseFirestoreException.Code.UNAUTHENTICATED,
            operationType = OperationType.GET,
            sanitizedPath = "users/uid_..._01"
        )
        val expired = CloudConnectionStateResolver.resolve(
            configStatus = completeConfig,
            isEmulatorTarget = false,
            isNetworkOnline = true,
            isAuthLoading = false,
            isDatabaseOperationInProgress = false,
            authenticatedAccount = sampleUser,
            hasVerifiedServerOperation = false,
            dataSourceOrigin = CloudDataSourceOrigin.NONE,
            lastError = unauthError
        )
        assertEquals(CloudConnectionState.AUTHENTICATION_EXPIRED, expired.overallState)
        assertEquals(CloudAccountStatus.EXPIRED, expired.cloudAccountStatus)

        // 7. Missing production config -> CLOUD_CONFIGURATION_UNAVAILABLE
        val missingProd = CloudEnvironmentResolver.evaluateConfiguration(
            environment = CloudEnvironment.PRODUCTION,
            isFirebaseAppInitialized = false,
            googleAppId = null,
            projectId = null,
            apiKey = null,
            firestoreDatabaseId = null,
            storageBucket = null
        )
        val unavailable = CloudConnectionStateResolver.resolve(
            configStatus = missingProd,
            isEmulatorTarget = false,
            isNetworkOnline = true,
            isAuthLoading = false,
            isDatabaseOperationInProgress = false,
            authenticatedAccount = null,
            hasVerifiedServerOperation = false,
            dataSourceOrigin = CloudDataSourceOrigin.NONE,
            lastError = null
        )
        assertEquals(CloudConnectionState.CLOUD_CONFIGURATION_UNAVAILABLE, unavailable.overallState)
        assertEquals(CloudAccountStatus.UNAVAILABLE, unavailable.cloudAccountStatus)
        assertEquals(CloudDatabaseStatus.UNAVAILABLE, unavailable.cloudDatabaseStatus)
    }

    @Test
    fun userProfileRepository_validatesSchemaPreservesCreatedAtAndIsolatesPrivateContact() {
        val valid = CloudUserProfileRepository.validateProfileInputs(
            uid = "firebase_uid_12345",
            displayName = "Arun Retail Owner",
            preferredLanguage = "ta"
        )
        assertTrue(valid.isSuccess)
        val profile = valid.getOrThrow()

        val createMap = profile.toCreateMap()
        assertEquals("firebase_uid_12345", createMap["userId"])
        assertEquals("Arun Retail Owner", createMap["displayName"])
        assertEquals("ta", createMap["preferredLanguage"])
        assertTrue(createMap.containsKey("createdAt"))
        assertTrue(createMap.containsKey("updatedAt"))
        assertFalse(createMap.containsKey("email"))
        assertFalse(createMap.containsKey("phone"))
        assertFalse(createMap.containsKey("id"))

        // Authorized update map must NEVER touch immutable userId or createdAt
        val updateMap = profile.toAuthorizedUpdateMap(includeActiveSelection = false)
        assertFalse(updateMap.containsKey("userId"))
        assertFalse(updateMap.containsKey("createdAt"))
        assertTrue(updateMap.containsKey("displayName"))
        assertTrue(updateMap.containsKey("preferredLanguage"))
        assertTrue(updateMap.containsKey("updatedAt"))

        // Invalid UID rejected before Firestore write
        val invalidUid = CloudUserProfileRepository.validateProfileInputs(
            uid = "bad uid/with spaces",
            displayName = "Owner",
            preferredLanguage = "en"
        )
        assertTrue(invalidUid.isFailure)

        // Private contact update map excludes immutable userId
        val contact = CloudUserPrivateContact(
            userId = "firebase_uid_12345",
            email = "owner@example.com",
            phone = null
        )
        val contactCreate = contact.toWriteMap()
        assertEquals("firebase_uid_12345", contactCreate["userId"])
        assertEquals("owner@example.com", contactCreate["email"])
        assertFalse(contactCreate.containsKey("phone"))

        val contactUpdate = contact.toAuthorizedUpdateMap()
        assertFalse(contactUpdate.containsKey("userId"))
        assertEquals("owner@example.com", contactUpdate["email"])
        assertTrue(contactUpdate.containsKey("updatedAt"))
    }

    @Test
    fun atomicBusinessRegistration_buildsExactPhase1CFourDocumentPayloadsWithStableIds() {
        val draft = CloudBusinessRegistrationDraft.createSyntheticDevelopmentDraft()
        val firstBuild = CloudBusinessRegistrationRepository.buildAtomicBatchPayloads(
            ownerUid = "owner_uid_99",
            draft = draft
        )
        assertTrue(firstBuild.isSuccess)
        val bundle = firstBuild.getOrThrow()

        // 1. Business document keys strictly match firestore.rules hasOnly()
        assertEquals("businesses/${draft.businessId}", bundle.businessPath)
        val allowedBusinessKeys = setOf(
            "businessId", "ownerUserId", "displayName", "legalName", "gstin",
            "currencyCode", "countryCode", "status", "planTier", "createdAt", "updatedAt"
        )
        assertTrue(allowedBusinessKeys.containsAll(bundle.businessPayload.keys))
        assertFalse(bundle.businessPayload.containsKey("primaryOutletId"))
        assertFalse(bundle.businessPayload.containsKey("id"))
        assertEquals("ACTIVE", bundle.businessPayload["status"])
        assertEquals("FREE", bundle.businessPayload["planTier"])

        // 2. Founding owner membership matches Phase 1C rules
        assertEquals("businesses/${draft.businessId}/members/owner_uid_99", bundle.foundingMemberPath)
        assertEquals("OWNER", bundle.foundingMemberPayload["role"])
        assertEquals("ALL_OUTLETS", bundle.foundingMemberPayload["outletScope"])
        assertEquals(emptyList<String>(), bundle.foundingMemberPayload["assignedOutletIds"])
        assertEquals("ACTIVE", bundle.foundingMemberPayload["status"])
        assertEquals("owner_uid_99", bundle.foundingMemberPayload["invitedByUserId"])

        // 3. Primary outlet matches Phase 1C rules
        assertEquals("businesses/${draft.businessId}/outlets/${draft.outletId}", bundle.primaryOutletPath)
        assertEquals(listOf("owner_uid_99"), bundle.primaryOutletPayload["authorizedMemberUids"])
        assertEquals("ACTIVE", bundle.primaryOutletPayload["status"])

        // 4. User membership index matches business & member fields
        assertEquals("users/owner_uid_99/businessMemberships/${draft.businessId}", bundle.membershipIndexPath)
        assertEquals(bundle.businessPayload["displayName"], bundle.membershipIndexPayload["businessDisplayName"])
        assertEquals("OWNER", bundle.membershipIndexPayload["role"])
        assertEquals("ACTIVE", bundle.membershipIndexPayload["status"])

        // Retry with same draft preserves exact stable businessId & outletId
        val retryBuild = CloudBusinessRegistrationRepository.buildAtomicBatchPayloads(
            ownerUid = "owner_uid_99",
            draft = draft
        ).getOrThrow()
        assertEquals(bundle.businessPath, retryBuild.businessPath)
        assertEquals(bundle.primaryOutletPath, retryBuild.primaryOutletPath)
    }

    @Test
    fun debugEmulatorTarget_isIsolatedFromLiveFirebaseAndPreservesRoomDatabase() = runBlocking {
        MarkOsCloudFoundation.initialize(context)
        val liveFirestore = MarkOsCloudFoundation.getFirestoreOrNull(context)
        assertNotNull(liveFirestore)
        assertEquals(CloudBackendTarget.LIVE_DEVELOPMENT, MarkOsCloudFoundation.activeBackendTarget.value)

        // Switching explicitly to debug emulator creates an isolated FirebaseApp instance
        val switched = MarkOsCloudFoundation.setDebugEmulatorTarget(
            context = context,
            enabled = true,
            settings = CloudEmulatorSettings(host = "127.0.0.1", authPort = 9099, firestorePort = 8085)
        )
        assertTrue(switched)
        assertEquals(CloudBackendTarget.LOCAL_EMULATOR_DEBUG, MarkOsCloudFoundation.activeBackendTarget.value)
        val emulatorFirestore = MarkOsCloudFoundation.getActiveFirestoreOrNull(context)
        assertNotNull(emulatorFirestore)
        assertNotEquals(liveFirestore!!.app.name, emulatorFirestore!!.app.name)

        // Switching back restores live development target cleanly
        assertTrue(MarkOsCloudFoundation.setDebugEmulatorTarget(context, enabled = false))
        assertEquals(CloudBackendTarget.LIVE_DEVELOPMENT, MarkOsCloudFoundation.activeBackendTarget.value)

        // Local Room POS operations remain completely unaffected
        val db = Room.inMemoryDatabaseBuilder(context, PosDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        localDb = db

        val id = db.productDao().insertProduct(
            ProductEntity(
                sku = "TEA-100",
                name = "Assam Tea 100g",
                sellingPrice = 95.0,
                category = "Beverages",
                stockQuantity = 15
            )
        )
        assertEquals("Assam Tea 100g", db.productDao().getProductById(id)?.name)
    }
}

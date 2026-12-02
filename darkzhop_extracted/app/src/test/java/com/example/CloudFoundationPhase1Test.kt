package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.NetworkType
import com.example.data.cloud.CloudBusiness
import com.example.data.cloud.CloudBusinessMember
import com.example.data.cloud.CloudBusinessRole
import com.example.data.cloud.CloudConnectivityState
import com.example.data.cloud.CloudConnectivityStateResolver
import com.example.data.cloud.CloudEnvironment
import com.example.data.cloud.CloudEnvironmentResolver
import com.example.data.cloud.CloudOutlet
import com.example.data.cloud.CloudOutletRecord
import com.example.data.cloud.CloudPaths
import com.example.data.cloud.CloudProjectAllowlist
import com.example.data.cloud.CloudSyncWorkPolicy
import com.example.data.cloud.CloudUserProfile
import com.example.data.cloud.MarkOsCloudFoundation
import com.example.data.cloud.OperationType
import com.example.data.cloud.handleFirestoreError
import com.example.data.local.PosDatabase
import com.example.data.model.ProductEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CloudFoundationPhase1Test {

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
    fun debugConfig_resolvesApprovedPosDevelopmentProjectAndInitializesSafely() {
        val snapshot = MarkOsCloudFoundation.initialize(context)
        val config = snapshot.configStatus

        assertTrue(snapshot.initialized)
        assertEquals(CloudEnvironment.DEVELOPMENT, config.environment)
        assertEquals(CloudProjectAllowlist.APPROVED_DEV_PROJECT_ID, config.projectId)
        assertEquals("(default)", config.firestoreDatabaseId)
        assertEquals("asia-south1", config.firestoreRegion)
        assertTrue(config.hasGoogleAppId)
        assertTrue(config.hasApiKey)
        assertTrue(config.hasDefaultWebClientId)
        assertTrue(config.isApprovedProjectForEnvironment)
        assertTrue(config.isApprovedDatabaseForEnvironment)
        assertFalse(config.isEnvironmentIsolationViolation)
        assertTrue(config.isComplete)

        assertTrue(snapshot.authSdkAvailable)
        assertTrue(snapshot.googleSignInOAuthReady)
        assertTrue(snapshot.firestoreSdkAvailable)
        assertFalse(snapshot.storageSdkAvailable)
        assertFalse(snapshot.functionsSdkAvailable)
        assertFalse(snapshot.crashlyticsCollectionEnabled)
        assertFalse(snapshot.messagingAutoInitEnabled)

        val auth = MarkOsCloudFoundation.getAuthOrNull(context)
        assertNotNull(auth)
        assertNull(auth?.currentUser)
        assertNotNull(MarkOsCloudFoundation.getFirestoreOrNull(context))
    }

    @Test
    fun explicitProjectAndDatabaseAllowlist_enforcesStrictDevProdAndDefaultDbIsolation() {
        // 1. Approved development project + (default) database succeeds in DEVELOPMENT
        val approvedDev = CloudEnvironmentResolver.evaluateConfiguration(
            environment = CloudEnvironment.DEVELOPMENT,
            isFirebaseAppInitialized = true,
            googleAppId = "1:512795073997:android:bb049a0109b72d08a47884",
            projectId = "pos-development-7fa10",
            apiKey = "test-api-key",
            firestoreDatabaseId = "(default)",
            storageBucket = "pos-development-7fa10.firebasestorage.app",
            defaultWebClientId = "512795073997-web-client-id"
        )
        assertTrue(approvedDev.isApprovedProjectForEnvironment)
        assertTrue(approvedDev.isApprovedDatabaseForEnvironment)
        assertFalse(approvedDev.isEnvironmentIsolationViolation)
        assertTrue(approvedDev.isComplete)

        // 2. Unapproved named database (e.g. auto-provisioned non-default DB) is strictly BLOCKED
        val unapprovedNamedDb = CloudEnvironmentResolver.evaluateConfiguration(
            environment = CloudEnvironment.DEVELOPMENT,
            isFirebaseAppInitialized = true,
            googleAppId = "1:512795073997:android:bb049a0109b72d08a47884",
            projectId = "pos-development-7fa10",
            apiKey = "test-api-key",
            firestoreDatabaseId = "unapproved-named-enterprise-db",
            storageBucket = "pos-development-7fa10.firebasestorage.app",
            defaultWebClientId = "512795073997-web-client-id"
        )
        assertTrue(unapprovedNamedDb.isApprovedProjectForEnvironment)
        assertFalse(unapprovedNamedDb.isApprovedDatabaseForEnvironment)
        assertTrue(unapprovedNamedDb.isEnvironmentIsolationViolation)
        assertFalse(unapprovedNamedDb.isComplete)
        assertTrue(unapprovedNamedDb.missingComponents.contains("approved_firestore_database_id_for_development"))

        // 3. Unapproved project is BLOCKED in DEVELOPMENT even if its name contains "dev"
        val unapprovedDevName = CloudEnvironmentResolver.evaluateConfiguration(
            environment = CloudEnvironment.DEVELOPMENT,
            isFirebaseAppInitialized = true,
            googleAppId = "1:123:android:abc",
            projectId = "other-random-dev-project",
            apiKey = "test-api-key",
            firestoreDatabaseId = "(default)",
            storageBucket = null
        )
        assertFalse(unapprovedDevName.isApprovedProjectForEnvironment)
        assertTrue(unapprovedDevName.isEnvironmentIsolationViolation)
        assertFalse(unapprovedDevName.isComplete)

        // 4. Release / PRODUCTION build is BLOCKED from connecting to development project or DB
        val releasePointingToDev = CloudEnvironmentResolver.evaluateConfiguration(
            environment = CloudEnvironment.PRODUCTION,
            isFirebaseAppInitialized = true,
            googleAppId = "1:512795073997:android:bb049a0109b72d08a47884",
            projectId = "pos-development-7fa10",
            apiKey = "test-api-key",
            firestoreDatabaseId = "(default)",
            storageBucket = null
        )
        assertFalse(releasePointingToDev.isApprovedProjectForEnvironment)
        assertFalse(releasePointingToDev.isApprovedDatabaseForEnvironment)
        assertTrue(releasePointingToDev.isEnvironmentIsolationViolation)
        assertFalse(releasePointingToDev.isComplete)

        // 5. Deferred unconfigured PRODUCTION build stays offline-safe without isolation crash
        val deferredProd = CloudEnvironmentResolver.evaluateConfiguration(
            environment = CloudEnvironment.PRODUCTION,
            isFirebaseAppInitialized = false,
            googleAppId = null,
            projectId = null,
            apiKey = null,
            firestoreDatabaseId = null,
            storageBucket = null
        )
        assertFalse(deferredProd.isComplete)
        assertFalse(deferredProd.isEnvironmentIsolationViolation)
        assertTrue(deferredProd.missingComponents.contains("google-services.json"))
    }

    @Test
    fun connectivityStateResolver_distinguishesAllFourStates() {
        val completeConfig = CloudEnvironmentResolver.evaluateConfiguration(
            environment = CloudEnvironment.DEVELOPMENT,
            isFirebaseAppInitialized = true,
            googleAppId = "1:512795073997:android:bb049a0109b72d08a47884",
            projectId = CloudProjectAllowlist.APPROVED_DEV_PROJECT_ID,
            apiKey = "test-api-key",
            firestoreDatabaseId = "(default)",
            storageBucket = "pos-development-7fa10.firebasestorage.app"
        )
        val incompleteProdConfig = CloudEnvironmentResolver.evaluateConfiguration(
            environment = CloudEnvironment.PRODUCTION,
            isFirebaseAppInitialized = false,
            googleAppId = null,
            projectId = null,
            apiKey = null,
            firestoreDatabaseId = null,
            storageBucket = null
        )

        assertEquals(
            CloudConnectivityState.Offline,
            CloudConnectivityStateResolver.resolve(
                hasInternet = false,
                configStatus = completeConfig,
                backendUnavailableReason = null
            )
        )
        assertTrue(
            CloudConnectivityStateResolver.resolve(
                hasInternet = true,
                configStatus = incompleteProdConfig,
                backendUnavailableReason = null
            ) is CloudConnectivityState.CloudConfigurationIncomplete
        )
        assertTrue(
            CloudConnectivityStateResolver.resolve(
                hasInternet = true,
                configStatus = completeConfig,
                backendUnavailableReason = "UNAVAILABLE"
            ) is CloudConnectivityState.CloudServiceUnavailable
        )
        assertEquals(
            CloudConnectivityState.InternetAvailable,
            CloudConnectivityStateResolver.resolve(
                hasInternet = true,
                configStatus = completeConfig,
                backendUnavailableReason = null
            )
        )
    }

    @Test
    fun workManagerPolicy_disablesPhase1UploadsAndEnforcesCostControlledConstraints() {
        assertTrue(CloudSyncWorkPolicy.PHASE_1_UPLOADS_DISABLED)
        val constraints = CloudSyncWorkPolicy.defaultSyncConstraints()
        assertEquals(NetworkType.CONNECTED, constraints.requiredNetworkType)
        assertTrue(constraints.requiresBatteryNotLow())
        val request = CloudSyncWorkPolicy.buildOneTimeSyncRequest()
        assertTrue(request.tags.contains(CloudSyncWorkPolicy.WORK_TAG_CLOUD_SYNC))
    }

    @Test
    fun tenantContracts_matchPathsAndExcludeDocumentIdAndNulls() {
        assertEquals("users/u1", CloudPaths.userProfile("u1"))
        assertEquals("users/u1/private/contact", CloudPaths.userPrivateContact("u1"))
        assertEquals("businesses/b1", CloudPaths.business("b1"))
        assertEquals("businesses/b1/members/u1", CloudPaths.businessMember("b1", "u1"))
        assertEquals("businesses/b1/outlets/o1", CloudPaths.outlet("b1", "o1"))
        assertEquals("businesses/b1/outlets/o1/records/r1", CloudPaths.outletRecord("b1", "o1", "r1"))

        val profileMap = CloudUserProfile(
            id = "u1",
            userId = "u1",
            displayName = "Owner",
            activeBusinessId = null
        ).toCreateMap()
        assertFalse(profileMap.containsKey("id"))
        assertFalse(profileMap.containsKey("activeBusinessId"))

        val bizMap = CloudBusiness(
            id = "b1",
            businessId = "b1",
            ownerUserId = "u1",
            primaryOutletId = "o1",
            displayName = "Test Mart",
            legalName = null
        ).toCreateMap()
        assertFalse(bizMap.containsKey("id"))
        assertFalse(bizMap.containsKey("legalName"))
        assertFalse(bizMap.containsKey("primaryOutletId"))
        assertEquals("FREE", bizMap["planTier"])

        val memberMap = CloudBusinessMember(
            id = "u1",
            businessId = "b1",
            userId = "u1",
            role = CloudBusinessRole.OWNER.name,
            invitedByUserId = "u1"
        ).toCreateMap()
        assertFalse(memberMap.containsKey("id"))

        val outletMap = CloudOutlet(
            id = "o1",
            businessId = "b1",
            outletId = "o1",
            ownerUserId = "u1",
            authorizedMemberUids = listOf("u1"),
            name = "Main",
            code = "M1"
        ).toCreateMap()
        assertFalse(outletMap.containsKey("id"))

        val recordMap = CloudOutletRecord(
            id = "r1",
            businessId = "b1",
            outletId = "o1",
            ownerUserId = "u1",
            authorizedMemberUids = listOf("u1"),
            localRecordKey = "P-1",
            updatedByUserId = "u1",
            deviceId = "dev-1"
        ).toCreateMap()
        assertFalse(recordMap.containsKey("id"))
        assertEquals(false, recordMap["deletedFlag"])
    }

    @Test
    fun structuredErrorHandler_safeForPermissionDeniedLogging() {
        val json = handleFirestoreError(
            IllegalStateException("PERMISSION_DENIED"),
            OperationType.GET,
            "businesses/b1"
        )
        assertTrue(json.contains("PERMISSION_DENIED"))
        assertTrue(json.contains("\"operationType\":\"get\""))
        assertTrue(json.contains("\"path\":\"businesses\\/b1\"") || json.contains("\"path\":\"businesses/b1\""))
    }

    @Test
    fun offlineRoomPosDatabase_remainsOperationalAlongsideLiveDevFirebaseConfig() = runBlocking {
        MarkOsCloudFoundation.initialize(context)
        val db = Room.inMemoryDatabaseBuilder(context, PosDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        localDb = db

        val product = ProductEntity(
            sku = "COF-250",
            name = "Filter Coffee 250g",
            sellingPrice = 185.0,
            category = "Beverages",
            stockQuantity = 24
        )
        val insertedId = db.productDao().insertProduct(product)
        val loaded = db.productDao().getProductById(insertedId)
        assertEquals("Filter Coffee 250g", loaded?.name)
        assertEquals(24, loaded?.stockQuantity)
    }
}

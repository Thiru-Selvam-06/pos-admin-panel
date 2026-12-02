package com.example.data.cloud

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

enum class AppCheckFoundationStatus {
    NOT_CONFIGURED,
    DEBUG_PROVIDER_PREPARED,
    PLAY_INTEGRITY_PREPARED,
    ENFORCED
}

data class CloudFoundationSnapshot(
    val initialized: Boolean = false,
    val configStatus: CloudConfigStatus = CloudEnvironmentResolver.evaluateConfiguration(
        environment = CloudEnvironmentResolver.currentEnvironment(),
        isFirebaseAppInitialized = false,
        googleAppId = null,
        projectId = null,
        apiKey = null,
        firestoreDatabaseId = null,
        storageBucket = null
    ),
    val regionPolicy: CloudRegionPolicy = CloudRegionPolicy(),
    val appCheckStatus: AppCheckFoundationStatus = AppCheckFoundationStatus.NOT_CONFIGURED,
    val authSdkAvailable: Boolean = false,
    val googleSignInOAuthReady: Boolean = false,
    val firestoreSdkAvailable: Boolean = false,
    val storageSdkAvailable: Boolean = false,
    val functionsSdkAvailable: Boolean = false,
    val crashlyticsCollectionEnabled: Boolean = false,
    val messagingAutoInitEnabled: Boolean = false,
    val lastInitializationNote: String? = null
)

/**
 * Safe, offline-first, non-blocking Firebase & Google Cloud foundation initializer for Mark OS.
 *
 * Phase 1 / 1B invariants:
 * - Room remains the primary POS database; POS workflows never wait on Firebase initialization.
 * - Missing google-services.json or firestore_database_id never throws or crashes the app.
 * - Explicit approved project ID allowlist blocks any unapproved or cross-environment project.
 * - Zero Firestore snapshot listeners, zero merchant data uploads, zero auth prompts, and zero
 *   FCM token registrations occur automatically during Phase 1 / 1B.
 * - Firestore is strictly bound to the configured database ID resource (`firestore_database_id`).
 * - App Check provider is prepared (Debug provider in debug builds, Play Integrity in release)
 *   without enforcing prematurely before legitimate app traffic is validated.
 */
object MarkOsCloudFoundation {

    private const val TAG = "MarkOsCloudFoundation"
    private const val FIRESTORE_CACHE_SIZE_BYTES = 40L * 1024L * 1024L // 40 MB bounded cache
    private const val DEBUG_EMULATOR_APP_NAME = "mark_os_debug_emulator"

    private val isInitialized = AtomicBoolean(false)
    private val regionPolicy = CloudRegionPolicy()

    @Volatile
    private var connectivityMonitor: CloudConnectivityMonitor? = null

    @Volatile
    private var firestoreConfigured: Boolean = false

    @Volatile
    private var emulatorSettingsInUse: CloudEmulatorSettings? = null

    private val _snapshot = MutableStateFlow(CloudFoundationSnapshot())
    val snapshot: StateFlow<CloudFoundationSnapshot> = _snapshot.asStateFlow()

    private val _activeBackendTarget = MutableStateFlow(
        if (BuildConfig.DEBUG) CloudBackendTarget.LIVE_DEVELOPMENT
        else CloudBackendTarget.LIVE_PRODUCTION_DEFERRED
    )
    val activeBackendTarget: StateFlow<CloudBackendTarget> = _activeBackendTarget.asStateFlow()

    private val _emulatorSettings = MutableStateFlow(CloudEmulatorSettings())
    val emulatorSettings: StateFlow<CloudEmulatorSettings> = _emulatorSettings.asStateFlow()

    /**
     * Idempotent, fast, non-blocking initialization entry point.
     * Safe to invoke from MainActivity.onCreate() even offline or without google-services.json.
     */
    fun initialize(context: Context): CloudFoundationSnapshot {
        val appContext = context.applicationContext

        if (!isInitialized.compareAndSet(false, true)) {
            return _snapshot.value
        }

        // Start passive ConnectivityManager observation (event-driven, zero polling)
        val monitor = CloudConnectivityMonitor(appContext).also {
            it.startMonitoring()
            connectivityMonitor = it
        }

        val firebaseApp = ensureFirebaseAppSafely(appContext)
        val configStatus = CloudEnvironmentResolver.inspectConfiguration(appContext)

        if (firebaseApp == null) {
            val missingSummary = configStatus.missingComponents.joinToString(", ")
            val offlineSnapshot = CloudFoundationSnapshot(
                initialized = true,
                configStatus = configStatus,
                regionPolicy = regionPolicy,
                appCheckStatus = AppCheckFoundationStatus.NOT_CONFIGURED,
                authSdkAvailable = false,
                googleSignInOAuthReady = false,
                firestoreSdkAvailable = false,
                storageSdkAvailable = false,
                functionsSdkAvailable = false,
                crashlyticsCollectionEnabled = false,
                messagingAutoInitEnabled = false,
                lastInitializationNote = "Offline-first local mode active (missing: $missingSummary)"
            )
            _snapshot.value = offlineSnapshot
            monitor.refreshState()
            return offlineSnapshot
        }

        if (configStatus.isEnvironmentIsolationViolation) {
            val blockedSnapshot = CloudFoundationSnapshot(
                initialized = true,
                configStatus = configStatus,
                regionPolicy = regionPolicy,
                appCheckStatus = AppCheckFoundationStatus.NOT_CONFIGURED,
                authSdkAvailable = false,
                googleSignInOAuthReady = false,
                firestoreSdkAvailable = false,
                storageSdkAvailable = false,
                functionsSdkAvailable = false,
                crashlyticsCollectionEnabled = false,
                messagingAutoInitEnabled = false,
                lastInitializationNote = configStatus.isolationViolationReason
                    ?: "Cloud access blocked by environment isolation guard."
            )
            _snapshot.value = blockedSnapshot
            monitor.refreshState()
            return blockedSnapshot
        }

        val appCheckStatus = configureAppCheckSafely(firebaseApp)
        val crashlyticsEnabled = configureCrashlyticsSafely(configStatus)
        val messagingAutoInit = configureMessagingSafely()
        val firestoreReady = configureFirestoreSafely(firebaseApp, configStatus)
        val authReady = runCatching { FirebaseAuth.getInstance(firebaseApp) }.isSuccess

        val readySnapshot = CloudFoundationSnapshot(
            initialized = true,
            configStatus = configStatus,
            regionPolicy = regionPolicy,
            appCheckStatus = appCheckStatus,
            authSdkAvailable = authReady,
            googleSignInOAuthReady = authReady && configStatus.hasDefaultWebClientId,
            firestoreSdkAvailable = firestoreReady,
            storageSdkAvailable = false, // Storage intentionally unprovisioned on Spark plan in Phase 1B
            functionsSdkAvailable = false, // Cloud Functions intentionally undeployed on Spark plan in Phase 1B
            crashlyticsCollectionEnabled = crashlyticsEnabled,
            messagingAutoInitEnabled = messagingAutoInit,
            lastInitializationNote = if (!configStatus.isComplete) {
                "Firebase initialized with partial config (missing: ${configStatus.missingComponents.joinToString(", ")})"
            } else {
                "Cloud foundation initialized cleanly for ${configStatus.environment.displayName} (${configStatus.projectId} / db=${configStatus.firestoreDatabaseId})"
            }
        )
        _snapshot.value = readySnapshot
        monitor.refreshState()
        return readySnapshot
    }

    fun getConnectivityMonitor(context: Context): CloudConnectivityMonitor {
        connectivityMonitor?.let { return it }
        return synchronized(this) {
            connectivityMonitor ?: CloudConnectivityMonitor(context.applicationContext).also {
                it.startMonitoring()
                connectivityMonitor = it
            }
        }
    }

    /**
     * Explicitly switches between Live Development (`pos-development-7fa10`) and an isolated
     * Debug-Only Firebase Emulator Suite app instance (`mark_os_debug_emulator`).
     *
     * Strictly no-op / returns false in release builds so emulator settings can never affect release.
     */
    fun setDebugEmulatorTarget(
        context: Context,
        enabled: Boolean,
        settings: CloudEmulatorSettings = _emulatorSettings.value
    ): Boolean {
        if (!BuildConfig.DEBUG) {
            _activeBackendTarget.value = CloudBackendTarget.LIVE_PRODUCTION_DEFERRED
            return false
        }
        val sanitized = settings.copy(
            host = settings.sanitizedHost,
            projectId = CloudProjectAllowlist.APPROVED_DEV_PROJECT_ID
        )
        if (!sanitized.isValid()) return false

        _emulatorSettings.value = sanitized
        if (!enabled) {
            _activeBackendTarget.value = CloudBackendTarget.LIVE_DEVELOPMENT
            return true
        }

        val prepared = ensureDebugEmulatorApp(context.applicationContext, sanitized) != null
        if (prepared) {
            _activeBackendTarget.value = CloudBackendTarget.LOCAL_EMULATOR_DEBUG
        }
        return prepared
    }

    /**
     * Returns the active [FirebaseFirestore] for the currently selected backend target
     * (live approved development project by default, or isolated debug emulator if explicitly enabled).
     */
    fun getActiveFirestoreOrNull(context: Context): FirebaseFirestore? {
        if (_activeBackendTarget.value.isEmulator) {
            return getDebugEmulatorFirestoreOrNull(context.applicationContext)
        }
        return getFirestoreOrNull(context)
    }

    /**
     * Returns the active [FirebaseAuth] for the currently selected backend target
     * (live approved development project by default, or isolated debug emulator if explicitly enabled).
     */
    fun getActiveAuthOrNull(context: Context): FirebaseAuth? {
        if (_activeBackendTarget.value.isEmulator) {
            return getDebugEmulatorAuthOrNull(context.applicationContext)
        }
        return getAuthOrNull(context)
    }

    /**
     * Returns the configured live FirebaseFirestore instance ONLY when configuration is complete
     * and passes explicit environment project-ID allowlist validation.
     */
    fun getFirestoreOrNull(context: Context): FirebaseFirestore? {
        val appContext = context.applicationContext
        val config = CloudEnvironmentResolver.inspectConfiguration(appContext)
        if (!config.isComplete) return null
        val app = getDefaultLiveFirebaseAppOrNull(appContext) ?: return null
        val databaseId = config.firestoreDatabaseId ?: return null
        return runCatching {
            FirebaseFirestore.getInstance(app, databaseId)
        }.getOrNull()
    }

    fun getAuthOrNull(context: Context): FirebaseAuth? {
        val appContext = context.applicationContext
        val config = CloudEnvironmentResolver.inspectConfiguration(appContext)
        if (!config.isApprovedProjectForEnvironment || config.isEnvironmentIsolationViolation) return null
        val app = getDefaultLiveFirebaseAppOrNull(appContext) ?: return null
        return runCatching { FirebaseAuth.getInstance(app) }.getOrNull()
    }

    fun getStorageOrNull(context: Context): FirebaseStorage? {
        val appContext = context.applicationContext
        val config = CloudEnvironmentResolver.inspectConfiguration(appContext)
        if (!config.isComplete || config.storageBucket.isNullOrBlank()) return null
        val app = getDefaultLiveFirebaseAppOrNull(appContext) ?: return null
        return runCatching { FirebaseStorage.getInstance(app) }.getOrNull()
    }

    fun getFunctionsOrNull(context: Context): FirebaseFunctions? {
        val appContext = context.applicationContext
        val config = CloudEnvironmentResolver.inspectConfiguration(appContext)
        if (!config.isComplete) return null
        val app = getDefaultLiveFirebaseAppOrNull(appContext) ?: return null
        return runCatching {
            FirebaseFunctions.getInstance(app, regionPolicy.functionsRegion)
        }.getOrNull()
    }

    private fun getDefaultLiveFirebaseAppOrNull(appContext: Context): FirebaseApp? {
        return runCatching {
            FirebaseApp.getApps(appContext).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
        }.getOrNull()
    }

    private fun ensureDebugEmulatorApp(
        appContext: Context,
        settings: CloudEmulatorSettings
    ): FirebaseApp? {
        if (!BuildConfig.DEBUG) return null
        return synchronized(this) {
            runCatching {
                val existing = FirebaseApp.getApps(appContext)
                    .firstOrNull { it.name == DEBUG_EMULATOR_APP_NAME }

                if (existing != null && emulatorSettingsInUse == settings) {
                    return@runCatching existing
                }

                // Tear down prior emulator instance if host/ports changed so settings apply cleanly
                existing?.delete()

                val liveOptions = getDefaultLiveFirebaseAppOrNull(appContext)?.options
                val emulatorOptions = com.google.firebase.FirebaseOptions.Builder()
                    .setProjectId(settings.projectId)
                    .setApplicationId(
                        liveOptions?.applicationId
                            ?: "1:512795073997:android:bb049a0109b72d08a47884"
                    )
                    .setApiKey(liveOptions?.apiKey ?: "emulator-debug-only-key")
                    .build()

                val app = FirebaseApp.initializeApp(appContext, emulatorOptions, DEBUG_EMULATOR_APP_NAME)
                val auth = FirebaseAuth.getInstance(app)
                auth.useEmulator(settings.sanitizedHost, settings.authPort)

                val db = FirebaseFirestore.getInstance(app, CloudProjectAllowlist.APPROVED_DEV_FIRESTORE_DB_ID)
                db.useEmulator(settings.sanitizedHost, settings.firestorePort)
                db.firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        com.google.firebase.firestore.MemoryCacheSettings.newBuilder().build()
                    )
                    .build()

                emulatorSettingsInUse = settings
                app
            }.onFailure { err ->
                runCatching { Log.w(TAG, "Debug emulator setup skipped safely: ${err.message}") }
            }.getOrNull()
        }
    }

    private fun getDebugEmulatorAuthOrNull(appContext: Context): FirebaseAuth? {
        if (!BuildConfig.DEBUG) return null
        val app = ensureDebugEmulatorApp(appContext, _emulatorSettings.value) ?: return null
        return runCatching { FirebaseAuth.getInstance(app) }.getOrNull()
    }

    private fun getDebugEmulatorFirestoreOrNull(appContext: Context): FirebaseFirestore? {
        if (!BuildConfig.DEBUG) return null
        val app = ensureDebugEmulatorApp(appContext, _emulatorSettings.value) ?: return null
        return runCatching {
            FirebaseFirestore.getInstance(app, CloudProjectAllowlist.APPROVED_DEV_FIRESTORE_DB_ID)
        }.getOrNull()
    }

    /**
     * Visible for unit/Robolectric tests to reset singleton state between isolated test cases.
     */
    internal fun resetForTesting() {
        connectivityMonitor?.stopMonitoring()
        connectivityMonitor = null
        firestoreConfigured = false
        emulatorSettingsInUse = null
        _activeBackendTarget.value = if (BuildConfig.DEBUG) {
            CloudBackendTarget.LIVE_DEVELOPMENT
        } else {
            CloudBackendTarget.LIVE_PRODUCTION_DEFERRED
        }
        _emulatorSettings.value = CloudEmulatorSettings()
        isInitialized.set(false)
        _snapshot.value = CloudFoundationSnapshot()
    }

    private fun ensureFirebaseAppSafely(appContext: Context): FirebaseApp? {
        return runCatching {
            val existing = FirebaseApp.getApps(appContext).firstOrNull()
            if (existing != null) {
                existing
            } else if (CloudEnvironmentResolver.hasGoogleServicesResources(appContext)) {
                FirebaseApp.initializeApp(appContext)
            } else {
                null
            }
        }.onFailure { err ->
            runCatching { Log.w(TAG, "FirebaseApp unavailable; continuing in offline-first mode: ${err.message}") }
        }.getOrNull()
    }

    private fun configureFirestoreSafely(
        firebaseApp: FirebaseApp,
        configStatus: CloudConfigStatus
    ): Boolean {
        val databaseId = configStatus.firestoreDatabaseId ?: return false
        if (configStatus.isPotentialProdCrossTalkRisk) return false
        return runCatching {
            val db = FirebaseFirestore.getInstance(firebaseApp, databaseId)
            if (!firestoreConfigured) {
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(FIRESTORE_CACHE_SIZE_BYTES)
                            .build()
                    )
                    .build()
                db.firestoreSettings = settings
                firestoreConfigured = true
            }
            true
        }.onFailure { err ->
            runCatching { Log.w(TAG, "Firestore setup deferred safely: ${err.message}") }
        }.getOrDefault(false)
    }

    private fun configureAppCheckSafely(firebaseApp: FirebaseApp): AppCheckFoundationStatus {
        return runCatching {
            val appCheck = FirebaseAppCheck.getInstance(firebaseApp)
            if (BuildConfig.DEBUG) {
                val debugFactory = resolveDebugAppCheckProviderFactory()
                if (debugFactory != null) {
                    appCheck.installAppCheckProviderFactory(debugFactory)
                    AppCheckFoundationStatus.DEBUG_PROVIDER_PREPARED
                } else {
                    AppCheckFoundationStatus.NOT_CONFIGURED
                }
            } else {
                appCheck.installAppCheckProviderFactory(PlayIntegrityAppCheckProviderFactory.getInstance())
                if (BuildConfig.CLOUD_APP_CHECK_ENFORCED) {
                    AppCheckFoundationStatus.ENFORCED
                } else {
                    AppCheckFoundationStatus.PLAY_INTEGRITY_PREPARED
                }
            }
        }.onFailure { err ->
            runCatching { Log.w(TAG, "App Check preparation skipped safely: ${err.message}") }
        }.getOrDefault(AppCheckFoundationStatus.NOT_CONFIGURED)
    }

    private fun resolveDebugAppCheckProviderFactory(): AppCheckProviderFactory? {
        return runCatching {
            val clazz = Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory")
            val method = clazz.getMethod("getInstance")
            method.invoke(null) as? AppCheckProviderFactory
        }.getOrNull()
    }

    private fun configureCrashlyticsSafely(configStatus: CloudConfigStatus): Boolean {
        // Keep Crashlytics off in development builds, whenever cloud config is incomplete,
        // or when the Crashlytics SDK/Gradle plugin is intentionally excluded in Phase 1.
        val shouldEnable = configStatus.environment.isProduction && configStatus.isComplete
        return runCatching {
            val clazz = Class.forName("com.google.firebase.crashlytics.FirebaseCrashlytics")
            val instance = clazz.getMethod("getInstance").invoke(null) ?: return false
            val setEnabled = clazz.getMethod("setCrashlyticsCollectionEnabled", Boolean::class.javaPrimitiveType)
            setEnabled.invoke(instance, shouldEnable)
            shouldEnable
        }.getOrDefault(false)
    }

    private fun configureMessagingSafely(): Boolean {
        // Phase 1: keep FCM auto-init disabled so no unsolicited token registration occurs.
        runCatching {
            FirebaseMessaging.getInstance().isAutoInitEnabled = false
        }
        return false
    }
}

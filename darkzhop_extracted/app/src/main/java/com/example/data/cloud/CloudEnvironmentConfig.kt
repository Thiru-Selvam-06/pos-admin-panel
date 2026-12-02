package com.example.data.cloud

import android.content.Context
import com.example.BuildConfig
import com.google.firebase.FirebaseApp

/**
 * Clean environment separation between Development and Production without Gradle product flavors.
 *
 * Isolation strategy:
 * - Build-type separation: debug -> DEVELOPMENT, release -> PRODUCTION.
 * - Config file separation via Google Services plugin source sets:
 *     - Development Firebase project: app/src/debug/google-services.json
 *     - Production Firebase project:  app/src/release/google-services.json (deferred)
 * - Explicit approved project ID allowlist prevents debug builds from connecting to unapproved
 *   or production projects and prevents release builds from ever connecting to development.
 */
enum class CloudEnvironment(
    val id: String,
    val displayName: String,
    val isProduction: Boolean
) {
    DEVELOPMENT(id = "development", displayName = "Development", isProduction = false),
    PRODUCTION(id = "production", displayName = "Production", isProduction = true);

    companion object {
        fun fromRaw(raw: String?, isDebugBuild: Boolean): CloudEnvironment {
            val normalized = raw?.trim()?.lowercase()
            return when (normalized) {
                PRODUCTION.id -> PRODUCTION
                DEVELOPMENT.id -> DEVELOPMENT
                else -> if (isDebugBuild) DEVELOPMENT else PRODUCTION
            }
        }
    }
}

/**
 * Explicit environment-to-project-ID allowlist (never relies solely on naming conventions).
 *
 * - Development is strictly pinned to the approved POS-development project ID (`pos-development-7fa10`).
 * - Production remains intentionally empty until a dedicated production Firebase project is approved
 *   and provisioned in a later phase.
 */
object CloudProjectAllowlist {
    const val APPROVED_DEV_PROJECT_ID = "pos-development-7fa10"
    const val APPROVED_DEV_FIRESTORE_DB_ID = "(default)"
    const val APPROVED_DEV_REGION = "asia-south1"

    val APPROVED_DEVELOPMENT_PROJECT_IDS: Set<String> = setOf(
        APPROVED_DEV_PROJECT_ID
    )

    val APPROVED_DEVELOPMENT_FIRESTORE_DB_IDS: Set<String> = setOf(
        APPROVED_DEV_FIRESTORE_DB_ID
    )

    val APPROVED_PRODUCTION_PROJECT_IDS: Set<String> = emptySet()

    val APPROVED_PRODUCTION_FIRESTORE_DB_IDS: Set<String> = emptySet()
}

/**
 * Approved India-serving cloud region defaults for Mark OS.
 *
 * Primary region: asia-south1 (Mumbai).
 * Secondary region: asia-south2 (Delhi).
 */
data class CloudRegionPolicy(
    val primaryRegion: String = CloudProjectAllowlist.APPROVED_DEV_REGION,
    val secondaryRegion: String = "asia-south2",
    val functionsRegion: String = CloudProjectAllowlist.APPROVED_DEV_REGION
)

/**
 * Snapshot of resolved Firebase / Google Cloud configuration state on this device.
 */
data class CloudConfigStatus(
    val environment: CloudEnvironment,
    val isFirebaseAppInitialized: Boolean,
    val hasGoogleAppId: Boolean,
    val hasProjectId: Boolean,
    val hasApiKey: Boolean,
    val hasDefaultWebClientId: Boolean,
    val projectId: String?,
    val firestoreDatabaseId: String?,
    val firestoreRegion: String?,
    val storageBucket: String?,
    val isApprovedProjectForEnvironment: Boolean,
    val isApprovedDatabaseForEnvironment: Boolean = false,
    val isEnvironmentIsolationViolation: Boolean,
    val isolationViolationReason: String?,
    val missingComponents: List<String>
) {
    val isPotentialProdCrossTalkRisk: Boolean
        get() = isEnvironmentIsolationViolation

    val isComplete: Boolean
        get() = isFirebaseAppInitialized &&
            hasGoogleAppId &&
            hasProjectId &&
            hasApiKey &&
            !firestoreDatabaseId.isNullOrBlank() &&
            isApprovedProjectForEnvironment &&
            isApprovedDatabaseForEnvironment &&
            !isEnvironmentIsolationViolation
}

object CloudEnvironmentResolver {

    private val PLACEHOLDER_PROJECT_IDS = setOf(
        "remixed-project-id",
        "your-project-id",
        "placeholder",
        "demo-project"
    )

    fun currentEnvironment(): CloudEnvironment =
        CloudEnvironment.fromRaw(BuildConfig.CLOUD_ENVIRONMENT, BuildConfig.DEBUG)

    fun inspectConfiguration(context: Context): CloudConfigStatus {
        val appContext = context.applicationContext
        val environment = currentEnvironment()

        // Inspect strictly the default live FirebaseApp, never the isolated debug emulator instance.
        val initializedApp = runCatching {
            FirebaseApp.getApps(appContext).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
        }.getOrNull()
        val options = initializedApp?.options

        val resGoogleAppId = readOptionalStringResource(appContext, "google_app_id")
        val resProjectId = readOptionalStringResource(appContext, "project_id")
        val resApiKey = readOptionalStringResource(appContext, "google_api_key")
        val resStorageBucket = readOptionalStringResource(appContext, "google_storage_bucket")
        val resDefaultWebClientId = readOptionalStringResource(appContext, "default_web_client_id")
        val resFirestoreDbId = readOptionalStringResource(appContext, "firestore_database_id")
        val resFirestoreRegion = readOptionalStringResource(appContext, "cloud_firestore_region")

        val googleAppId = options?.applicationId?.takeIf { it.isNotBlank() } ?: resGoogleAppId
        val projectId = options?.projectId?.takeIf { it.isNotBlank() } ?: resProjectId
        val apiKey = options?.apiKey?.takeIf { it.isNotBlank() } ?: resApiKey
        val storageBucket = options?.storageBucket?.takeIf { it.isNotBlank() } ?: resStorageBucket

        val isPlaceholderProject = projectId != null &&
            PLACEHOLDER_PROJECT_IDS.any { projectId.equals(it, ignoreCase = true) }

        return evaluateConfiguration(
            environment = environment,
            isFirebaseAppInitialized = initializedApp != null && !isPlaceholderProject,
            googleAppId = googleAppId,
            projectId = projectId?.takeUnless { isPlaceholderProject },
            apiKey = apiKey,
            defaultWebClientId = resDefaultWebClientId,
            firestoreDatabaseId = resFirestoreDbId,
            firestoreRegion = resFirestoreRegion,
            storageBucket = storageBucket
        )
    }

    /**
     * Pure deterministic evaluator for configuration completeness and explicit project + database
     * allowlist isolation. Prevents accidental connection to unapproved projects or auto-provisioned
     * named databases (such as AI Studio Enterprise databases).
     */
    fun evaluateConfiguration(
        environment: CloudEnvironment,
        isFirebaseAppInitialized: Boolean,
        googleAppId: String?,
        projectId: String?,
        apiKey: String?,
        firestoreDatabaseId: String?,
        storageBucket: String?,
        defaultWebClientId: String? = null,
        firestoreRegion: String? = null,
        approvedDevProjectIds: Set<String> = CloudProjectAllowlist.APPROVED_DEVELOPMENT_PROJECT_IDS,
        approvedProdProjectIds: Set<String> = CloudProjectAllowlist.APPROVED_PRODUCTION_PROJECT_IDS,
        approvedDevDatabaseIds: Set<String> = CloudProjectAllowlist.APPROVED_DEVELOPMENT_FIRESTORE_DB_IDS,
        approvedProdDatabaseIds: Set<String> = CloudProjectAllowlist.APPROVED_PRODUCTION_FIRESTORE_DB_IDS
    ): CloudConfigStatus {
        val hasAppId = !googleAppId.isNullOrBlank()
        val hasProject = !projectId.isNullOrBlank()
        val hasKey = !apiKey.isNullOrBlank()
        val hasWebClient = !defaultWebClientId.isNullOrBlank()
        val cleanProjectId = projectId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanDbId = firestoreDatabaseId?.trim()?.takeIf { it.isNotEmpty() }
        val cleanRegion = firestoreRegion?.trim()?.takeIf { it.isNotEmpty() }

        val projectValidation = validateProjectForEnvironment(
            environment = environment,
            projectId = cleanProjectId,
            approvedDevProjectIds = approvedDevProjectIds,
            approvedProdProjectIds = approvedProdProjectIds
        )
        val databaseValidation = validateDatabaseForEnvironment(
            environment = environment,
            firestoreDatabaseId = cleanDbId,
            approvedDevDatabaseIds = approvedDevDatabaseIds,
            approvedProdDatabaseIds = approvedProdDatabaseIds
        )

        val isViolation = projectValidation.isViolation || databaseValidation.isViolation
        val violationReason = listOfNotNull(projectValidation.reason, databaseValidation.reason)
            .joinToString(" ")
            .takeIf { it.isNotBlank() }

        val missing = buildList {
            if (!hasAppId || !hasProject || !hasKey) {
                add("google-services.json")
            }
            if (!isFirebaseAppInitialized) {
                add("FirebaseApp")
            }
            if (cleanDbId == null) {
                add("firestore_database_id")
            }
            if (projectValidation.isViolation) {
                add("approved_project_id_for_${environment.id}")
            }
            if (databaseValidation.isViolation) {
                add("approved_firestore_database_id_for_${environment.id}")
            }
        }

        return CloudConfigStatus(
            environment = environment,
            isFirebaseAppInitialized = isFirebaseAppInitialized,
            hasGoogleAppId = hasAppId,
            hasProjectId = hasProject,
            hasApiKey = hasKey,
            hasDefaultWebClientId = hasWebClient,
            projectId = cleanProjectId,
            firestoreDatabaseId = cleanDbId,
            firestoreRegion = cleanRegion,
            storageBucket = storageBucket?.takeIf { it.isNotBlank() },
            isApprovedProjectForEnvironment = projectValidation.isApproved,
            isApprovedDatabaseForEnvironment = databaseValidation.isApproved,
            isEnvironmentIsolationViolation = isViolation,
            isolationViolationReason = violationReason,
            missingComponents = missing
        )
    }

    data class EnvironmentProjectValidation(
        val isApproved: Boolean,
        val isViolation: Boolean,
        val reason: String?
    )

    /**
     * Explicit project ID allowlist guard ensuring:
     * 1. Development (debug) builds connect ONLY to explicitly approved development project IDs.
     * 2. Production (release) builds NEVER connect to any development project ID or unapproved project ID.
     * 3. Unconfigured environments (projectId == null) stay safely offline without flagging a cross-talk violation.
     */
    fun validateProjectForEnvironment(
        environment: CloudEnvironment,
        projectId: String?,
        approvedDevProjectIds: Set<String> = CloudProjectAllowlist.APPROVED_DEVELOPMENT_PROJECT_IDS,
        approvedProdProjectIds: Set<String> = CloudProjectAllowlist.APPROVED_PRODUCTION_PROJECT_IDS
    ): EnvironmentProjectValidation {
        val cleanId = projectId?.trim()?.takeIf { it.isNotEmpty() }
            ?: return EnvironmentProjectValidation(isApproved = false, isViolation = false, reason = null)

        return when (environment) {
            CloudEnvironment.DEVELOPMENT -> {
                when {
                    cleanId in approvedProdProjectIds -> EnvironmentProjectValidation(
                        isApproved = false,
                        isViolation = true,
                        reason = "Development build blocked from connecting to Production project '$cleanId'."
                    )
                    cleanId !in approvedDevProjectIds -> EnvironmentProjectValidation(
                        isApproved = false,
                        isViolation = true,
                        reason = "Project '$cleanId' is not in the approved Development allowlist."
                    )
                    else -> EnvironmentProjectValidation(
                        isApproved = true,
                        isViolation = false,
                        reason = null
                    )
                }
            }
            CloudEnvironment.PRODUCTION -> {
                when {
                    cleanId in approvedDevProjectIds -> EnvironmentProjectValidation(
                        isApproved = false,
                        isViolation = true,
                        reason = "Release build blocked from connecting to Development project '$cleanId'."
                    )
                    cleanId !in approvedProdProjectIds -> EnvironmentProjectValidation(
                        isApproved = false,
                        isViolation = true,
                        reason = "Project '$cleanId' is not in the approved Production allowlist (production deferred)."
                    )
                    else -> EnvironmentProjectValidation(
                        isApproved = true,
                        isViolation = false,
                        reason = null
                    )
                }
            }
        }
    }

    /**
     * Explicit Firestore database ID allowlist guard ensuring the application ONLY connects to
     * explicitly approved database IDs (e.g., `(default)` in `pos-development-7fa10`) and blocks
     * any accidental connection or fallback to unapproved named databases (such as auto-provisioned
     * AI Studio Enterprise databases).
     */
    fun validateDatabaseForEnvironment(
        environment: CloudEnvironment,
        firestoreDatabaseId: String?,
        approvedDevDatabaseIds: Set<String> = CloudProjectAllowlist.APPROVED_DEVELOPMENT_FIRESTORE_DB_IDS,
        approvedProdDatabaseIds: Set<String> = CloudProjectAllowlist.APPROVED_PRODUCTION_FIRESTORE_DB_IDS
    ): EnvironmentProjectValidation {
        val cleanDbId = firestoreDatabaseId?.trim()?.takeIf { it.isNotEmpty() }
            ?: return EnvironmentProjectValidation(isApproved = false, isViolation = false, reason = null)

        return when (environment) {
            CloudEnvironment.DEVELOPMENT -> {
                if (cleanDbId in approvedDevDatabaseIds) {
                    EnvironmentProjectValidation(isApproved = true, isViolation = false, reason = null)
                } else {
                    EnvironmentProjectValidation(
                        isApproved = false,
                        isViolation = true,
                        reason = "Firestore database '$cleanDbId' is not in the approved Development allowlist (approved: ${approvedDevDatabaseIds.joinToString()})."
                    )
                }
            }
            CloudEnvironment.PRODUCTION -> {
                if (cleanDbId in approvedProdDatabaseIds) {
                    EnvironmentProjectValidation(isApproved = true, isViolation = false, reason = null)
                } else {
                    EnvironmentProjectValidation(
                        isApproved = false,
                        isViolation = true,
                        reason = "Firestore database '$cleanDbId' is not in the approved Production allowlist (production deferred)."
                    )
                }
            }
        }
    }

    fun hasGoogleServicesResources(context: Context): Boolean {
        val appContext = context.applicationContext
        val appId = readOptionalStringResource(appContext, "google_app_id")
        val apiKey = readOptionalStringResource(appContext, "google_api_key")
        val projectId = readOptionalStringResource(appContext, "project_id")
        return !appId.isNullOrBlank() &&
            !apiKey.isNullOrBlank() &&
            !projectId.isNullOrBlank() &&
            PLACEHOLDER_PROJECT_IDS.none { projectId.equals(it, ignoreCase = true) }
    }

    internal fun readOptionalStringResource(context: Context, resourceName: String): String? {
        return runCatching {
            val resId = context.resources.getIdentifier(resourceName, "string", context.packageName)
            if (resId == 0) null else context.getString(resId).trim().takeIf { it.isNotEmpty() }
        }.getOrNull()
    }
}

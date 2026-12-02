package com.example.data.cloud

import com.example.BuildConfig

/**
 * Explicit backend target separation for development builds.
 *
 * - Release builds ALWAYS resolve to [LIVE_PRODUCTION_DEFERRED] and can never activate the emulator.
 * - Debug builds default strictly to [LIVE_DEVELOPMENT] (`pos-development-7fa10`) and only switch
 *   to [LOCAL_EMULATOR_DEBUG] upon explicit developer selection.
 */
enum class CloudBackendTarget {
    LIVE_DEVELOPMENT,
    LOCAL_EMULATOR_DEBUG,
    LIVE_PRODUCTION_DEFERRED;

    val isEmulator: Boolean
        get() = this == LOCAL_EMULATOR_DEBUG && BuildConfig.DEBUG
}

/**
 * Explicit debug-only Firebase Emulator Suite connection settings.
 * Uses consistent project identity (`pos-development-7fa10`) and isolated in-memory cache so
 * synthetic emulator data can never mix with or leak into live Firebase.
 */
data class CloudEmulatorSettings(
    val host: String = DEFAULT_ANDROID_EMULATOR_HOST,
    val authPort: Int = DEFAULT_AUTH_EMULATOR_PORT,
    val firestorePort: Int = DEFAULT_FIRESTORE_EMULATOR_PORT,
    val projectId: String = CloudProjectAllowlist.APPROVED_DEV_PROJECT_ID
) {
    val sanitizedHost: String
        get() = host.trim().ifEmpty { DEFAULT_ANDROID_EMULATOR_HOST }

    fun isValid(): Boolean =
        sanitizedHost.isNotBlank() &&
            authPort in 1..65535 &&
            firestorePort in 1..65535 &&
            projectId == CloudProjectAllowlist.APPROVED_DEV_PROJECT_ID

    companion object {
        const val DEFAULT_ANDROID_EMULATOR_HOST = "10.0.2.2"
        const val DEFAULT_AUTH_EMULATOR_PORT = 9099
        const val DEFAULT_FIRESTORE_EMULATOR_PORT = 8085
    }
}

/**
 * Comprehensive, distinguishable application-side cloud connection states (Phase 2A).
 *
 * Crucial honesty invariants:
 * - [CLOUD_DATABASE_CONNECTION_VERIFIED] is reached ONLY after an authorized, server-confirmed
 *   Firestore read/write (`Source.SERVER` / `!metadata.isFromCache`).
 * - SDK initialization alone only yields [CONFIGURED_NOT_AUTHENTICATED].
 * - Device internet presence alone never implies [CLOUD_DATABASE_CONNECTION_VERIFIED].
 */
enum class CloudConnectionState {
    CLOUD_CONFIGURATION_UNAVAILABLE,
    CONFIGURED_NOT_AUTHENTICATED,
    AUTHENTICATION_IN_PROGRESS,
    AUTHENTICATED,
    DATABASE_AUTHORIZATION_PENDING,
    CLOUD_CONNECTION_IN_PROGRESS,
    CLOUD_DATABASE_CONNECTION_VERIFIED,
    OFFLINE,
    PERMISSION_DENIED,
    AUTHENTICATION_EXPIRED,
    CLOUD_SERVICE_UNAVAILABLE,
    CONFIGURATION_ERROR
}

enum class LocalDatabaseStatus {
    AVAILABLE
}

enum class CloudAccountStatus {
    UNAVAILABLE,
    CONFIGURATION_ERROR,
    NOT_CONNECTED,
    SIGNING_IN,
    CONNECTED,
    EXPIRED
}

enum class CloudDatabaseStatus {
    UNAVAILABLE,
    CONFIGURATION_ERROR,
    OFFLINE,
    AWAITING_AUTHORIZATION,
    CONNECTING,
    VERIFIED,
    PERMISSION_DENIED,
    SERVICE_UNAVAILABLE
}

enum class CloudBackupStatus {
    NOT_ENABLED,
    PENDING_CHANGES,
    SYNCING,
    SYNCED,
    OFFLINE_QUEUED,
    SYNC_ERROR
}

enum class DeviceSyncStatus {
    NOT_ENABLED,
    CONNECTING,
    REALTIME_ACTIVE,
    OFFLINE,
    PAUSED_PERMISSION,
    ERROR
}

/**
 * Distinguishes genuine server-confirmed Firestore responses from local cache or unverified state.
 */
enum class CloudDataSourceOrigin {
    NONE,
    CACHE,
    SERVER
}

/**
 * Genuine Firebase authenticated identity populated strictly from `FirebaseUser`.
 * Never fabricated and strictly separated from local Room merchant identity.
 */
data class AuthenticatedCloudAccount(
    val uid: String,
    val displayName: String?,
    val email: String?,
    val isEmailVerified: Boolean,
    val providerIds: List<String>,
    val phoneNumber: String? = null
) {
    /** Safe masked UID reference for UI/diagnostics without leaking tokens or raw PII. */
    val shortUidPreview: String
        get() = if (uid.length <= 10) uid else "${uid.take(6)}...${uid.takeLast(4)}"

    val hasPhoneProvider: Boolean
        get() = providerIds.any { it.equals("phone", ignoreCase = true) } || !phoneNumber.isNullOrBlank()

    val hasGoogleProvider: Boolean
        get() = providerIds.any { it.equals("google.com", ignoreCase = true) }

    val primaryIdentityLabel: String
        get() = phoneNumber?.takeIf { it.isNotBlank() }
            ?: email?.takeIf { it.isNotBlank() }
            ?: displayName?.takeIf { it.isNotBlank() }
            ?: shortUidPreview
}

/**
 * Authoritative app-level session gate mode persisted across app restarts.
 *
 * - [AUTH_REQUIRED]: Fresh install or explicitly logged out; app MUST open authentication entry
 *   and NEVER reopen a previously logged-out workspace on Back or cold restart.
 * - [AUTHENTICATED]: Signed in with Firebase Auth (Phone or Google); auto-restores session on launch.
 * - [LOCAL_ONLY]: Explicitly selected offline local-only mode; strictly isolated from any
 *   previously authenticated cloud workspace.
 */
enum class CloudAppSessionMode {
    AUTH_REQUIRED,
    AUTHENTICATED,
    LOCAL_ONLY
}

/**
 * Customer-facing authentication & onboarding entry destinations (Phase 4A).
 */
enum class AuthEntryDestination {
    WELCOME,
    PHONE_LOGIN,
    CREATE_ACCOUNT,
    OTP_VERIFICATION,
    POST_AUTH_SETUP
}

/**
 * Reactive UI state for the real Firebase Phone Auth (`PhoneAuthProvider`) flow.
 * Never holds hardcoded test numbers or OTP codes.
 */
data class PhoneAuthUiState(
    val rawPhoneInput: String = "",
    val normalizedE164Phone: String? = null,
    val pendingUserName: String = "",
    val isCreateAccountFlow: Boolean = false,
    val isLinkingFlow: Boolean = false,
    val verificationId: String? = null,
    val isSendingOtp: Boolean = false,
    val isVerifyingOtp: Boolean = false,
    val resendCooldownSeconds: Int = 0,
    val isSessionExpired: Boolean = false,
    val inlineError: String? = null,
    val inlineInfo: String? = null
) {
    val canResendOtp: Boolean
        get() = !isSendingOtp && !isVerifyingOtp && resendCooldownSeconds <= 0 && !normalizedE164Phone.isNullOrBlank()
}

/**
 * Non-sensitive debug diagnostics safe for display in Debug Sync & Devices without exposing
 * Firebase ID tokens, OAuth credentials, emails, phone numbers, or merchant financial data.
 */
data class CloudDiagnosticInfo(
    val environmentLabel: String = CloudEnvironmentResolver.currentEnvironment().displayName,
    val backendTarget: CloudBackendTarget = if (BuildConfig.DEBUG) {
        CloudBackendTarget.LIVE_DEVELOPMENT
    } else {
        CloudBackendTarget.LIVE_PRODUCTION_DEFERRED
    },
    val projectId: String? = null,
    val firestoreDatabaseId: String? = null,
    val region: String? = null,
    val lastOperation: String? = null,
    val lastErrorCode: String? = null,
    val lastPath: String? = null,
    val dataSourceOrigin: CloudDataSourceOrigin = CloudDataSourceOrigin.NONE,
    val lastVerifiedEpochMs: Long? = null
)

/**
 * Summary of an explicit synthetic development business registration attempt.
 * Preserves stable [businessId] and [outletId] across retries to prevent partial/duplicate setup.
 */
data class SyntheticBusinessDraftState(
    val businessId: String,
    val outletId: String,
    val businessDisplayName: String,
    val outletName: String,
    val outletCode: String,
    val isSubmitting: Boolean = false,
    val isServerVerified: Boolean = false,
    val statusMessage: String? = null
)

/**
 * Complete UI state for app-level authentication, post-auth workspace routing, and
 * `Account -> Sync & Devices`.
 * Keeps local POS store identity, Firebase Auth identity, Cloud User Profile, and Cloud Business
 * Memberships cleanly separated.
 */
data class CloudConnectionUiState(
    val overallState: CloudConnectionState = CloudConnectionState.CLOUD_CONFIGURATION_UNAVAILABLE,
    val localDatabaseStatus: LocalDatabaseStatus = LocalDatabaseStatus.AVAILABLE,
    val cloudAccountStatus: CloudAccountStatus = CloudAccountStatus.NOT_CONNECTED,
    val cloudDatabaseStatus: CloudDatabaseStatus = CloudDatabaseStatus.AWAITING_AUTHORIZATION,
    val cloudBackupStatus: CloudBackupStatus = CloudBackupStatus.NOT_ENABLED,
    val deviceSyncStatus: DeviceSyncStatus = DeviceSyncStatus.NOT_ENABLED,
    val backendTarget: CloudBackendTarget = if (BuildConfig.DEBUG) {
        CloudBackendTarget.LIVE_DEVELOPMENT
    } else {
        CloudBackendTarget.LIVE_PRODUCTION_DEFERRED
    },
    val emulatorSettings: CloudEmulatorSettings = CloudEmulatorSettings(),
    val isNetworkOnline: Boolean = false,
    val sessionMode: CloudAppSessionMode = CloudAppSessionMode.AUTH_REQUIRED,
    val hasCompletedInitialSessionCheck: Boolean = false,
    val hadPreviousAuthenticatedSessionOnDevice: Boolean = false,
    val authEntryDestination: AuthEntryDestination = AuthEntryDestination.WELCOME,
    val phoneAuth: PhoneAuthUiState = PhoneAuthUiState(),
    val isLoggingOut: Boolean = false,
    val pendingUnsyncedChangesCount: Int = 0,
    val syncedRecordsCount: Int = 0,
    val failedSyncChangesCount: Int = 0,
    val lastSyncedEpochMs: Long? = null,
    val syncStatusDetail: String? = null,
    val isManualSyncInProgress: Boolean = false,
    val postAuthSetupDismissed: Boolean = false,
    val authenticatedAccount: AuthenticatedCloudAccount? = null,
    val userProfile: CloudUserProfile? = null,
    val privateContact: CloudUserPrivateContact? = null,
    val userProfileExistsOnServer: Boolean? = null,
    val userProfileDataOrigin: CloudDataSourceOrigin = CloudDataSourceOrigin.NONE,
    val businessMemberships: List<CloudUserBusinessMembershipIndex> = emptyList(),
    val activeBusinessId: String? = null,
    val activeOutletId: String? = null,
    val activeBusiness: CloudBusiness? = null,
    val activeBusinessOutlets: List<CloudOutlet> = emptyList(),
    val isLoadingBusinessContext: Boolean = false,
    val pendingInvitations: List<CloudBusinessInvitation> = emptyList(),
    val sentInvitations: List<CloudBusinessInvitation> = emptyList(),
    val businessMembers: List<CloudBusinessMember> = emptyList(),
    val isLoadingTeamAccess: Boolean = false,
    val isSubmittingTeamAction: Boolean = false,
    val teamAccessFeedback: String? = null,
    val teamAccessError: String? = null,
    val businessRegistrationDraft: CloudBusinessRegistrationDraft? = null,
    val showBusinessRegistrationDialog: Boolean = false,
    val isRegisteringBusiness: Boolean = false,
    val isAuthLoading: Boolean = false,
    val isDatabaseOperationInProgress: Boolean = false,
    val statusMessage: String? = null,
    val actionGuidance: String? = null,
    val lastError: ClassifiedCloudError? = null,
    val showProfileCreateConfirmDialog: Boolean = false,
    val showLocalToCloudImportDialog: Boolean = false,
    val localImportPreview: LocalToCloudImportPreview? = null,
    val isImportingLocalData: Boolean = false,
    val lastLocalImportResult: LocalToCloudImportResult? = null,
    val localImportError: String? = null,
    val syntheticBusinessDraft: SyntheticBusinessDraftState? = null,
    val currentMemberRecord: CloudBusinessMember? = null,
    val diagnostics: CloudDiagnosticInfo = CloudDiagnosticInfo()
) {
    val isSignedIn: Boolean
        get() = authenticatedAccount != null

    val isServerDatabaseVerified: Boolean
        get() = overallState == CloudConnectionState.CLOUD_DATABASE_CONNECTION_VERIFIED &&
            userProfileDataOrigin == CloudDataSourceOrigin.SERVER

    val activeMemberships: List<CloudUserBusinessMembershipIndex>
        get() = businessMemberships.filter { it.status == CloudMembershipStatus.ACTIVE.name }

    val activeMembership: CloudUserBusinessMembershipIndex?
        get() = activeMemberships.firstOrNull { it.businessId == activeBusinessId }

    val activeMemberDoc: CloudBusinessMember?
        get() = currentMemberRecord?.takeIf {
            it.businessId == activeBusinessId && it.userId == authenticatedAccount?.uid
        } ?: businessMembers.firstOrNull {
            it.userId == authenticatedAccount?.uid &&
                it.businessId == activeBusinessId
        }

    val activeRole: CloudBusinessRole?
        get() = activeMemberDoc
            ?.takeIf { it.status == CloudMembershipStatus.ACTIVE.name }
            ?.role
            ?.let { CloudBusinessRole.parseOrDefault(it) }
            ?: activeMembership?.role?.let { CloudBusinessRole.parseOrDefault(it) }

    val isOwnerOfActiveBusiness: Boolean
        get() = activeBusinessId != null &&
            (activeRole == CloudBusinessRole.OWNER || activeBusiness?.ownerUserId == authenticatedAccount?.uid)

    val effectivePermissions: Set<String>
        get() {
            if (activeBusinessId == null) return com.example.data.model.MarkOsPermission.ALL_KEYS
            if (isOwnerOfActiveBusiness) return com.example.data.model.MarkOsPermission.ALL_KEYS
            val member = activeMemberDoc
            if (member != null && member.status != CloudMembershipStatus.ACTIVE.name) {
                return emptySet()
            }
            val role = activeRole ?: CloudBusinessRole.CASHIER
            return com.example.data.model.MarkOsPermissionRegistry.effectivePermissionsForCloudMember(
                role = role,
                storedPermissions = member?.permissions,
                permissionsCustomized = member?.permissionsCustomized ?: false
            )
        }

    fun hasCloudPermission(permission: com.example.data.model.MarkOsPermission): Boolean {
        if (activeBusinessId == null || isOwnerOfActiveBusiness) return true
        return permission.key in effectivePermissions
    }

    fun hasCloudPermissionKey(permissionKey: String): Boolean {
        if (activeBusinessId == null || isOwnerOfActiveBusiness) return true
        return permissionKey in effectivePermissions
    }

    val canManageTeamAccess: Boolean
        get() = isOwnerOfActiveBusiness ||
            (activeRole == CloudBusinessRole.MANAGER &&
                hasCloudPermission(com.example.data.model.MarkOsPermission.VIEW_OPERATIONAL_STAFF))

    val activeBusinessDisplayTitle: String
        get() = activeBusiness?.displayName?.takeIf { it.isNotBlank() }
            ?: activeMembership?.businessDisplayName?.takeIf { it.isNotBlank() }
            ?: ""

    val hasPendingInvitations: Boolean
        get() = pendingInvitations.isNotEmpty()

    val activeOutlet: CloudOutlet?
        get() = activeBusinessOutlets.firstOrNull { it.outletId == activeOutletId }
            ?: activeBusinessOutlets.firstOrNull { it.status == CloudOutletStatus.ACTIVE.name }

    val needsBusinessSelection: Boolean
        get() = isSignedIn &&
            activeMemberships.size > 1 &&
            activeBusinessId == null

    val needsProfileDisplayNameCompletion: Boolean
        get() = isSignedIn &&
            userProfileExistsOnServer == false &&
            userProfile?.displayName.isNullOrBlank() &&
            authenticatedAccount?.displayName.isNullOrBlank()

    /**
     * True when the app must show the customer-facing authentication entry screens
     * (Welcome, Phone Login, Create Account, or OTP Verification).
     */
    val shouldShowAuthGate: Boolean
        get() = sessionMode == CloudAppSessionMode.AUTH_REQUIRED && !isSignedIn

    /**
     * True right after sign-in when the user needs to complete their name, pick from multiple
     * authorized businesses, or decide whether to create a business / check staff invites.
     * Returning users with an active single business bypass this seamlessly.
     */
    val shouldShowPostAuthSetup: Boolean
        get() = isSignedIn &&
            sessionMode == CloudAppSessionMode.AUTHENTICATED &&
            !postAuthSetupDismissed &&
            (
                authEntryDestination == AuthEntryDestination.POST_AUTH_SETUP ||
                    needsBusinessSelection ||
                    needsProfileDisplayNameCompletion ||
                    (activeMemberships.isEmpty() && pendingInvitations.isNotEmpty())
                )

    val canRetryLastFailure: Boolean
        get() = lastError != null && !lastError.isPermanent && !isAuthLoading && !isDatabaseOperationInProgress
}

/**
 * Pure deterministic state resolver mapping foundation config, connectivity, auth session,
 * and genuine server-confirmed Firestore verification results into exact Phase 2A states.
 */
object CloudConnectionStateResolver {

    data class ResolvedStatuses(
        val overallState: CloudConnectionState,
        val localDatabaseStatus: LocalDatabaseStatus,
        val cloudAccountStatus: CloudAccountStatus,
        val cloudDatabaseStatus: CloudDatabaseStatus,
        val cloudBackupStatus: CloudBackupStatus,
        val deviceSyncStatus: DeviceSyncStatus
    )

    fun resolve(
        configStatus: CloudConfigStatus,
        isEmulatorTarget: Boolean,
        isNetworkOnline: Boolean,
        isAuthLoading: Boolean,
        isDatabaseOperationInProgress: Boolean,
        authenticatedAccount: AuthenticatedCloudAccount?,
        hasVerifiedServerOperation: Boolean,
        dataSourceOrigin: CloudDataSourceOrigin,
        lastError: ClassifiedCloudError?,
        syncEnabledForWorkspace: Boolean = false,
        pendingSyncCount: Int = 0,
        failedSyncCount: Int = 0,
        isSyncInProgress: Boolean = false,
        isRealtimeSyncActive: Boolean = false,
        hasSyncPermissionError: Boolean = false,
        lastSyncErrorMessage: String? = null
    ): ResolvedStatuses {
        val localStatus = LocalDatabaseStatus.AVAILABLE
        val backupStatus = resolveBackupStatus(
            syncEnabledForWorkspace = syncEnabledForWorkspace,
            authenticatedAccount = authenticatedAccount,
            isNetworkOnline = isNetworkOnline,
            isEmulatorTarget = isEmulatorTarget,
            pendingSyncCount = pendingSyncCount,
            failedSyncCount = failedSyncCount,
            isSyncInProgress = isSyncInProgress,
            lastSyncErrorMessage = lastSyncErrorMessage
        )
        val syncStatus = resolveDeviceSyncStatus(
            syncEnabledForWorkspace = syncEnabledForWorkspace,
            authenticatedAccount = authenticatedAccount,
            isNetworkOnline = isNetworkOnline,
            isEmulatorTarget = isEmulatorTarget,
            isSyncInProgress = isSyncInProgress,
            isRealtimeSyncActive = isRealtimeSyncActive,
            hasSyncPermissionError = hasSyncPermissionError,
            lastSyncErrorMessage = lastSyncErrorMessage
        )

        // 1. Environment / configuration validation (skipped only when explicitly targeting debug emulator)
        if (!isEmulatorTarget) {
            if (configStatus.isEnvironmentIsolationViolation) {
                return ResolvedStatuses(
                    overallState = CloudConnectionState.CONFIGURATION_ERROR,
                    localDatabaseStatus = localStatus,
                    cloudAccountStatus = CloudAccountStatus.CONFIGURATION_ERROR,
                    cloudDatabaseStatus = CloudDatabaseStatus.CONFIGURATION_ERROR,
                    cloudBackupStatus = backupStatus,
                    deviceSyncStatus = syncStatus
                )
            }
            if (!configStatus.hasGoogleAppId || !configStatus.hasProjectId || !configStatus.hasApiKey) {
                return ResolvedStatuses(
                    overallState = CloudConnectionState.CLOUD_CONFIGURATION_UNAVAILABLE,
                    localDatabaseStatus = localStatus,
                    cloudAccountStatus = CloudAccountStatus.UNAVAILABLE,
                    cloudDatabaseStatus = CloudDatabaseStatus.UNAVAILABLE,
                    cloudBackupStatus = backupStatus,
                    deviceSyncStatus = syncStatus
                )
            }
            if (!configStatus.isComplete || !configStatus.hasDefaultWebClientId) {
                return ResolvedStatuses(
                    overallState = CloudConnectionState.CONFIGURATION_ERROR,
                    localDatabaseStatus = localStatus,
                    cloudAccountStatus = CloudAccountStatus.CONFIGURATION_ERROR,
                    cloudDatabaseStatus = CloudDatabaseStatus.CONFIGURATION_ERROR,
                    cloudBackupStatus = backupStatus,
                    deviceSyncStatus = syncStatus
                )
            }
        }

        // 2. Active authentication flow
        if (isAuthLoading) {
            return ResolvedStatuses(
                overallState = CloudConnectionState.AUTHENTICATION_IN_PROGRESS,
                localDatabaseStatus = localStatus,
                cloudAccountStatus = CloudAccountStatus.SIGNING_IN,
                cloudDatabaseStatus = CloudDatabaseStatus.AWAITING_AUTHORIZATION,
                cloudBackupStatus = backupStatus,
                deviceSyncStatus = syncStatus
            )
        }

        // 3. Explicit auth configuration error (e.g. Google provider disabled / SHA mismatch)
        if (lastError?.category == CloudFailureCategory.CONFIGURATION_MISMATCH) {
            return ResolvedStatuses(
                overallState = CloudConnectionState.CONFIGURATION_ERROR,
                localDatabaseStatus = localStatus,
                cloudAccountStatus = if (authenticatedAccount != null) {
                    CloudAccountStatus.CONNECTED
                } else {
                    CloudAccountStatus.CONFIGURATION_ERROR
                },
                cloudDatabaseStatus = CloudDatabaseStatus.CONFIGURATION_ERROR,
                cloudBackupStatus = backupStatus,
                deviceSyncStatus = syncStatus
            )
        }

        // 4. Authentication expired / UNAUTHENTICATED
        if (lastError?.category == CloudFailureCategory.UNAUTHENTICATED) {
            return ResolvedStatuses(
                overallState = CloudConnectionState.AUTHENTICATION_EXPIRED,
                localDatabaseStatus = localStatus,
                cloudAccountStatus = CloudAccountStatus.EXPIRED,
                cloudDatabaseStatus = CloudDatabaseStatus.AWAITING_AUTHORIZATION,
                cloudBackupStatus = backupStatus,
                deviceSyncStatus = syncStatus
            )
        }

        // 5. Offline check (for live backend; local emulator may run over host loopback)
        if (!isEmulatorTarget && !isNetworkOnline) {
            return ResolvedStatuses(
                overallState = CloudConnectionState.OFFLINE,
                localDatabaseStatus = localStatus,
                cloudAccountStatus = if (authenticatedAccount != null) {
                    CloudAccountStatus.CONNECTED
                } else {
                    CloudAccountStatus.NOT_CONNECTED
                },
                cloudDatabaseStatus = CloudDatabaseStatus.OFFLINE,
                cloudBackupStatus = backupStatus,
                deviceSyncStatus = syncStatus
            )
        }

        // 6. Configured & online, but user is not signed in
        if (authenticatedAccount == null) {
            return ResolvedStatuses(
                overallState = CloudConnectionState.CONFIGURED_NOT_AUTHENTICATED,
                localDatabaseStatus = localStatus,
                cloudAccountStatus = CloudAccountStatus.NOT_CONNECTED,
                cloudDatabaseStatus = CloudDatabaseStatus.AWAITING_AUTHORIZATION,
                cloudBackupStatus = backupStatus,
                deviceSyncStatus = syncStatus
            )
        }

        // 7. Signed in, server database check in progress
        if (isDatabaseOperationInProgress) {
            return ResolvedStatuses(
                overallState = CloudConnectionState.CLOUD_CONNECTION_IN_PROGRESS,
                localDatabaseStatus = localStatus,
                cloudAccountStatus = CloudAccountStatus.CONNECTED,
                cloudDatabaseStatus = CloudDatabaseStatus.CONNECTING,
                cloudBackupStatus = backupStatus,
                deviceSyncStatus = syncStatus
            )
        }

        // 8. Signed in, server returned PERMISSION_DENIED (e.g. live Phase 1C rules not yet deployed)
        if (lastError?.category == CloudFailureCategory.PERMISSION_DENIED) {
            return ResolvedStatuses(
                overallState = CloudConnectionState.PERMISSION_DENIED,
                localDatabaseStatus = localStatus,
                cloudAccountStatus = CloudAccountStatus.CONNECTED,
                cloudDatabaseStatus = CloudDatabaseStatus.PERMISSION_DENIED,
                cloudBackupStatus = backupStatus,
                deviceSyncStatus = syncStatus
            )
        }

        // 9. Signed in, server returned UNAVAILABLE / network interruption
        if (lastError?.category == CloudFailureCategory.UNAVAILABLE ||
            lastError?.category == CloudFailureCategory.NETWORK_INTERRUPTED
        ) {
            return ResolvedStatuses(
                overallState = CloudConnectionState.CLOUD_SERVICE_UNAVAILABLE,
                localDatabaseStatus = localStatus,
                cloudAccountStatus = CloudAccountStatus.CONNECTED,
                cloudDatabaseStatus = CloudDatabaseStatus.SERVICE_UNAVAILABLE,
                cloudBackupStatus = backupStatus,
                deviceSyncStatus = syncStatus
            )
        }

        // 10. Signed in AND genuinely confirmed by a live/emulator server Firestore response (never cache!)
        if (hasVerifiedServerOperation && dataSourceOrigin == CloudDataSourceOrigin.SERVER) {
            return ResolvedStatuses(
                overallState = CloudConnectionState.CLOUD_DATABASE_CONNECTION_VERIFIED,
                localDatabaseStatus = localStatus,
                cloudAccountStatus = CloudAccountStatus.CONNECTED,
                cloudDatabaseStatus = CloudDatabaseStatus.VERIFIED,
                cloudBackupStatus = backupStatus,
                deviceSyncStatus = syncStatus
            )
        }

        // 11. Signed in, but Firestore authorization has not been verified from server yet
        return ResolvedStatuses(
            overallState = CloudConnectionState.DATABASE_AUTHORIZATION_PENDING,
            localDatabaseStatus = localStatus,
            cloudAccountStatus = CloudAccountStatus.CONNECTED,
            cloudDatabaseStatus = CloudDatabaseStatus.AWAITING_AUTHORIZATION,
            cloudBackupStatus = backupStatus,
            deviceSyncStatus = syncStatus
        )
    }

    private fun resolveBackupStatus(
        syncEnabledForWorkspace: Boolean,
        authenticatedAccount: AuthenticatedCloudAccount?,
        isNetworkOnline: Boolean,
        isEmulatorTarget: Boolean,
        pendingSyncCount: Int,
        failedSyncCount: Int,
        isSyncInProgress: Boolean,
        lastSyncErrorMessage: String?
    ): CloudBackupStatus {
        if (authenticatedAccount == null || !syncEnabledForWorkspace) {
            return CloudBackupStatus.NOT_ENABLED
        }
        if (failedSyncCount > 0 || !lastSyncErrorMessage.isNullOrBlank()) {
            return CloudBackupStatus.SYNC_ERROR
        }
        if (!isEmulatorTarget && !isNetworkOnline) {
            return if (pendingSyncCount > 0) CloudBackupStatus.OFFLINE_QUEUED else CloudBackupStatus.SYNCED
        }
        if (isSyncInProgress) {
            return CloudBackupStatus.SYNCING
        }
        if (pendingSyncCount > 0) {
            return CloudBackupStatus.PENDING_CHANGES
        }
        return CloudBackupStatus.SYNCED
    }

    private fun resolveDeviceSyncStatus(
        syncEnabledForWorkspace: Boolean,
        authenticatedAccount: AuthenticatedCloudAccount?,
        isNetworkOnline: Boolean,
        isEmulatorTarget: Boolean,
        isSyncInProgress: Boolean,
        isRealtimeSyncActive: Boolean,
        hasSyncPermissionError: Boolean,
        lastSyncErrorMessage: String?
    ): DeviceSyncStatus {
        if (authenticatedAccount == null || !syncEnabledForWorkspace) {
            return DeviceSyncStatus.NOT_ENABLED
        }
        if (hasSyncPermissionError) {
            return DeviceSyncStatus.PAUSED_PERMISSION
        }
        if (!isEmulatorTarget && !isNetworkOnline) {
            return DeviceSyncStatus.OFFLINE
        }
        if (!lastSyncErrorMessage.isNullOrBlank() && !isRealtimeSyncActive) {
            return DeviceSyncStatus.ERROR
        }
        if (isRealtimeSyncActive) {
            return DeviceSyncStatus.REALTIME_ACTIVE
        }
        if (isSyncInProgress) {
            return DeviceSyncStatus.CONNECTING
        }
        return DeviceSyncStatus.CONNECTING
    }
}

package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.cloud.AuthEntryDestination
import com.example.data.cloud.AuthenticatedCloudAccount
import com.example.data.cloud.ClassifiedCloudError
import com.example.data.cloud.CloudAppSessionMode
import com.example.data.cloud.CloudAuthActionResult
import com.example.data.cloud.CloudAuthManager
import com.example.data.cloud.CloudAuthManager.Companion.toAuthenticatedAccount
import com.example.data.cloud.CloudBackendTarget
import com.example.data.cloud.CloudBusiness
import com.example.data.cloud.CloudBusinessInvitation
import com.example.data.cloud.CloudBusinessMember
import com.example.data.cloud.CloudBusinessRegistrationDraft
import com.example.data.cloud.CloudBusinessRegistrationRepository
import com.example.data.cloud.CloudBusinessRole
import com.example.data.cloud.CloudConnectionStateResolver
import com.example.data.cloud.CloudConnectionUiState
import com.example.data.cloud.CloudConnectivityState
import com.example.data.cloud.CloudDataSourceOrigin
import com.example.data.cloud.CloudDiagnosticInfo
import com.example.data.cloud.CloudEmulatorSettings
import com.example.data.cloud.CloudFailureCategory
import com.example.data.cloud.CloudFoundationSnapshot
import com.example.data.cloud.CloudMembershipStatus
import com.example.data.cloud.CloudOperationFailure
import com.example.data.cloud.CloudOutlet
import com.example.data.cloud.CloudOutletScope
import com.example.data.cloud.CloudOutletStatus
import com.example.data.cloud.CloudProfileServerReadResult
import com.example.data.cloud.CloudSessionGateStore
import com.example.data.cloud.CloudStaffInviteDraft
import com.example.data.cloud.CloudSyncContext
import com.example.data.cloud.CloudSyncEngine
import com.example.data.cloud.CloudSyncTelemetry
import com.example.data.cloud.CloudTeamAccessRepository
import com.example.data.cloud.CloudUserBusinessMembershipIndex
import com.example.data.cloud.CloudUserPrivateContact
import com.example.data.cloud.CloudUserProfile
import com.example.data.cloud.CloudUserProfileRepository
import com.example.data.cloud.LocalToCloudImportManager
import com.example.data.cloud.LocalToCloudImportPreview
import com.example.data.cloud.LocalToCloudImportResult
import com.example.data.cloud.MarkOsCloudFoundation
import com.example.data.cloud.PhoneAuthUiState
import com.example.data.cloud.PhoneNumberNormalizer
import com.example.data.cloud.SyntheticBusinessDraftState
import com.example.data.local.PosDatabase
import com.example.data.model.StoreSettingsEntity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Dedicated ViewModel for `Account -> Sync & Devices` handling:
 * - Native Google Sign-In & Firebase Auth session restoration
 * - Server-verified (`Source.SERVER`) Cloud Firestore profile, private contact, and membership checks
 * - Customer-facing atomic 4-document Business Registration (pre-filled from local Store Profile)
 * - Returning multi-business & outlet context selection and persistence
 *
 * Key invariants:
 * - Reuses singleton [MarkOsCloudFoundation] (zero duplicate Firebase initialization).
 * - Never blocks POS startup and never reads/uploads Room products, sales, customers, or inventory.
 * - Never reports `CLOUD_DATABASE_CONNECTION_VERIFIED` until an actual `Source.SERVER` Firestore
 *   operation confirms server reachability and authorization.
 * - Preserves stable `businessId` & `outletId` across retries to prevent duplicate business creation.
 * - Clears all in-memory cloud state on sign-out or UID change while keeping Room data untouched.
 */
class CloudConnectionViewModel(
    appContext: Context,
    private val authManager: CloudAuthManager = CloudAuthManager(appContext),
    private val profileRepository: CloudUserProfileRepository = CloudUserProfileRepository(appContext),
    private val businessRegistrationRepository: CloudBusinessRegistrationRepository =
        CloudBusinessRegistrationRepository(appContext),
    private val sessionGateStore: CloudSessionGateStore = CloudSessionGateStore(appContext),
    private val teamAccessRepository: CloudTeamAccessRepository = CloudTeamAccessRepository(appContext)
) : ViewModel() {

    private val context = appContext.applicationContext
    private val connectivityMonitor = MarkOsCloudFoundation.getConnectivityMonitor(context)
    private val syncEngine = CloudSyncEngine.getInstance(context)
    private val syncPrefs = context.getSharedPreferences("markos_cloud_sync_prefs", Context.MODE_PRIVATE)
    private val syncPreferenceFlow = MutableStateFlow(syncPrefs.getBoolean("multi_device_sync_enabled", true))
    val syncPreferenceEnabled: StateFlow<Boolean> = syncPreferenceFlow.asStateFlow()

    private var observedAuthInstance: FirebaseAuth? = null
    private var authStateListener: FirebaseAuth.AuthStateListener? = null
    private var lastObservedUid: String? = null
    private var activeSyntheticDraft: CloudBusinessRegistrationDraft? = null
    private var activeResendToken: PhoneAuthProvider.ForceResendingToken? = null
    private var resendCooldownJob: Job? = null
    private val activeListenerStopHooks = mutableListOf<() -> Unit>()
    private var boundPosDatabase: PosDatabase? = null
    private var boundWorkspaceScopeKey: String? = null
    private var memberSnapshotListener: com.google.firebase.firestore.ListenerRegistration? = null
    private var memberListenerKey: String? = null

    private enum class RetryableAction {
        VERIFY_DATABASE,
        CREATE_OR_UPDATE_PROFILE,
        REGISTER_BUSINESS,
        REGISTER_SYNTHETIC_BUSINESS
    }

    private var lastRetryableAction: RetryableAction? = null
    private var lastProfileDisplayName: String = ""
    private var lastProfileLanguageCode: String = "en"
    private var lastProfilePhone: String? = null
    private var lastBusinessDraftForRetry: CloudBusinessRegistrationDraft? = null

    private data class MutableCloudSessionState(
        val sessionMode: CloudAppSessionMode = CloudAppSessionMode.AUTH_REQUIRED,
        val hasCompletedInitialSessionCheck: Boolean = false,
        val hadPreviousAuthenticatedSessionOnDevice: Boolean = false,
        val authEntryDestination: AuthEntryDestination = AuthEntryDestination.WELCOME,
        val phoneAuth: PhoneAuthUiState = PhoneAuthUiState(),
        val isLoggingOut: Boolean = false,
        val pendingUnsyncedChangesCount: Int = 0,
        val postAuthSetupDismissed: Boolean = false,
        val authenticatedAccount: AuthenticatedCloudAccount? = null,
        val userProfile: CloudUserProfile? = null,
        val privateContact: CloudUserPrivateContact? = null,
        val userProfileExistsOnServer: Boolean? = null,
        val userProfileDataOrigin: CloudDataSourceOrigin = CloudDataSourceOrigin.NONE,
        val hasVerifiedServerOperation: Boolean = false,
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
        val lastOperation: String? = null,
        val lastPath: String? = null,
        val lastVerifiedEpochMs: Long? = null
    ) {
        val activeRole: CloudBusinessRole?
            get() = businessMemberships
                .firstOrNull {
                    it.businessId == activeBusinessId &&
                        it.status == CloudMembershipStatus.ACTIVE.name
                }
                ?.role
                ?.let { CloudBusinessRole.parseOrDefault(it) }
                ?: businessMembers.firstOrNull {
                    it.userId == authenticatedAccount?.uid &&
                        it.status == CloudMembershipStatus.ACTIVE.name
                }?.role?.let { CloudBusinessRole.parseOrDefault(it) }

        val isOwnerOfActiveBusiness: Boolean
            get() = activeBusinessId != null &&
                (activeRole == CloudBusinessRole.OWNER || activeBusiness?.ownerUserId == authenticatedAccount?.uid)

        val canManageTeamAccess: Boolean
            get() = isOwnerOfActiveBusiness || activeRole == CloudBusinessRole.MANAGER

        val activeBusinessDisplayTitle: String
            get() = activeBusiness?.displayName?.takeIf { it.isNotBlank() }
                ?: businessMemberships
                    .firstOrNull { it.businessId == activeBusinessId }
                    ?.businessDisplayName
                    ?.takeIf { it.isNotBlank() }
                ?: ""
    }

    private val initialPersistedAccount: AuthenticatedCloudAccount? = run {
        MarkOsCloudFoundation.initialize(context)
        authManager.getCurrentAccount()
    }

    private val initialSessionMode: CloudAppSessionMode = resolveInitialSessionMode(
        persistedMode = sessionGateStore.readSessionMode(),
        currentFirebaseAccount = initialPersistedAccount
    )

    private val sessionState = MutableStateFlow(
        MutableCloudSessionState(
            sessionMode = initialSessionMode,
            hasCompletedInitialSessionCheck = true,
            hadPreviousAuthenticatedSessionOnDevice = sessionGateStore.hasRecordedAuthenticatedSession() ||
                initialPersistedAccount != null,
            authEntryDestination = AuthEntryDestination.WELCOME,
            authenticatedAccount = initialPersistedAccount,
            postAuthSetupDismissed = initialPersistedAccount != null
        )
    )
    private val _uiState = MutableStateFlow(
        CloudConnectionUiState(
            sessionMode = initialSessionMode,
            hasCompletedInitialSessionCheck = true,
            hadPreviousAuthenticatedSessionOnDevice = sessionGateStore.hasRecordedAuthenticatedSession() ||
                initialPersistedAccount != null,
            authenticatedAccount = initialPersistedAccount,
            postAuthSetupDismissed = initialPersistedAccount != null
        )
    )
    val uiState: StateFlow<CloudConnectionUiState> = _uiState.asStateFlow()

    init {
        if (initialPersistedAccount != null) {
            lastObservedUid = initialPersistedAccount.uid
            sessionGateStore.recordAuthenticatedSession(initialPersistedAccount.uid)
        }
        rebindAuthStateListener()

        registerActiveCloudListenerStopHook {
            syncEngine.stop()
            detachCurrentMemberListener()
        }

        viewModelScope.launch {
            val foundationFlow = combine(
                MarkOsCloudFoundation.snapshot,
                connectivityMonitor.state,
                MarkOsCloudFoundation.activeBackendTarget,
                MarkOsCloudFoundation.emulatorSettings
            ) { foundation, connectivity, backendTarget, emulatorSettings ->
                listOf(foundation, connectivity, backendTarget, emulatorSettings)
            }

            combine(
                foundationFlow,
                sessionState,
                syncEngine.telemetry,
                syncPreferenceFlow
            ) { foundationTuple, session, syncTelemetry, syncPrefEnabled ->
                @Suppress("UNCHECKED_CAST")
                val foundation = foundationTuple[0] as CloudFoundationSnapshot
                val connectivity = foundationTuple[1] as CloudConnectivityState
                val backendTarget = foundationTuple[2] as CloudBackendTarget
                val emulatorSettings = foundationTuple[3] as CloudEmulatorSettings
                val isOnline = connectivity !is CloudConnectivityState.Offline
                val isEmulator = backendTarget.isEmulator
                val syncActiveForWorkspace = syncPrefEnabled &&
                    session.sessionMode == CloudAppSessionMode.AUTHENTICATED &&
                    session.authenticatedAccount != null &&
                    !session.activeBusinessId.isNullOrBlank() &&
                    !session.activeOutletId.isNullOrBlank()
                val resolvedPending = if (syncTelemetry.scopeKey.startsWith("cloud:")) {
                    syncTelemetry.pendingCount
                } else {
                    session.pendingUnsyncedChangesCount
                }
                val resolved = CloudConnectionStateResolver.resolve(
                    configStatus = foundation.configStatus,
                    isEmulatorTarget = isEmulator,
                    isNetworkOnline = isOnline,
                    isAuthLoading = session.isAuthLoading || session.phoneAuth.isSendingOtp || session.phoneAuth.isVerifyingOtp,
                    isDatabaseOperationInProgress = session.isDatabaseOperationInProgress || session.isRegisteringBusiness,
                    authenticatedAccount = session.authenticatedAccount,
                    hasVerifiedServerOperation = session.hasVerifiedServerOperation,
                    dataSourceOrigin = session.userProfileDataOrigin,
                    lastError = session.lastError,
                    syncEnabledForWorkspace = syncActiveForWorkspace,
                    pendingSyncCount = resolvedPending,
                    failedSyncCount = syncTelemetry.failedCount,
                    isSyncInProgress = syncTelemetry.isSyncing,
                    isRealtimeSyncActive = syncTelemetry.isRealtimeActive,
                    hasSyncPermissionError = syncTelemetry.hasPermissionError,
                    lastSyncErrorMessage = if (syncTelemetry.failedCount > 0) syncTelemetry.statusDetail else null
                )

                val effectiveErrorGuidance = session.actionGuidance
                    ?: session.lastError?.actionGuidance
                    ?: foundation.configStatus.isolationViolationReason

                CloudConnectionUiState(
                    overallState = resolved.overallState,
                    localDatabaseStatus = resolved.localDatabaseStatus,
                    cloudAccountStatus = resolved.cloudAccountStatus,
                    cloudDatabaseStatus = resolved.cloudDatabaseStatus,
                    cloudBackupStatus = resolved.cloudBackupStatus,
                    deviceSyncStatus = resolved.deviceSyncStatus,
                    backendTarget = backendTarget,
                    emulatorSettings = emulatorSettings,
                    isNetworkOnline = isOnline,
                    sessionMode = session.sessionMode,
                    hasCompletedInitialSessionCheck = session.hasCompletedInitialSessionCheck,
                    hadPreviousAuthenticatedSessionOnDevice = session.hadPreviousAuthenticatedSessionOnDevice,
                    authEntryDestination = session.authEntryDestination,
                    phoneAuth = session.phoneAuth,
                    isLoggingOut = session.isLoggingOut,
                    pendingUnsyncedChangesCount = resolvedPending,
                    syncedRecordsCount = syncTelemetry.syncedRecordsCount,
                    failedSyncChangesCount = syncTelemetry.failedCount,
                    lastSyncedEpochMs = syncTelemetry.lastSyncedEpochMs,
                    syncStatusDetail = syncTelemetry.statusDetail,
                    isManualSyncInProgress = syncTelemetry.isSyncing,
                    postAuthSetupDismissed = session.postAuthSetupDismissed,
                    authenticatedAccount = session.authenticatedAccount,
                    userProfile = session.userProfile,
                    privateContact = session.privateContact,
                    userProfileExistsOnServer = session.userProfileExistsOnServer,
                    userProfileDataOrigin = session.userProfileDataOrigin,
                    businessMemberships = session.businessMemberships,
                    activeBusinessId = session.activeBusinessId,
                    activeOutletId = session.activeOutletId,
                    activeBusiness = session.activeBusiness,
                    activeBusinessOutlets = session.activeBusinessOutlets,
                    isLoadingBusinessContext = session.isLoadingBusinessContext,
                    pendingInvitations = session.pendingInvitations,
                    sentInvitations = session.sentInvitations,
                    businessMembers = session.businessMembers,
                    isLoadingTeamAccess = session.isLoadingTeamAccess,
                    isSubmittingTeamAction = session.isSubmittingTeamAction,
                    teamAccessFeedback = session.teamAccessFeedback,
                    teamAccessError = session.teamAccessError,
                    businessRegistrationDraft = session.businessRegistrationDraft,
                    showBusinessRegistrationDialog = session.showBusinessRegistrationDialog,
                    isRegisteringBusiness = session.isRegisteringBusiness,
                    isAuthLoading = session.isAuthLoading,
                    isDatabaseOperationInProgress = session.isDatabaseOperationInProgress || session.isRegisteringBusiness,
                    statusMessage = session.statusMessage ?: session.lastError?.userMessage,
                    actionGuidance = effectiveErrorGuidance,
                    lastError = session.lastError,
                    showProfileCreateConfirmDialog = session.showProfileCreateConfirmDialog,
                    showLocalToCloudImportDialog = session.showLocalToCloudImportDialog,
                    localImportPreview = session.localImportPreview,
                    isImportingLocalData = session.isImportingLocalData,
                    lastLocalImportResult = session.lastLocalImportResult,
                    localImportError = session.localImportError,
                    syntheticBusinessDraft = session.syntheticBusinessDraft,
                    currentMemberRecord = session.currentMemberRecord,
                    diagnostics = CloudDiagnosticInfo(
                        environmentLabel = foundation.configStatus.environment.displayName,
                        backendTarget = backendTarget,
                        projectId = if (isEmulator) emulatorSettings.projectId else foundation.configStatus.projectId,
                        firestoreDatabaseId = foundation.configStatus.firestoreDatabaseId
                            ?: if (isEmulator) "(default)" else null,
                        region = if (isEmulator) "local-emulator" else foundation.configStatus.firestoreRegion,
                        lastOperation = session.lastOperation ?: session.lastError?.operation,
                        lastErrorCode = session.lastError?.code,
                        lastPath = session.lastPath ?: session.lastError?.sanitizedPath,
                        dataSourceOrigin = session.userProfileDataOrigin,
                        lastVerifiedEpochMs = session.lastVerifiedEpochMs
                    )
                )
            }.collect { combined ->
                _uiState.value = combined
                reconfigureWorkspaceSyncIfNeeded(combined)
            }
        }

        if (initialPersistedAccount != null && isOnlineOrEmulator()) {
            verifyCloudDatabaseConnection()
        }
    }

    /**
     * Registers a cleanup callback for any future Firestore snapshot listeners or active sync jobs
     * so explicit Logout always halts them before tearing down Firebase Auth.
     */
    fun registerActiveCloudListenerStopHook(hook: () -> Unit) {
        activeListenerStopHooks += hook
    }

    fun stopAllActiveCloudListeners() {
        resendCooldownJob?.cancel()
        resendCooldownJob = null
        activeListenerStopHooks.forEach { hook -> runCatching { hook() } }
    }

    fun bindWorkspaceSync(database: PosDatabase, scopeKey: String) {
        boundPosDatabase = database
        boundWorkspaceScopeKey = scopeKey
        reconfigureWorkspaceSyncIfNeeded(_uiState.value)
    }

    fun setSyncPreferenceEnabled(enabled: Boolean) {
        syncPrefs.edit().putBoolean("multi_device_sync_enabled", enabled).apply()
        syncPreferenceFlow.value = enabled
        reconfigureWorkspaceSyncIfNeeded(_uiState.value)
    }

    fun triggerManualSyncNow() {
        if (!syncPreferenceFlow.value) {
            setSyncPreferenceEnabled(true)
        }
        syncEngine.requestSyncNow()
    }

    // =========================================================================
    // Phase 8: Explicit Owner-Only Local-to-Cloud Import Wizard
    // =========================================================================

    fun requestLocalToCloudImportPreview() {
        val current = sessionState.value
        val businessId = current.activeBusinessId ?: return
        val outletId = current.activeOutletId ?: return
        if (!current.isOwnerOfActiveBusiness) {
            sessionState.value = current.copy(
                localImportError = "Only the business owner can import pre-existing local store records."
            )
            return
        }
        val targetDb = boundPosDatabase ?: PosDatabase.getInstance(context)
        sessionState.value = current.copy(
            showLocalToCloudImportDialog = true,
            localImportError = null
        )
        viewModelScope.launch {
            runCatching {
                LocalToCloudImportManager.buildImportPreview(
                    context = context,
                    targetCloudDb = targetDb,
                    targetBusinessId = businessId,
                    targetBusinessName = current.activeBusinessDisplayTitle,
                    targetOutletId = outletId
                )
            }.onSuccess { preview ->
                sessionState.value = sessionState.value.copy(
                    localImportPreview = preview,
                    localImportError = null
                )
            }.onFailure { err ->
                sessionState.value = sessionState.value.copy(
                    localImportError = err.localizedMessage ?: "Unable to inspect local store database."
                )
            }
        }
    }

    fun dismissLocalToCloudImportDialog() {
        if (sessionState.value.isImportingLocalData) return
        sessionState.value = sessionState.value.copy(
            showLocalToCloudImportDialog = false,
            localImportError = null
        )
    }

    fun confirmExecuteLocalToCloudImport() {
        val current = sessionState.value
        if (current.isImportingLocalData) return
        val businessId = current.activeBusinessId ?: return
        val outletId = current.activeOutletId ?: return
        if (!current.isOwnerOfActiveBusiness) {
            sessionState.value = current.copy(
                localImportError = "Only the business owner can import local store records into the cloud workspace."
            )
            return
        }
        val targetDb = boundPosDatabase ?: PosDatabase.getInstance(context)

        sessionState.value = current.copy(
            isImportingLocalData = true,
            localImportError = null,
            lastOperation = "local_to_cloud_import_start"
        )

        viewModelScope.launch {
            val result = LocalToCloudImportManager.executeExplicitOwnerImport(
                context = context,
                targetCloudDb = targetDb,
                targetBusinessId = businessId,
                targetOutletId = outletId,
                isOwnerOfActiveBusiness = current.isOwnerOfActiveBusiness
            )
            result.fold(
                onSuccess = { importResult ->
                    val refreshedPreview = runCatching {
                        LocalToCloudImportManager.buildImportPreview(
                            context = context,
                            targetCloudDb = targetDb,
                            targetBusinessId = businessId,
                            targetBusinessName = sessionState.value.activeBusinessDisplayTitle,
                            targetOutletId = outletId
                        )
                    }.getOrNull()
                    sessionState.value = sessionState.value.copy(
                        isImportingLocalData = false,
                        showLocalToCloudImportDialog = false,
                        localImportPreview = refreshedPreview,
                        lastLocalImportResult = importResult,
                        localImportError = null,
                        statusMessage = if (importResult.newlyImportedCount > 0) {
                            "Imported ${importResult.newlyImportedCount} local record(s) into ${sessionState.value.activeBusinessDisplayTitle.ifBlank { "cloud workspace" }} and queued for sync."
                        } else {
                            "All ${importResult.skippedAlreadyImportedCount} eligible local record(s) were already imported into this cloud workspace."
                        },
                        lastOperation = "local_to_cloud_import_completed"
                    )
                    triggerManualSyncNow()
                },
                onFailure = { err ->
                    sessionState.value = sessionState.value.copy(
                        isImportingLocalData = false,
                        localImportError = err.localizedMessage ?: "Local data import failed.",
                        lastOperation = "local_to_cloud_import_failed"
                    )
                }
            )
        }
    }

    private fun reconfigureWorkspaceSyncIfNeeded(state: CloudConnectionUiState) {
        val db = boundPosDatabase ?: return
        val scopeKey = boundWorkspaceScopeKey ?: return
        val account = state.authenticatedAccount
        val bizId = state.activeBusinessId
        val outletId = state.activeOutletId
        val ownerUid = state.activeBusiness?.ownerUserId ?: account?.uid.orEmpty()
        val outlet = state.activeOutlet
        val members = outlet?.authorizedMemberUids?.ifEmpty {
            listOfNotNull(ownerUid.takeIf { it.isNotBlank() }, account?.uid)
        } ?: listOfNotNull(ownerUid.takeIf { it.isNotBlank() }, account?.uid)

        val expectedScope = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = state.sessionMode,
            uid = account?.uid,
            businessId = bizId,
            outletId = outletId
        )
        if (expectedScope != scopeKey) return

        val syncCtx = if (state.sessionMode == CloudAppSessionMode.AUTHENTICATED &&
            account != null &&
            !bizId.isNullOrBlank() &&
            !outletId.isNullOrBlank()
        ) {
            attachCurrentMemberListenerIfNeeded(bizId, account.uid)
            CloudSyncContext(
                scopeKey = scopeKey,
                uid = account.uid,
                businessId = bizId,
                outletId = outletId,
                ownerUserId = ownerUid,
                authorizedMemberUids = members.distinct(),
                role = state.activeRole ?: CloudBusinessRole.CASHIER,
                syncEnabled = syncPreferenceFlow.value,
                effectivePermissions = state.effectivePermissions,
                permissionsCustomized = state.activeMemberDoc?.permissionsCustomized ?: false
            )
        } else {
            detachCurrentMemberListener()
            null
        }
        syncEngine.configureWorkspace(syncCtx, db)
    }

    private fun detachCurrentMemberListener() {
        runCatching { memberSnapshotListener?.remove() }
        memberSnapshotListener = null
        memberListenerKey = null
    }

    /**
     * Watches `/businesses/{businessId}/members/{uid}` in real time so when the Owner modifies
     * this staff member's individual permissions, role, outlet scope, or revokes access, the
     * connected device immediately updates UI permissions, sync queries, and local cache.
     */
    private fun attachCurrentMemberListenerIfNeeded(businessId: String, uid: String) {
        val key = "$businessId::$uid"
        if (memberListenerKey == key && memberSnapshotListener != null) return
        detachCurrentMemberListener()

        val firestore = MarkOsCloudFoundation.getActiveFirestoreOrNull(context) ?: return
        memberListenerKey = key
        val memberRef = firestore.document(com.example.data.cloud.CloudPaths.businessMember(businessId, uid))
        memberSnapshotListener = memberRef.addSnapshotListener { snap, error ->
            if (error != null || snap == null || !snap.exists()) return@addSnapshotListener
            val rawRole = CloudBusinessRole.parseOrDefault(snap.getString("role")).name
            val rawScope = CloudOutletScope.parseOrDefault(snap.getString("outletScope")).name
            @Suppress("UNCHECKED_CAST")
            val outlets = (snap.get("assignedOutletIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            @Suppress("UNCHECKED_CAST")
            val perms = (snap.get("permissions") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
            val customized = snap.getBoolean("permissionsCustomized") ?: perms.isNotEmpty()
            val rawStatus = CloudMembershipStatus.parseOrDefault(snap.getString("status")).name

            val updatedMember = CloudBusinessMember(
                id = snap.id,
                businessId = snap.getString("businessId") ?: businessId,
                userId = snap.getString("userId") ?: uid,
                role = rawRole,
                outletScope = rawScope,
                assignedOutletIds = outlets,
                status = rawStatus,
                invitedByUserId = snap.getString("invitedByUserId").orEmpty(),
                invitationId = snap.getString("invitationId"),
                permissions = perms,
                permissionsCustomized = customized,
                createdAt = snap.getTimestamp("createdAt", com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = snap.getTimestamp("updatedAt", com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
            val cur = sessionState.value
            if (cur.activeBusinessId == businessId && cur.authenticatedAccount?.uid == uid) {
                val updatedMembersList = if (cur.businessMembers.any { it.userId == uid }) {
                    cur.businessMembers.map { if (it.userId == uid) updatedMember else it }
                } else {
                    cur.businessMembers
                }
                val revokedNotice = if (rawStatus == CloudMembershipStatus.REVOKED.name) {
                    "Your access to this business has been revoked by the owner."
                } else {
                    cur.statusMessage
                }
                sessionState.value = cur.copy(
                    currentMemberRecord = updatedMember,
                    businessMembers = updatedMembersList,
                    statusMessage = revokedNotice
                )
            }
        }
    }

    // =========================================================================
    // Phase 4A: Customer-Facing Auth Entry Navigation & Local-Only Gate
    // =========================================================================

    fun navigateAuthDestination(destination: AuthEntryDestination) {
        sessionState.value = sessionState.value.copy(
            authEntryDestination = destination,
            phoneAuth = sessionState.value.phoneAuth.copy(
                inlineError = null,
                inlineInfo = null,
                isCreateAccountFlow = when (destination) {
                    AuthEntryDestination.CREATE_ACCOUNT -> true
                    AuthEntryDestination.PHONE_LOGIN -> false
                    else -> sessionState.value.phoneAuth.isCreateAccountFlow
                }
            ),
            lastError = null
        )
    }

    fun updatePhoneAuthInput(rawPhone: String) {
        sessionState.value = sessionState.value.copy(
            phoneAuth = sessionState.value.phoneAuth.copy(
                rawPhoneInput = rawPhone.take(16),
                inlineError = null
            )
        )
    }

    fun updatePendingUserName(name: String) {
        sessionState.value = sessionState.value.copy(
            phoneAuth = sessionState.value.phoneAuth.copy(
                pendingUserName = name.take(CloudUserProfile.MAX_DISPLAY_NAME_LENGTH),
                inlineError = null
            )
        )
    }

    /**
     * Explicitly enters local-only mode without bypassing authentication into any previously
     * authenticated cloud business workspace.
     */
    fun continueInLocalOnlyMode() {
        sessionGateStore.writeSessionMode(CloudAppSessionMode.LOCAL_ONLY)
        sessionState.value = sessionState.value.copy(
            sessionMode = CloudAppSessionMode.LOCAL_ONLY,
            authEntryDestination = AuthEntryDestination.WELCOME,
            phoneAuth = PhoneAuthUiState(),
            lastError = null,
            statusMessage = "Using Mark OS in Local-Only Mode on this device."
        )
    }

    /**
     * Opens the authentication entry flow from Local-Only mode (e.g. from Account screen).
     */
    fun openAuthEntryFromLocalMode(destination: AuthEntryDestination = AuthEntryDestination.PHONE_LOGIN) {
        if (sessionState.value.authenticatedAccount != null) return
        sessionGateStore.writeSessionMode(CloudAppSessionMode.AUTH_REQUIRED)
        sessionState.value = sessionState.value.copy(
            sessionMode = CloudAppSessionMode.AUTH_REQUIRED,
            authEntryDestination = destination,
            phoneAuth = PhoneAuthUiState(
                isCreateAccountFlow = destination == AuthEntryDestination.CREATE_ACCOUNT
            ),
            lastError = null
        )
    }

    // =========================================================================
    // Phase 4A: Real Firebase Phone Authentication (`PhoneAuthProvider`)
    // =========================================================================

    fun startPhoneVerification(
        activityContext: Context,
        rawPhoneInput: String = sessionState.value.phoneAuth.rawPhoneInput,
        isCreateAccount: Boolean = sessionState.value.phoneAuth.isCreateAccountFlow,
        userName: String = sessionState.value.phoneAuth.pendingUserName,
        isLinkingToCurrentAccount: Boolean = false
    ) {
        val currentPhone = sessionState.value.phoneAuth
        if (currentPhone.isSendingOtp || currentPhone.isVerifyingOtp) return

        if (isCreateAccount && userName.trim().length < 2) {
            sessionState.value = sessionState.value.copy(
                phoneAuth = currentPhone.copy(
                    rawPhoneInput = rawPhoneInput,
                    pendingUserName = userName,
                    isCreateAccountFlow = true,
                    inlineError = "Please enter your name (at least 2 characters)."
                )
            )
            return
        }

        val validationError = PhoneNumberNormalizer.validateIndianMobileInput(rawPhoneInput)
        val normalizedE164 = PhoneNumberNormalizer.normalizeToE164(rawPhoneInput)
        if (validationError != null || normalizedE164 == null) {
            sessionState.value = sessionState.value.copy(
                phoneAuth = currentPhone.copy(
                    rawPhoneInput = rawPhoneInput,
                    pendingUserName = userName,
                    isCreateAccountFlow = isCreateAccount,
                    inlineError = validationError ?: "Please enter a valid 10-digit Indian mobile number."
                )
            )
            return
        }

        connectivityMonitor.refreshState()
        activeResendToken = null
        sessionState.value = sessionState.value.copy(
            lastError = null,
            phoneAuth = currentPhone.copy(
                rawPhoneInput = rawPhoneInput,
                normalizedE164Phone = normalizedE164,
                pendingUserName = userName.trim(),
                isCreateAccountFlow = isCreateAccount,
                isLinkingFlow = isLinkingToCurrentAccount,
                isSendingOtp = true,
                isSessionExpired = false,
                inlineError = null,
                inlineInfo = "Sending verification code..."
            ),
            lastOperation = "phone_verify_start"
        )

        authManager.startPhoneNumberVerification(
            activityContext = activityContext,
            e164Phone = normalizedE164,
            forceResendingToken = null,
            onCodeSent = { verificationId, token ->
                activeResendToken = token
                sessionState.value = sessionState.value.copy(
                    authEntryDestination = AuthEntryDestination.OTP_VERIFICATION,
                    phoneAuth = sessionState.value.phoneAuth.copy(
                        verificationId = verificationId,
                        isSendingOtp = false,
                        isSessionExpired = false,
                        inlineError = null,
                        inlineInfo = "Enter the 6-digit verification code sent to ${PhoneNumberNormalizer.formatForDisplay(normalizedE164)}."
                    ),
                    lastOperation = "phone_otp_code_sent"
                )
                startResendCooldownTimer(OTP_RESEND_COOLDOWN_SECONDS)
            },
            onAutoVerifiedCredential = { credential ->
                completePhoneCredentialSignIn(credential, isLinking = isLinkingToCurrentAccount)
            },
            onFailed = { classified ->
                sessionState.value = sessionState.value.copy(
                    lastError = classified,
                    phoneAuth = sessionState.value.phoneAuth.copy(
                        isSendingOtp = false,
                        isVerifyingOtp = false,
                        inlineError = classified.userMessage,
                        inlineInfo = null
                    ),
                    lastOperation = classified.operation ?: "phone_verify_failed"
                )
            }
        )
    }

    fun resendPhoneOtp(activityContext: Context) {
        val currentPhone = sessionState.value.phoneAuth
        val targetPhone = currentPhone.normalizedE164Phone ?: return
        if (!currentPhone.canResendOtp) return

        sessionState.value = sessionState.value.copy(
            lastError = null,
            phoneAuth = currentPhone.copy(
                isSendingOtp = true,
                isSessionExpired = false,
                inlineError = null,
                inlineInfo = "Requesting a fresh verification code..."
            ),
            lastOperation = "phone_otp_resend"
        )

        authManager.startPhoneNumberVerification(
            activityContext = activityContext,
            e164Phone = targetPhone,
            forceResendingToken = activeResendToken,
            onCodeSent = { verificationId, token ->
                activeResendToken = token
                sessionState.value = sessionState.value.copy(
                    phoneAuth = sessionState.value.phoneAuth.copy(
                        verificationId = verificationId,
                        isSendingOtp = false,
                        isSessionExpired = false,
                        inlineError = null,
                        inlineInfo = "A new 6-digit code was sent to ${PhoneNumberNormalizer.formatForDisplay(targetPhone)}."
                    ),
                    lastOperation = "phone_otp_resent"
                )
                startResendCooldownTimer(OTP_RESEND_COOLDOWN_SECONDS)
            },
            onAutoVerifiedCredential = { credential ->
                completePhoneCredentialSignIn(credential, isLinking = currentPhone.isLinkingFlow)
            },
            onFailed = { classified ->
                sessionState.value = sessionState.value.copy(
                    lastError = classified,
                    phoneAuth = sessionState.value.phoneAuth.copy(
                        isSendingOtp = false,
                        inlineError = classified.userMessage,
                        inlineInfo = null
                    ),
                    lastOperation = classified.operation ?: "phone_otp_resend_failed"
                )
            }
        )
    }

    fun verifyPhoneOtp(rawOtpCode: String) {
        val currentPhone = sessionState.value.phoneAuth
        if (currentPhone.isVerifyingOtp || currentPhone.isSendingOtp) return

        val verificationId = currentPhone.verificationId
        if (verificationId.isNullOrBlank()) {
            sessionState.value = sessionState.value.copy(
                phoneAuth = currentPhone.copy(
                    isSessionExpired = true,
                    inlineError = "Verification session expired. Tap Resend Code to request a new code."
                )
            )
            return
        }

        val cleanCode = PhoneNumberNormalizer.sanitizeOtpInput(rawOtpCode)
        if (cleanCode.length != 6) {
            sessionState.value = sessionState.value.copy(
                phoneAuth = currentPhone.copy(
                    inlineError = "Enter all 6 digits of the verification code."
                )
            )
            return
        }

        val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
        completePhoneCredentialSignIn(credential, isLinking = currentPhone.isLinkingFlow)
    }

    fun changePhoneNumberFromOtp() {
        resendCooldownJob?.cancel()
        resendCooldownJob = null
        activeResendToken = null
        val backTarget = when {
            sessionState.value.phoneAuth.isLinkingFlow -> AuthEntryDestination.POST_AUTH_SETUP
            sessionState.value.phoneAuth.isCreateAccountFlow -> AuthEntryDestination.CREATE_ACCOUNT
            else -> AuthEntryDestination.PHONE_LOGIN
        }
        sessionState.value = sessionState.value.copy(
            authEntryDestination = backTarget,
            phoneAuth = sessionState.value.phoneAuth.copy(
                verificationId = null,
                isSendingOtp = false,
                isVerifyingOtp = false,
                resendCooldownSeconds = 0,
                isSessionExpired = false,
                inlineError = null,
                inlineInfo = null
            ),
            lastError = null
        )
    }

    private fun completePhoneCredentialSignIn(
        credential: PhoneAuthCredential,
        isLinking: Boolean
    ) {
        val pendingName = sessionState.value.phoneAuth.pendingUserName.trim()
        val verifiedPhone = sessionState.value.phoneAuth.normalizedE164Phone
        sessionState.value = sessionState.value.copy(
            lastError = null,
            phoneAuth = sessionState.value.phoneAuth.copy(
                isSendingOtp = false,
                isVerifyingOtp = true,
                inlineError = null,
                inlineInfo = "Verifying code..."
            ),
            lastOperation = if (isLinking) "phone_link_credential" else "phone_verify_otp"
        )

        viewModelScope.launch {
            val result = if (isLinking) {
                authManager.linkPhoneCredentialToCurrentUser(credential)
            } else {
                authManager.signInWithPhoneCredential(credential)
            }

            when (result) {
                is CloudAuthActionResult.Success -> {
                    resendCooldownJob?.cancel()
                    resendCooldownJob = null
                    activeResendToken = null
                    val account = result.account
                    lastObservedUid = account.uid
                    sessionGateStore.recordAuthenticatedSession(account.uid)
                    val previousSession = sessionState.value

                    sessionState.value = MutableCloudSessionState(
                        sessionMode = CloudAppSessionMode.AUTHENTICATED,
                        hasCompletedInitialSessionCheck = true,
                        hadPreviousAuthenticatedSessionOnDevice = true,
                        authEntryDestination = AuthEntryDestination.POST_AUTH_SETUP,
                        phoneAuth = PhoneAuthUiState(
                            pendingUserName = pendingName,
                            normalizedE164Phone = account.phoneNumber ?: verifiedPhone
                        ),
                        postAuthSetupDismissed = if (isLinking) previousSession.postAuthSetupDismissed else false,
                        authenticatedAccount = account,
                        statusMessage = "Mobile number verified. Loading your Mark OS account...",
                        lastOperation = if (isLinking) "phone_link_success" else "phone_sign_in_success"
                    )
                    if (isOnlineOrEmulator()) {
                        verifyCloudDatabaseConnection(
                            autoSavePendingDisplayName = pendingName.takeIf { it.isNotBlank() },
                            preferredLanguageCode = lastProfileLanguageCode
                        )
                    }
                }

                CloudAuthActionResult.Cancelled -> {
                    sessionState.value = sessionState.value.copy(
                        phoneAuth = sessionState.value.phoneAuth.copy(
                            isVerifyingOtp = false,
                            inlineInfo = null
                        )
                    )
                }

                is CloudAuthActionResult.Failure -> {
                    val isExpired = result.error.code == "SESSION_EXPIRED"
                    sessionState.value = sessionState.value.copy(
                        lastError = result.error,
                        phoneAuth = sessionState.value.phoneAuth.copy(
                            isVerifyingOtp = false,
                            isSessionExpired = isExpired,
                            inlineError = result.error.userMessage,
                            inlineInfo = null
                        ),
                        lastOperation = result.error.operation ?: "phone_verify_otp_failed"
                    )
                }
            }
        }
    }

    private fun startResendCooldownTimer(seconds: Int) {
        resendCooldownJob?.cancel()
        resendCooldownJob = viewModelScope.launch {
            for (remaining in seconds downTo 0) {
                sessionState.value = sessionState.value.copy(
                    phoneAuth = sessionState.value.phoneAuth.copy(
                        resendCooldownSeconds = remaining
                    )
                )
                if (remaining > 0) {
                    delay(1000L)
                }
            }
        }
    }

    /**
     * Initiates interactive native Google Sign-In via Credential Manager (`GetSignInWithGoogleOption`).
     * Automatically performs a read-only `Source.SERVER` check when online so returning merchants
     * immediately see their cloud profile and existing businesses. Never writes or uploads Room data.
     */
    fun signInWithGoogle(activityContext: Context, linkToCurrentUser: Boolean = false) {
        if (sessionState.value.isAuthLoading) return
        connectivityMonitor.refreshState()

        sessionState.value = sessionState.value.copy(
            isAuthLoading = true,
            lastError = null,
            statusMessage = "Signing in with Google...",
            actionGuidance = null,
            lastOperation = if (linkToCurrentUser) "google_link_account" else "google_sign_in"
        )

        viewModelScope.launch {
            when (val result = authManager.signInWithGoogle(activityContext, linkToCurrentUser = linkToCurrentUser)) {
                is CloudAuthActionResult.Success -> {
                    val account = result.account
                    lastObservedUid = account.uid
                    sessionGateStore.recordAuthenticatedSession(account.uid)
                    sessionState.value = MutableCloudSessionState(
                        sessionMode = CloudAppSessionMode.AUTHENTICATED,
                        hasCompletedInitialSessionCheck = true,
                        hadPreviousAuthenticatedSessionOnDevice = true,
                        authEntryDestination = AuthEntryDestination.POST_AUTH_SETUP,
                        postAuthSetupDismissed = linkToCurrentUser,
                        authenticatedAccount = account,
                        isAuthLoading = false,
                        statusMessage = "Signed in with Google. Checking your Mark OS Cloud account...",
                        actionGuidance = "Local store records remain private on this device and are not uploaded automatically.",
                        lastOperation = if (linkToCurrentUser) "google_link_success" else "google_sign_in_success"
                    )
                    if (isOnlineOrEmulator()) {
                        verifyCloudDatabaseConnection()
                    }
                }

                CloudAuthActionResult.Cancelled -> {
                    sessionState.value = sessionState.value.copy(
                        isAuthLoading = false,
                        statusMessage = "Google Sign-In was cancelled. You can retry anytime or sign in with your mobile number.",
                        actionGuidance = null,
                        lastOperation = "google_sign_in_cancelled"
                    )
                }

                is CloudAuthActionResult.Failure -> {
                    sessionState.value = sessionState.value.copy(
                        isAuthLoading = false,
                        lastError = result.error,
                        statusMessage = result.error.userMessage,
                        actionGuidance = result.error.actionGuidance,
                        lastOperation = result.error.operation ?: "google_sign_in_failed"
                    )
                }
            }
        }
    }

    /**
     * Completes first-time account setup by saving `/users/{uid}` and isolated
     * `/users/{uid}/private/contact` using the user's entered display name and verified phone/email.
     * Does NOT require registering a business so invited cashiers/attendees can join directly.
     */
    fun completePostAuthProfile(
        displayName: String,
        preferredLanguageCode: String
    ) {
        val current = sessionState.value
        val account = current.authenticatedAccount ?: return
        val trimmed = displayName.trim()
        if (trimmed.length < 2) {
            sessionState.value = current.copy(
                phoneAuth = current.phoneAuth.copy(
                    inlineError = "Please enter your name (at least 2 characters)."
                )
            )
            return
        }
        confirmCreateOrUpdateUserProfile(
            preferredLanguageCode = preferredLanguageCode,
            displayNameOverride = trimmed,
            privatePhoneOverride = account.phoneNumber ?: current.phoneAuth.normalizedE164Phone
        )
    }

    /**
     * Dismisses the post-auth workspace setup screen and enters the main POS workspace.
     */
    fun enterWorkspaceFromPostAuthSetup() {
        sessionState.value = sessionState.value.copy(
            postAuthSetupDismissed = true,
            authEntryDestination = AuthEntryDestination.WELCOME
        )
    }

    /**
     * Performs a read-only `Source.SERVER` check on `/users/{uid}`, `/users/{uid}/private/contact`,
     * and `/users/{uid}/businessMemberships` to genuinely confirm server reachability and load
     * returning merchant memberships without auto-writing or uploading local data.
     */
    fun verifyCloudDatabaseConnection(
        autoSavePendingDisplayName: String? = null,
        preferredLanguageCode: String = lastProfileLanguageCode
    ) {
        val current = sessionState.value
        val account = current.authenticatedAccount ?: return
        if (current.isDatabaseOperationInProgress || current.isRegisteringBusiness) return

        lastRetryableAction = RetryableAction.VERIFY_DATABASE
        connectivityMonitor.refreshState()

        sessionState.value = current.copy(
            isDatabaseOperationInProgress = true,
            lastError = null,
            statusMessage = "Checking Cloud Firestore server authorization...",
            actionGuidance = null,
            lastOperation = "get_user_profile_server",
            lastPath = "users/${account.shortUidPreview}"
        )

        viewModelScope.launch {
            val readResult = profileRepository.fetchOwnUserProfileFromServer()
            readResult.fold(
                onSuccess = { outcome ->
                    connectivityMonitor.reportBackendReachable()
                    val memberships = profileRepository.fetchOwnBusinessMembershipsFromServer()
                        .getOrDefault(emptyList())
                    val privateContact = profileRepository.fetchOwnPrivateContactFromServer()
                        .getOrNull()
                    val pendingInvites = if (!account.phoneNumber.isNullOrBlank()) {
                        teamAccessRepository.fetchPendingInvitationsForCurrentUser()
                            .getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }

                    var loadedProfile = (outcome as? CloudProfileServerReadResult.Found)?.profile
                    var profileExists = outcome is CloudProfileServerReadResult.Found
                    var refreshedPrivateContact = privateContact

                    // When user created account with their name via Create Account screen and has no profile doc yet,
                    // save `/users/{uid}` and `/users/{uid}/private/contact` cleanly right after verification.
                    if (!profileExists && !autoSavePendingDisplayName.isNullOrBlank()) {
                        profileRepository.createOrUpdateOwnUserProfile(
                            displayName = autoSavePendingDisplayName,
                            preferredLanguage = preferredLanguageCode,
                            privateEmail = account.email,
                            privatePhone = account.phoneNumber ?: sessionState.value.phoneAuth.normalizedE164Phone
                        ).onSuccess { saved ->
                            loadedProfile = saved.profile
                            profileExists = true
                            refreshedPrivateContact = profileRepository.fetchOwnPrivateContactFromServer()
                                .getOrNull() ?: refreshedPrivateContact
                        }
                    }

                    val resolvedActiveBizId = resolveInitialActiveBusinessId(
                        savedActiveBusinessId = loadedProfile?.activeBusinessId
                            ?: sessionState.value.activeBusinessId
                            ?: sessionGateStore.readLastActiveBusinessId(),
                        memberships = memberships
                    )
                    val activeCount = memberships.count { it.status == CloudMembershipStatus.ACTIVE.name }

                    val (statusMsg, guidanceMsg, opName) = when {
                        pendingInvites.isNotEmpty() && activeCount == 0 -> Triple(
                            "${pendingInvites.size} staff invitation${if (pendingInvites.size == 1) "" else "s"} waiting for your mobile number.",
                            "Accept an invitation to join the business workspace immediately.",
                            "get_user_profile_server_found"
                        )
                        profileExists && activeCount == 0 -> Triple(
                            "Cloud account verified. No cloud business registered yet.",
                            "Register your business in Mark OS Cloud or check for a staff invitation.",
                            "get_user_profile_server_found"
                        )
                        profileExists && activeCount > 1 && resolvedActiveBizId == null -> Triple(
                            "Cloud account verified. $activeCount businesses found.",
                            "Select the active business you want to work with on this device.",
                            "get_user_profile_server_found"
                        )
                        profileExists -> Triple(
                            "Cloud database connection verified from server.",
                            "Your cloud merchant profile and business access are confirmed.",
                            "get_user_profile_server_found"
                        )
                        else -> Triple(
                            "Cloud database server reached. Complete your account details to get started.",
                            "Local POS data stays private on this device and is never uploaded automatically.",
                            "get_user_profile_server_not_found"
                        )
                    }

                    val fromServer = when (outcome) {
                        is CloudProfileServerReadResult.Found -> outcome.fromServer
                        is CloudProfileServerReadResult.NotFound -> outcome.fromServer
                    }
                    val verifiedAt = when (outcome) {
                        is CloudProfileServerReadResult.Found -> outcome.verifiedAtEpochMs
                        is CloudProfileServerReadResult.NotFound -> outcome.verifiedAtEpochMs
                    }

                    val canEnterWorkspaceDirectly = profileExists && resolvedActiveBizId != null

                    sessionState.value = sessionState.value.copy(
                        isDatabaseOperationInProgress = false,
                        userProfile = loadedProfile,
                        privateContact = refreshedPrivateContact,
                        userProfileExistsOnServer = profileExists,
                        userProfileDataOrigin = if (fromServer) CloudDataSourceOrigin.SERVER else CloudDataSourceOrigin.CACHE,
                        hasVerifiedServerOperation = fromServer,
                        businessMemberships = memberships,
                        pendingInvitations = pendingInvites,
                        activeBusinessId = resolvedActiveBizId,
                        activeOutletId = if (resolvedActiveBizId != null && resolvedActiveBizId == loadedProfile?.activeBusinessId) {
                            loadedProfile?.activeOutletId
                        } else null,
                        activeBusiness = if (resolvedActiveBizId == null) null else sessionState.value.activeBusiness,
                        activeBusinessOutlets = if (resolvedActiveBizId == null) emptyList() else sessionState.value.activeBusinessOutlets,
                        sentInvitations = if (resolvedActiveBizId == null) emptyList() else sessionState.value.sentInvitations,
                        businessMembers = if (resolvedActiveBizId == null) emptyList() else sessionState.value.businessMembers,
                        postAuthSetupDismissed = sessionState.value.postAuthSetupDismissed || canEnterWorkspaceDirectly,
                        authEntryDestination = if (canEnterWorkspaceDirectly) {
                            AuthEntryDestination.WELCOME
                        } else {
                            sessionState.value.authEntryDestination
                        },
                        lastError = null,
                        statusMessage = statusMsg,
                        actionGuidance = guidanceMsg,
                        lastVerifiedEpochMs = verifiedAt,
                        lastOperation = opName
                    )

                    if (resolvedActiveBizId != null) {
                        sessionGateStore.writeLastActiveWorkspace(
                            businessId = resolvedActiveBizId,
                            outletId = loadedProfile?.activeOutletId
                        )
                        loadAuthorizedBusinessContext(
                            businessId = resolvedActiveBizId,
                            preferredOutletId = loadedProfile?.activeOutletId
                        )
                    }
                },
                onFailure = { throwable ->
                    handleRepositoryFailure(throwable, operationFallback = "get_user_profile_server")
                }
            )
        }
    }

    /**
     * Opens the explicit confirmation dialog before creating or updating `/users/{uid}` and
     * `/users/{uid}/private/contact`.
     */
    fun requestProfileCreateOrUpdateConfirmation() {
        if (sessionState.value.authenticatedAccount == null) return
        sessionState.value = sessionState.value.copy(showProfileCreateConfirmDialog = true)
    }

    fun dismissProfileCreateConfirmation() {
        sessionState.value = sessionState.value.copy(showProfileCreateConfirmDialog = false)
    }

    /**
     * Explicitly confirmed, idempotent creation or authorized update of `/users/{uid}` and isolated
     * `/users/{uid}/private/contact`, verified with a `Source.SERVER` readback.
     */
    fun confirmCreateOrUpdateUserProfile(
        preferredLanguageCode: String,
        displayNameOverride: String? = null,
        privatePhoneOverride: String? = null
    ) {
        val current = sessionState.value
        val account = current.authenticatedAccount ?: return
        if (current.isDatabaseOperationInProgress || current.isRegisteringBusiness) return

        val resolvedName = CloudUserProfile.sanitizeDisplayName(
            raw = displayNameOverride?.takeIf { it.isNotBlank() }
                ?: current.userProfile?.displayName?.takeIf { it.isNotBlank() }
                ?: account.displayName,
            fallback = "Mark OS User"
        )
        val resolvedPhone = privatePhoneOverride?.trim()?.takeIf { it.isNotEmpty() }
            ?: current.privateContact?.phone

        lastProfileDisplayName = resolvedName
        lastProfileLanguageCode = preferredLanguageCode
        lastProfilePhone = resolvedPhone
        lastRetryableAction = RetryableAction.CREATE_OR_UPDATE_PROFILE
        connectivityMonitor.refreshState()

        sessionState.value = current.copy(
            showProfileCreateConfirmDialog = false,
            isDatabaseOperationInProgress = true,
            lastError = null,
            statusMessage = "Saving and confirming cloud profile on server...",
            actionGuidance = null,
            lastOperation = "upsert_user_profile",
            lastPath = "users/${account.shortUidPreview}"
        )

        viewModelScope.launch {
            val result = profileRepository.createOrUpdateOwnUserProfile(
                displayName = resolvedName,
                preferredLanguage = preferredLanguageCode,
                privateEmail = account.email,
                privatePhone = resolvedPhone
            )

            result.fold(
                onSuccess = { verified ->
                    connectivityMonitor.reportBackendReachable()
                    val memberships = profileRepository.fetchOwnBusinessMembershipsFromServer()
                        .getOrDefault(sessionState.value.businessMemberships)
                    val refreshedContact = profileRepository.fetchOwnPrivateContactFromServer()
                        .getOrNull() ?: sessionState.value.privateContact
                    sessionState.value = sessionState.value.copy(
                        isDatabaseOperationInProgress = false,
                        userProfile = verified.profile,
                        privateContact = refreshedContact,
                        userProfileExistsOnServer = true,
                        userProfileDataOrigin = if (verified.fromServer) CloudDataSourceOrigin.SERVER else CloudDataSourceOrigin.CACHE,
                        hasVerifiedServerOperation = verified.fromServer,
                        businessMemberships = memberships,
                        lastError = null,
                        statusMessage = if (verified.wasCreated) {
                            "Cloud profile created and confirmed from Firestore server."
                        } else {
                            "Cloud profile updated and confirmed from Firestore server."
                        },
                        actionGuidance = if (verified.privateContactSynced) {
                            "Owner contact details are stored strictly in /users/{uid}/private/contact."
                        } else {
                            null
                        },
                        lastVerifiedEpochMs = verified.verifiedAtEpochMs,
                        lastOperation = if (verified.wasCreated) "create_user_profile_verified" else "update_user_profile_verified"
                    )
                },
                onFailure = { throwable ->
                    handleRepositoryFailure(throwable, operationFallback = "upsert_user_profile")
                }
            )
        }
    }

    /**
     * Opens the customer-facing Business Registration review dialog pre-filled from the local
     * [StoreSettingsEntity]. Uses persisted stable `(businessId, outletId)` per UID so retries
     * never create duplicate businesses. Never uploads local Room POS records.
     */
    fun openBusinessRegistrationReview(storeSettings: StoreSettingsEntity) {
        val current = sessionState.value
        val account = current.authenticatedAccount ?: return
        if (current.isRegisteringBusiness) return

        val (stableBizId, stableOutletId) = businessRegistrationRepository.getOrCreatePendingDraftIds(account.uid)
        val draft = current.businessRegistrationDraft
            ?.takeIf { it.businessId == stableBizId && it.outletId == stableOutletId }
            ?: CloudBusinessRegistrationDraft.fromLocalStoreSettings(
                settings = storeSettings,
                stableBusinessId = stableBizId,
                stableOutletId = stableOutletId
            )

        sessionState.value = current.copy(
            businessRegistrationDraft = draft,
            showBusinessRegistrationDialog = true,
            lastError = null
        )
    }

    fun dismissBusinessRegistrationReview() {
        sessionState.value = sessionState.value.copy(showBusinessRegistrationDialog = false)
    }

    /**
     * Executes real customer business registration using the authorized 4-document atomic WriteBatch:
     * `/businesses/{businessId}`, `/businesses/{businessId}/members/{uid}`,
     * `/businesses/{businessId}/outlets/{outletId}`, `/users/{uid}/businessMemberships/{businessId}`.
     *
     * Persists active business/outlet selection on `/users/{uid}` and confirms from `Source.SERVER`.
     * Never uploads local Room products, sales, customers, or financial records.
     */
    fun confirmRegisterBusiness(
        draft: CloudBusinessRegistrationDraft,
        preferredLanguageCode: String
    ) {
        val current = sessionState.value
        val account = current.authenticatedAccount ?: return
        if (current.isRegisteringBusiness || current.isDatabaseOperationInProgress) return

        val validation = CloudBusinessRegistrationRepository.buildAtomicBatchPayloads(account.uid, draft)
        if (validation.isFailure) {
            handleRepositoryFailure(
                validation.exceptionOrNull() ?: IllegalArgumentException("Invalid business registration details."),
                operationFallback = "validate_business_registration"
            )
            return
        }

        lastBusinessDraftForRetry = draft
        lastProfileLanguageCode = preferredLanguageCode
        lastRetryableAction = RetryableAction.REGISTER_BUSINESS
        connectivityMonitor.refreshState()

        sessionState.value = current.copy(
            businessRegistrationDraft = draft,
            showBusinessRegistrationDialog = false,
            isRegisteringBusiness = true,
            lastError = null,
            statusMessage = "Registering ${draft.displayName.trim()} in Mark OS Cloud...",
            actionGuidance = "Creating your business, owner membership, and primary outlet atomically.",
            lastOperation = "register_business_atomic",
            lastPath = "businesses/${draft.businessId.take(10)}..."
        )

        viewModelScope.launch {
            val result = businessRegistrationRepository.registerBusinessAtomically(draft)
            result.fold(
                onSuccess = { registered ->
                    connectivityMonitor.reportBackendReachable()
                    // Clear persisted pending draft IDs so any future "Register Another Business" uses fresh IDs
                    businessRegistrationRepository.clearPendingDraftIds(account.uid)
                    lastBusinessDraftForRetry = null

                    val fallbackDisplayName = CloudUserProfile.sanitizeDisplayName(
                        raw = sessionState.value.userProfile?.displayName ?: account.displayName,
                        fallback = "Mark OS User"
                    )
                    // Ensure /users/{uid} exists and persists activeBusinessId + activeOutletId
                    val updatedProfile = profileRepository.updateActiveBusinessSelection(
                        businessId = registered.businessId,
                        outletId = registered.primaryOutletId,
                        fallbackDisplayName = fallbackDisplayName,
                        fallbackLanguage = preferredLanguageCode
                    ).getOrNull()

                    val memberships = profileRepository.fetchOwnBusinessMembershipsFromServer()
                        .getOrDefault(sessionState.value.businessMemberships)
                    val outlets = businessRegistrationRepository
                        .fetchAuthorizedOutletsFromServer(registered.businessId)
                        .getOrDefault(emptyList())

                    sessionGateStore.writeLastActiveWorkspace(
                        businessId = registered.businessId,
                        outletId = registered.primaryOutletId
                    )
                    sessionState.value = sessionState.value.copy(
                        isRegisteringBusiness = false,
                        businessRegistrationDraft = null,
                        userProfile = updatedProfile ?: sessionState.value.userProfile,
                        userProfileExistsOnServer = if (updatedProfile != null) true else sessionState.value.userProfileExistsOnServer,
                        userProfileDataOrigin = if (registered.fromServer) CloudDataSourceOrigin.SERVER else sessionState.value.userProfileDataOrigin,
                        hasVerifiedServerOperation = registered.fromServer || sessionState.value.hasVerifiedServerOperation,
                        businessMemberships = memberships,
                        activeBusinessId = registered.businessId,
                        activeOutletId = registered.primaryOutletId,
                        activeBusiness = registered.business,
                        activeBusinessOutlets = outlets,
                        postAuthSetupDismissed = true,
                        authEntryDestination = AuthEntryDestination.WELCOME,
                        lastError = null,
                        statusMessage = if (registered.alreadyExistedForOwner) {
                            "${registered.business.displayName} is already registered and confirmed on server."
                        } else {
                            "${registered.business.displayName} registered in Mark OS Cloud with OWNER access."
                        },
                        actionGuidance = "Local catalog, bills, and customer records stay on this device until sync is enabled in a later phase.",
                        lastVerifiedEpochMs = registered.verifiedAtEpochMs,
                        lastOperation = "register_business_verified"
                    )
                },
                onFailure = { throwable ->
                    sessionState.value = sessionState.value.copy(
                        isRegisteringBusiness = false,
                        businessRegistrationDraft = draft
                    )
                    handleRepositoryFailure(throwable, operationFallback = "register_business_atomic")
                }
            )
        }
    }

    /**
     * Switches the active cloud business context for returning merchants with authorized memberships,
     * fetches the business details and authorized outlets from `Source.SERVER`, and persists the
     * selection to `/users/{uid}`.
     */
    fun selectActiveBusiness(
        businessId: String,
        preferredLanguageCode: String = lastProfileLanguageCode,
        persistToProfile: Boolean = true
    ) {
        val current = sessionState.value
        val account = current.authenticatedAccount ?: return
        val membership = current.businessMemberships.firstOrNull {
            it.businessId == businessId && it.status == CloudMembershipStatus.ACTIVE.name
        } ?: return

        lastProfileLanguageCode = preferredLanguageCode
        sessionState.value = current.copy(
            isLoadingBusinessContext = true,
            lastError = null,
            teamAccessFeedback = null,
            teamAccessError = null,
            statusMessage = "Loading ${membership.businessDisplayName} from server...",
            lastOperation = "select_active_business",
            lastPath = "businesses/${businessId.take(10)}..."
        )

        viewModelScope.launch {
            loadAuthorizedBusinessContext(
                businessId = businessId,
                preferredOutletId = if (current.userProfile?.activeBusinessId == businessId) {
                    current.userProfile.activeOutletId
                } else null,
                persistSelectionToProfile = persistToProfile,
                preferredLanguageCode = preferredLanguageCode,
                accountFallbackName = account.displayName
            )
        }
    }

    /**
     * Switches the active outlet within the currently selected business and persists the selection
     * to `/users/{uid}`.
     */
    fun selectActiveOutlet(
        outletId: String,
        preferredLanguageCode: String = lastProfileLanguageCode
    ) {
        val current = sessionState.value
        val account = current.authenticatedAccount ?: return
        val businessId = current.activeBusinessId ?: return
        val outlet = current.activeBusinessOutlets.firstOrNull { it.outletId == outletId } ?: return

        sessionGateStore.writeLastActiveWorkspace(
            businessId = businessId,
            outletId = outletId
        )
        sessionState.value = current.copy(
            activeOutletId = outletId,
            statusMessage = "Active outlet set to ${outlet.name}.",
            lastOperation = "select_active_outlet"
        )

        viewModelScope.launch {
            val fallbackDisplayName = CloudUserProfile.sanitizeDisplayName(
                raw = current.userProfile?.displayName ?: account.displayName,
                fallback = "Mark OS User"
            )
            profileRepository.updateActiveBusinessSelection(
                businessId = businessId,
                outletId = outletId,
                fallbackDisplayName = fallbackDisplayName,
                fallbackLanguage = preferredLanguageCode
            ).onSuccess { updatedProfile ->
                sessionState.value = sessionState.value.copy(
                    userProfile = updatedProfile,
                    userProfileExistsOnServer = true,
                    activeOutletId = outletId
                )
            }
        }
    }

    private suspend fun loadAuthorizedBusinessContext(
        businessId: String,
        preferredOutletId: String? = null,
        persistSelectionToProfile: Boolean = false,
        preferredLanguageCode: String = lastProfileLanguageCode,
        accountFallbackName: String? = sessionState.value.authenticatedAccount?.displayName
    ) {
        sessionState.value = sessionState.value.copy(isLoadingBusinessContext = true)
        val businessResult = businessRegistrationRepository.fetchAuthorizedBusinessDetailsFromServer(businessId)
        val outletsResult = businessRegistrationRepository.fetchAuthorizedOutletsFromServer(businessId)

        if (businessResult.isFailure) {
            sessionState.value = sessionState.value.copy(isLoadingBusinessContext = false)
            handleRepositoryFailure(
                businessResult.exceptionOrNull() ?: IllegalStateException("Failed to load business details."),
                operationFallback = "get_business_details"
            )
            return
        }

        val business = businessResult.getOrNull()
        val outlets = outletsResult.getOrDefault(emptyList())
        val resolvedOutletId = resolveInitialActiveOutletId(preferredOutletId, outlets)

        var updatedProfile = sessionState.value.userProfile
        if (persistSelectionToProfile && business != null) {
            val fallbackName = CloudUserProfile.sanitizeDisplayName(
                raw = updatedProfile?.displayName ?: accountFallbackName,
                fallback = "Mark OS User"
            )
            profileRepository.updateActiveBusinessSelection(
                businessId = businessId,
                outletId = resolvedOutletId,
                fallbackDisplayName = fallbackName,
                fallbackLanguage = preferredLanguageCode
            ).onSuccess { saved ->
                updatedProfile = saved
            }
        }

        sessionGateStore.writeLastActiveWorkspace(
            businessId = businessId,
            outletId = resolvedOutletId
        )

        val roleForBiz = sessionState.value.businessMemberships
            .firstOrNull { it.businessId == businessId && it.status == CloudMembershipStatus.ACTIVE.name }
            ?.role
            ?.let { CloudBusinessRole.parseOrDefault(it) }
        val uid = sessionState.value.authenticatedAccount?.uid
        val canInspectTeam = roleForBiz == CloudBusinessRole.OWNER ||
            roleForBiz == CloudBusinessRole.MANAGER ||
            (business != null && business.ownerUserId == uid)
        val isOwner = roleForBiz == CloudBusinessRole.OWNER || (business != null && business.ownerUserId == uid)

        val members = if (canInspectTeam) {
            teamAccessRepository.fetchBusinessMembers(businessId).getOrDefault(emptyList())
        } else {
            emptyList()
        }
        val ownMemberRecord: CloudBusinessMember? = members.firstOrNull { it.userId == uid } ?: run {
            if (!uid.isNullOrBlank()) {
                val firestore = MarkOsCloudFoundation.getActiveFirestoreOrNull(context)
                runCatching {
                    val snap = firestore?.document(com.example.data.cloud.CloudPaths.businessMember(businessId, uid))
                        ?.get(com.google.firebase.firestore.Source.SERVER)
                        ?.await()
                    if (snap != null && snap.exists()) {
                        @Suppress("UNCHECKED_CAST")
                        val outList = (snap.get("assignedOutletIds") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                        @Suppress("UNCHECKED_CAST")
                        val permList = (snap.get("permissions") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                        CloudBusinessMember(
                            id = snap.id,
                            businessId = snap.getString("businessId") ?: businessId,
                            userId = snap.getString("userId") ?: uid,
                            role = CloudBusinessRole.parseOrDefault(snap.getString("role")).name,
                            outletScope = CloudOutletScope.parseOrDefault(snap.getString("outletScope")).name,
                            assignedOutletIds = outList,
                            status = CloudMembershipStatus.parseOrDefault(snap.getString("status")).name,
                            invitedByUserId = snap.getString("invitedByUserId").orEmpty(),
                            invitationId = snap.getString("invitationId"),
                            permissions = permList,
                            permissionsCustomized = snap.getBoolean("permissionsCustomized") ?: permList.isNotEmpty()
                        )
                    } else null
                }.getOrNull()
            } else null
        }
        val sentInvites = if (isOwner) {
            teamAccessRepository.fetchSentInvitationsForBusiness(businessId).getOrDefault(emptyList())
        } else {
            emptyList()
        }

        if (!uid.isNullOrBlank()) {
            attachCurrentMemberListenerIfNeeded(businessId, uid)
        }

        sessionState.value = sessionState.value.copy(
            isLoadingBusinessContext = false,
            activeBusinessId = businessId,
            activeOutletId = resolvedOutletId,
            activeBusiness = business,
            activeBusinessOutlets = outlets,
            businessMembers = members,
            currentMemberRecord = ownMemberRecord,
            sentInvitations = sentInvites,
            userProfile = updatedProfile,
            postAuthSetupDismissed = true,
            authEntryDestination = AuthEntryDestination.WELCOME,
            statusMessage = business?.let { "Active cloud business: ${it.displayName}." }
                ?: sessionState.value.statusMessage,
            lastOperation = "business_context_loaded"
        )
    }

    // =========================================================================
    // Phase 4B: Phone-Bound Staff Invitations & Role/Outlet Access Management
    // =========================================================================

    fun clearTeamAccessMessages() {
        sessionState.value = sessionState.value.copy(
            teamAccessFeedback = null,
            teamAccessError = null
        )
    }

    fun startPhoneLinkingForInvite(
        activityContext: Context,
        rawPhoneInput: String
    ) {
        startPhoneVerification(
            activityContext = activityContext,
            rawPhoneInput = rawPhoneInput,
            isCreateAccount = false,
            userName = sessionState.value.userProfile?.displayName
                ?: sessionState.value.authenticatedAccount?.displayName.orEmpty(),
            isLinkingToCurrentAccount = true
        )
    }

    fun refreshPendingInvitations() {
        val account = sessionState.value.authenticatedAccount ?: return
        if (account.phoneNumber.isNullOrBlank()) {
            sessionState.value = sessionState.value.copy(
                pendingInvitations = emptyList(),
                teamAccessFeedback = null,
                teamAccessError = "Verify your mobile number to check staff invitations."
            )
            return
        }
        sessionState.value = sessionState.value.copy(
            isLoadingTeamAccess = true,
            teamAccessError = null
        )
        viewModelScope.launch {
            teamAccessRepository.fetchPendingInvitationsForCurrentUser().fold(
                onSuccess = { invites ->
                    sessionState.value = sessionState.value.copy(
                        isLoadingTeamAccess = false,
                        pendingInvitations = invites,
                        teamAccessFeedback = if (invites.isEmpty()) {
                            "No pending staff invitations found for ${PhoneNumberNormalizer.formatForDisplay(account.phoneNumber)}."
                        } else {
                            "${invites.size} pending invitation${if (invites.size == 1) "" else "s"} ready to accept."
                        },
                        teamAccessError = null
                    )
                },
                onFailure = { err ->
                    val classified = extractClassifiedError(err)
                    sessionState.value = sessionState.value.copy(
                        isLoadingTeamAccess = false,
                        teamAccessError = classified.userMessage
                    )
                }
            )
        }
    }

    fun acceptPendingInvitation(
        invitationId: String,
        preferredLanguageCode: String = lastProfileLanguageCode
    ) {
        val current = sessionState.value
        val account = current.authenticatedAccount ?: return
        if (current.isSubmittingTeamAction) return

        lastProfileLanguageCode = preferredLanguageCode
        sessionState.value = current.copy(
            isSubmittingTeamAction = true,
            teamAccessFeedback = null,
            teamAccessError = null,
            lastOperation = "accept_staff_invitation"
        )

        viewModelScope.launch {
            teamAccessRepository.acceptInvitationAtomically(invitationId).fold(
                onSuccess = { accepted ->
                    connectivityMonitor.reportBackendReachable()
                    val memberships = profileRepository.fetchOwnBusinessMembershipsFromServer()
                        .getOrDefault(sessionState.value.businessMemberships)
                    val remainingInvites = teamAccessRepository.fetchPendingInvitationsForCurrentUser()
                        .getOrDefault(sessionState.value.pendingInvitations.filterNot { it.invitationId == invitationId })

                    val fallbackName = CloudUserProfile.sanitizeDisplayName(
                        raw = sessionState.value.userProfile?.displayName ?: account.displayName,
                        fallback = accepted.invitedName.ifBlank { "Mark OS Staff" }
                    )
                    val preferredOutlet = accepted.assignedOutletIds.firstOrNull()
                    val savedProfile = profileRepository.updateActiveBusinessSelection(
                        businessId = accepted.businessId,
                        outletId = preferredOutlet,
                        fallbackDisplayName = fallbackName,
                        fallbackLanguage = preferredLanguageCode
                    ).getOrNull() ?: sessionState.value.userProfile

                    sessionState.value = sessionState.value.copy(
                        isSubmittingTeamAction = false,
                        businessMemberships = memberships,
                        pendingInvitations = remainingInvites,
                        userProfile = savedProfile,
                        userProfileExistsOnServer = true,
                        hasVerifiedServerOperation = true,
                        userProfileDataOrigin = CloudDataSourceOrigin.SERVER,
                        teamAccessFeedback = "Joined ${accepted.businessDisplayName} as ${accepted.role}.",
                        teamAccessError = null,
                        lastOperation = "accept_staff_invitation_verified"
                    )

                    loadAuthorizedBusinessContext(
                        businessId = accepted.businessId,
                        preferredOutletId = preferredOutlet,
                        persistSelectionToProfile = true,
                        preferredLanguageCode = preferredLanguageCode,
                        accountFallbackName = fallbackName
                    )
                },
                onFailure = { err ->
                    val classified = extractClassifiedError(err)
                    sessionState.value = sessionState.value.copy(
                        isSubmittingTeamAction = false,
                        teamAccessError = classified.userMessage
                    )
                }
            )
        }
    }

    fun refreshBusinessTeamAccess() {
        val current = sessionState.value
        val businessId = current.activeBusinessId ?: return
        if (!current.canManageTeamAccess) return

        sessionState.value = current.copy(
            isLoadingTeamAccess = true,
            teamAccessError = null
        )
        viewModelScope.launch {
            val membersResult = teamAccessRepository.fetchBusinessMembers(businessId)
            val invitesResult = if (current.isOwnerOfActiveBusiness) {
                teamAccessRepository.fetchSentInvitationsForBusiness(businessId)
            } else {
                Result.success(emptyList())
            }
            val firstError = membersResult.exceptionOrNull() ?: invitesResult.exceptionOrNull()
            sessionState.value = sessionState.value.copy(
                isLoadingTeamAccess = false,
                businessMembers = membersResult.getOrDefault(sessionState.value.businessMembers),
                sentInvitations = invitesResult.getOrDefault(sessionState.value.sentInvitations),
                teamAccessError = firstError?.let { extractClassifiedError(it).userMessage }
            )
        }
    }

    fun sendStaffInvitation(
        invitedName: String,
        rawPhoneInput: String,
        role: CloudBusinessRole,
        outletScope: CloudOutletScope,
        assignedOutletIds: List<String>,
        permissions: List<String>? = null,
        permissionsCustomized: Boolean = false
    ) {
        val current = sessionState.value
        val account = current.authenticatedAccount ?: return
        val businessId = current.activeBusinessId ?: return
        if (!current.isOwnerOfActiveBusiness) {
            sessionState.value = current.copy(
                teamAccessError = "Only the business owner can invite new team members."
            )
            return
        }
        val businessName = current.activeBusinessDisplayTitle
        val ownerUid = current.activeBusiness?.ownerUserId ?: account.uid
        val draft = CloudStaffInviteDraft(
            businessId = businessId,
            businessDisplayName = businessName,
            ownerUserId = ownerUid,
            invitedName = invitedName,
            rawPhoneInput = rawPhoneInput,
            role = role,
            outletScope = outletScope,
            assignedOutletIds = assignedOutletIds,
            permissions = permissions,
            permissionsCustomized = permissionsCustomized
        )

        sessionState.value = current.copy(
            isSubmittingTeamAction = true,
            teamAccessFeedback = null,
            teamAccessError = null,
            lastOperation = "send_staff_invitation"
        )

        viewModelScope.launch {
            teamAccessRepository.createStaffInvitation(draft).fold(
                onSuccess = { created ->
                    val refreshedInvites = teamAccessRepository.fetchSentInvitationsForBusiness(businessId)
                        .getOrDefault(listOf(created) + sessionState.value.sentInvitations.filterNot { it.invitationId == created.invitationId })
                    sessionState.value = sessionState.value.copy(
                        isSubmittingTeamAction = false,
                        sentInvitations = refreshedInvites,
                        teamAccessFeedback = "Invitation created for ${created.invitedName} (${PhoneNumberNormalizer.formatForDisplay(created.invitedPhoneE164)}). They will see it automatically when they sign in with this mobile number.",
                        teamAccessError = null,
                        lastOperation = "send_staff_invitation_verified"
                    )
                },
                onFailure = { err ->
                    val msg = if (err is IllegalArgumentException) {
                        err.message ?: "Check invitation details."
                    } else {
                        extractClassifiedError(err).userMessage
                    }
                    sessionState.value = sessionState.value.copy(
                        isSubmittingTeamAction = false,
                        teamAccessError = msg
                    )
                }
            )
        }
    }

    fun revokePendingInvitation(invitationId: String) {
        val current = sessionState.value
        val businessId = current.activeBusinessId ?: return
        if (!current.isOwnerOfActiveBusiness || current.isSubmittingTeamAction) return

        sessionState.value = current.copy(
            isSubmittingTeamAction = true,
            teamAccessFeedback = null,
            teamAccessError = null
        )
        viewModelScope.launch {
            teamAccessRepository.revokePendingInvitation(invitationId).fold(
                onSuccess = {
                    val refreshedInvites = teamAccessRepository.fetchSentInvitationsForBusiness(businessId)
                        .getOrDefault(
                            sessionState.value.sentInvitations.map {
                                if (it.invitationId == invitationId) it.copy(status = "REVOKED") else it
                            }
                        )
                    sessionState.value = sessionState.value.copy(
                        isSubmittingTeamAction = false,
                        sentInvitations = refreshedInvites,
                        teamAccessFeedback = "Pending invitation cancelled.",
                        teamAccessError = null
                    )
                },
                onFailure = { err ->
                    sessionState.value = sessionState.value.copy(
                        isSubmittingTeamAction = false,
                        teamAccessError = extractClassifiedError(err).userMessage
                    )
                }
            )
        }
    }

    fun updateStaffMemberAccess(
        memberUid: String,
        newRole: CloudBusinessRole,
        newOutletScope: CloudOutletScope,
        newAssignedOutletIds: List<String>,
        newStatus: CloudMembershipStatus,
        newPermissions: List<String>? = null,
        permissionsCustomized: Boolean? = null
    ) {
        val current = sessionState.value
        val businessId = current.activeBusinessId ?: return
        if (!current.isOwnerOfActiveBusiness || current.isSubmittingTeamAction) return
        val businessName = current.activeBusinessDisplayTitle

        sessionState.value = current.copy(
            isSubmittingTeamAction = true,
            teamAccessFeedback = null,
            teamAccessError = null,
            lastOperation = "update_staff_member_access"
        )
        viewModelScope.launch {
            teamAccessRepository.updateMemberAccessAtomically(
                businessId = businessId,
                businessDisplayName = businessName,
                memberUid = memberUid,
                newRole = newRole,
                newOutletScope = newOutletScope,
                newAssignedOutletIds = newAssignedOutletIds,
                newStatus = newStatus,
                newPermissions = newPermissions,
                permissionsCustomized = permissionsCustomized
            ).fold(
                onSuccess = {
                    val refreshedMembers = teamAccessRepository.fetchBusinessMembers(businessId)
                        .getOrDefault(sessionState.value.businessMembers)
                    sessionState.value = sessionState.value.copy(
                        isSubmittingTeamAction = false,
                        businessMembers = refreshedMembers,
                        teamAccessFeedback = if (newStatus == CloudMembershipStatus.REVOKED) {
                            "Staff access suspended immediately."
                        } else {
                            "Staff permissions updated on server."
                        },
                        teamAccessError = null
                    )
                },
                onFailure = { err ->
                    sessionState.value = sessionState.value.copy(
                        isSubmittingTeamAction = false,
                        teamAccessError = extractClassifiedError(err).userMessage
                    )
                }
            )
        }
    }

    fun revokeStaffMember(memberUid: String) {
        val member = sessionState.value.businessMembers.firstOrNull { it.userId == memberUid } ?: return
        val role = CloudBusinessRole.parseOrDefault(member.role)
        val scope = CloudOutletScope.parseOrDefault(member.outletScope)
        updateStaffMemberAccess(
            memberUid = memberUid,
            newRole = role,
            newOutletScope = scope,
            newAssignedOutletIds = member.assignedOutletIds,
            newStatus = CloudMembershipStatus.REVOKED
        )
    }

    /**
     * Explicitly initiated debug-only synthetic 4-document atomic business registration test.
     * Preserves stable `businessId` and `outletId` across retries and NEVER reads or uploads
     * real local Room merchant data.
     */
    fun registerSyntheticDevelopmentBusiness() {
        if (!BuildConfig.DEBUG) return
        val current = sessionState.value
        if (current.authenticatedAccount == null || current.isDatabaseOperationInProgress || current.isRegisteringBusiness) return

        val draft = activeSyntheticDraft ?: CloudBusinessRegistrationDraft.createSyntheticDevelopmentDraft().also {
            activeSyntheticDraft = it
        }
        lastRetryableAction = RetryableAction.REGISTER_SYNTHETIC_BUSINESS

        sessionState.value = current.copy(
            isDatabaseOperationInProgress = true,
            lastError = null,
            syntheticBusinessDraft = SyntheticBusinessDraftState(
                businessId = draft.businessId,
                outletId = draft.outletId,
                businessDisplayName = draft.displayName,
                outletName = draft.primaryOutletName,
                outletCode = draft.primaryOutletCode,
                isSubmitting = true,
                isServerVerified = false,
                statusMessage = "Submitting atomic 4-document WriteBatch..."
            ),
            lastOperation = "atomic_business_bootstrap",
            lastPath = "businesses/${draft.businessId.take(8)}..."
        )

        viewModelScope.launch {
            val result = businessRegistrationRepository.registerBusinessAtomically(draft)
            result.fold(
                onSuccess = { registered ->
                    connectivityMonitor.reportBackendReachable()
                    val memberships = profileRepository.fetchOwnBusinessMembershipsFromServer()
                        .getOrDefault(sessionState.value.businessMemberships)
                    sessionState.value = sessionState.value.copy(
                        isDatabaseOperationInProgress = false,
                        businessMemberships = memberships,
                        userProfileDataOrigin = if (registered.fromServer) CloudDataSourceOrigin.SERVER else sessionState.value.userProfileDataOrigin,
                        hasVerifiedServerOperation = registered.fromServer || sessionState.value.hasVerifiedServerOperation,
                        lastError = null,
                        statusMessage = if (registered.alreadyExistedForOwner) {
                            "Synthetic business identity already exists and is confirmed on server."
                        } else {
                            "Synthetic 4-document business identity created atomically and confirmed on server."
                        },
                        syntheticBusinessDraft = SyntheticBusinessDraftState(
                            businessId = registered.businessId,
                            outletId = registered.primaryOutletId,
                            businessDisplayName = registered.business.displayName,
                            outletName = draft.primaryOutletName,
                            outletCode = draft.primaryOutletCode,
                            isSubmitting = false,
                            isServerVerified = registered.fromServer,
                            statusMessage = if (registered.alreadyExistedForOwner) {
                                "Idempotent retry confirmed existing business (${registered.businessId})."
                            } else {
                                "Atomic 4-document WriteBatch confirmed (${registered.businessId})."
                            }
                        ),
                        lastVerifiedEpochMs = registered.verifiedAtEpochMs,
                        lastOperation = "atomic_business_bootstrap_verified"
                    )
                },
                onFailure = { throwable ->
                    val classified = extractClassifiedError(throwable)
                    sessionState.value = sessionState.value.copy(
                        syntheticBusinessDraft = SyntheticBusinessDraftState(
                            businessId = draft.businessId,
                            outletId = draft.outletId,
                            businessDisplayName = draft.displayName,
                            outletName = draft.primaryOutletName,
                            outletCode = draft.primaryOutletCode,
                            isSubmitting = false,
                            isServerVerified = false,
                            statusMessage = "Atomic batch failed (${classified.code}). Stable IDs preserved for retry."
                        )
                    )
                    handleRepositoryFailure(throwable, operationFallback = "atomic_business_bootstrap")
                }
            )
        }
    }

    /**
     * Retries the last non-permanent cloud operation. Never auto-retries permanent permission failures.
     */
    fun retryLastAction() {
        val current = sessionState.value
        if (current.lastError?.isPermanent == true) return
        when (lastRetryableAction) {
            RetryableAction.VERIFY_DATABASE -> verifyCloudDatabaseConnection()
            RetryableAction.CREATE_OR_UPDATE_PROFILE -> confirmCreateOrUpdateUserProfile(
                preferredLanguageCode = lastProfileLanguageCode,
                displayNameOverride = lastProfileDisplayName.takeIf { it.isNotBlank() },
                privatePhoneOverride = lastProfilePhone
            )
            RetryableAction.REGISTER_BUSINESS -> {
                val draft = lastBusinessDraftForRetry ?: current.businessRegistrationDraft
                if (draft != null) {
                    confirmRegisterBusiness(draft, lastProfileLanguageCode)
                }
            }
            RetryableAction.REGISTER_SYNTHETIC_BUSINESS -> registerSyntheticDevelopmentBusiness()
            null -> if (current.authenticatedAccount != null) verifyCloudDatabaseConnection()
        }
    }

    /**
     * Complete commercial Logout invoked from the existing Account screen Logout button or
     * Sync & Devices sign-out:
     * 1. Stops active cloud listeners, OTP timers, and pending sync tasks.
     * 2. Signs out of FirebaseAuth and clears Jetpack Credential Manager session state.
     * 3. Clears pending registration drafts, active user, business, outlet, role, and retry context.
     * 4. Persists [CloudAppSessionMode.AUTH_REQUIRED] so cold restart NEVER reopens a logged-out workspace.
     * 5. Invokes [onWorkspaceReset] to clear in-memory POS cart/navigation history so Android Back
     *    cannot return to the protected workspace.
     */
    fun performFullLogout(onWorkspaceReset: () -> Unit = {}) {
        if (sessionState.value.isLoggingOut) return
        sessionState.value = sessionState.value.copy(isLoggingOut = true)

        viewModelScope.launch {
            val previousUid = lastObservedUid ?: sessionState.value.authenticatedAccount?.uid
            val hadCloudSession = sessionGateStore.hasRecordedAuthenticatedSession() || previousUid != null

            stopAllActiveCloudListeners()
            activeResendToken = null
            authManager.signOut()
            previousUid?.let { businessRegistrationRepository.clearPendingDraftIds(it) }
            sessionGateStore.recordExplicitLogout()

            lastObservedUid = null
            activeSyntheticDraft = null
            lastBusinessDraftForRetry = null
            lastRetryableAction = null

            sessionState.value = MutableCloudSessionState(
                sessionMode = CloudAppSessionMode.AUTH_REQUIRED,
                hasCompletedInitialSessionCheck = true,
                hadPreviousAuthenticatedSessionOnDevice = hadCloudSession,
                authEntryDestination = AuthEntryDestination.WELCOME,
                isLoggingOut = false,
                statusMessage = "You have been signed out safely.",
                lastOperation = "full_logout_completed"
            )
            onWorkspaceReset()
        }
    }

    /**
     * Backward-compatible alias calling [performFullLogout].
     */
    fun signOut() {
        performFullLogout()
    }

    /**
     * Debug-only explicit toggle between Live Development (`pos-development-7fa10`) and isolated
     * Firebase Emulator Suite (`mark_os_debug_emulator`). Completely inert in release builds.
     */
    fun configureDebugEmulator(
        enabled: Boolean,
        host: String = _uiState.value.emulatorSettings.host,
        authPort: Int = _uiState.value.emulatorSettings.authPort,
        firestorePort: Int = _uiState.value.emulatorSettings.firestorePort
    ) {
        if (!BuildConfig.DEBUG) return
        val settings = CloudEmulatorSettings(
            host = host,
            authPort = authPort,
            firestorePort = firestorePort
        )
        val applied = MarkOsCloudFoundation.setDebugEmulatorTarget(context, enabled, settings)
        if (!applied) {
            sessionState.value = sessionState.value.copy(
                statusMessage = "Invalid emulator host or port settings.",
                actionGuidance = "Use host 10.0.2.2 (or LAN IP) with valid ports (Auth 9099, Firestore 8085)."
            )
            return
        }

        stopAllActiveCloudListeners()
        lastObservedUid = null
        activeSyntheticDraft = null
        lastBusinessDraftForRetry = null
        lastRetryableAction = null
        sessionState.value = MutableCloudSessionState(
            sessionMode = sessionState.value.sessionMode,
            hasCompletedInitialSessionCheck = true,
            hadPreviousAuthenticatedSessionOnDevice = sessionGateStore.hasRecordedAuthenticatedSession(),
            statusMessage = if (enabled) {
                "Debug Emulator mode selected (${settings.sanitizedHost}:${settings.firestorePort}). Emulator verification does not represent live cloud connectivity."
            } else {
                "Switched back to Live Development project (pos-development-7fa10)."
            },
            lastOperation = if (enabled) "target_debug_emulator" else "target_live_development"
        )
        rebindAuthStateListener()
    }

    private fun isOnlineOrEmulator(): Boolean {
        val isEmulator = MarkOsCloudFoundation.activeBackendTarget.value.isEmulator
        if (isEmulator) return true
        connectivityMonitor.refreshState()
        return connectivityMonitor.state.value !is CloudConnectivityState.Offline
    }

    private fun handleRepositoryFailure(throwable: Throwable, operationFallback: String) {
        val classified = extractClassifiedError(throwable)
        if (classified.category == CloudFailureCategory.UNAVAILABLE ||
            classified.category == CloudFailureCategory.NETWORK_INTERRUPTED
        ) {
            connectivityMonitor.reportBackendUnavailable(classified.code)
        }

        sessionState.value = sessionState.value.copy(
            isDatabaseOperationInProgress = false,
            isRegisteringBusiness = false,
            isLoadingBusinessContext = false,
            lastError = classified,
            statusMessage = classified.userMessage,
            actionGuidance = classified.actionGuidance,
            lastOperation = classified.operation ?: operationFallback,
            lastPath = classified.sanitizedPath ?: sessionState.value.lastPath,
            // Never retain a stale verified badge when permission denied or auth expired
            hasVerifiedServerOperation = if (
                classified.category == CloudFailureCategory.PERMISSION_DENIED ||
                classified.category == CloudFailureCategory.UNAUTHENTICATED
            ) false else sessionState.value.hasVerifiedServerOperation
        )
    }

    private fun extractClassifiedError(throwable: Throwable): ClassifiedCloudError {
        return (throwable as? CloudOperationFailure)?.classified
            ?: ClassifiedCloudError(
                category = CloudFailureCategory.UNKNOWN,
                code = throwable::class.java.simpleName.ifBlank { "CLOUD_ERROR" },
                userMessage = throwable.message ?: "Cloud operation failed.",
                isPermanent = false
            )
    }

    private fun rebindAuthStateListener() {
        authStateListener?.let { listener ->
            runCatching { observedAuthInstance?.removeAuthStateListener(listener) }
        }
        observedAuthInstance = null
        authStateListener = null

        val auth = authManager.getActiveAuth() ?: return
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val currentUser = firebaseAuth.currentUser
            val newUid = currentUser?.uid
            if (newUid != lastObservedUid) {
                lastObservedUid = newUid
                activeSyntheticDraft = null
                lastBusinessDraftForRetry = null
                lastRetryableAction = null
                if (currentUser == null) {
                    val preservedMode = if (sessionState.value.sessionMode == CloudAppSessionMode.LOCAL_ONLY) {
                        CloudAppSessionMode.LOCAL_ONLY
                    } else {
                        CloudAppSessionMode.AUTH_REQUIRED
                    }
                    sessionState.value = MutableCloudSessionState(
                        sessionMode = preservedMode,
                        hasCompletedInitialSessionCheck = true,
                        hadPreviousAuthenticatedSessionOnDevice = sessionGateStore.hasRecordedAuthenticatedSession()
                    )
                } else {
                    val account = currentUser.toAuthenticatedAccount()
                    sessionGateStore.recordAuthenticatedSession(account.uid)
                    sessionState.value = MutableCloudSessionState(
                        sessionMode = CloudAppSessionMode.AUTHENTICATED,
                        hasCompletedInitialSessionCheck = true,
                        hadPreviousAuthenticatedSessionOnDevice = true,
                        postAuthSetupDismissed = true,
                        authenticatedAccount = account,
                        statusMessage = "Cloud session restored. Checking your cloud account...",
                        actionGuidance = "Local store records remain private on this device and are not uploaded automatically.",
                        lastOperation = "auth_session_restored"
                    )
                    if (isOnlineOrEmulator()) {
                        verifyCloudDatabaseConnection()
                    }
                }
            }
        }
        observedAuthInstance = auth
        authStateListener = listener
        runCatching { auth.addAuthStateListener(listener) }
    }

    override fun onCleared() {
        stopAllActiveCloudListeners()
        authStateListener?.let { listener ->
            runCatching { observedAuthInstance?.removeAuthStateListener(listener) }
        }
        observedAuthInstance = null
        authStateListener = null
        super.onCleared()
    }

    companion object {
        const val OTP_RESEND_COOLDOWN_SECONDS = 60

        /**
         * Pure deterministic startup session-mode resolver:
         * - If FirebaseAuth has an active currentUser -> [CloudAppSessionMode.AUTHENTICATED]
         * - Else if persisted mode is [CloudAppSessionMode.LOCAL_ONLY] -> [CloudAppSessionMode.LOCAL_ONLY]
         * - Else (including after Logout or expired session) -> [CloudAppSessionMode.AUTH_REQUIRED]
         */
        fun resolveInitialSessionMode(
            persistedMode: CloudAppSessionMode,
            currentFirebaseAccount: AuthenticatedCloudAccount?
        ): CloudAppSessionMode {
            return when {
                currentFirebaseAccount != null -> CloudAppSessionMode.AUTHENTICATED
                persistedMode == CloudAppSessionMode.LOCAL_ONLY -> CloudAppSessionMode.LOCAL_ONLY
                else -> CloudAppSessionMode.AUTH_REQUIRED
            }
        }

        /**
         * Pure deterministic active-business resolver for returning authenticated users:
         * 1. Restores [savedActiveBusinessId] if it is still an `ACTIVE` membership.
         * 2. Auto-selects the single `ACTIVE` membership when the user belongs to exactly one business.
         * 3. Returns `null` when 0 businesses exist (prompt registration) or >1 businesses exist with
         *    no valid saved selection (prompt explicit user choice — never guess by name/phone).
         */
        fun resolveInitialActiveBusinessId(
            savedActiveBusinessId: String?,
            memberships: List<CloudUserBusinessMembershipIndex>
        ): String? {
            val active = memberships.filter { it.status == CloudMembershipStatus.ACTIVE.name }
            if (active.isEmpty()) return null
            if (!savedActiveBusinessId.isNullOrBlank() &&
                active.any { it.businessId == savedActiveBusinessId }
            ) {
                return savedActiveBusinessId
            }
            return if (active.size == 1) active.first().businessId else null
        }

        /**
         * Resolves the active outlet within a business from server-fetched authorized outlets.
         */
        fun resolveInitialActiveOutletId(
            preferredOutletId: String?,
            outlets: List<CloudOutlet>
        ): String? {
            val activeOutlets = outlets.filter { it.status == CloudOutletStatus.ACTIVE.name }
            val candidates = activeOutlets.ifEmpty { outlets }
            if (candidates.isEmpty()) return null
            if (!preferredOutletId.isNullOrBlank() &&
                candidates.any { it.outletId == preferredOutletId }
            ) {
                return preferredOutletId
            }
            return candidates.first().outletId
        }

        fun provideFactory(appContext: Context): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(CloudConnectionViewModel::class.java)) {
                        return CloudConnectionViewModel(appContext.applicationContext) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
                }
            }
    }
}

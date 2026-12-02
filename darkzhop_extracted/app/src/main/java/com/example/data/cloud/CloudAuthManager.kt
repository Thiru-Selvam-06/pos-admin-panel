package com.example.data.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

sealed interface CloudAuthActionResult {
    data class Success(val account: AuthenticatedCloudAccount) : CloudAuthActionResult
    data object Cancelled : CloudAuthActionResult
    data class Failure(val error: ClassifiedCloudError) : CloudAuthActionResult
}

/**
 * Pure, deterministic Indian (`+91`) and E.164 mobile phone normalization and validation utility.
 * Never hardcodes test phone numbers or verification codes.
 */
object PhoneNumberNormalizer {
    private val INDIAN_MOBILE_TEN_DIGIT_REGEX = Regex("^[6-9][0-9]{9}$")
    private val GENERIC_E164_REGEX = Regex("^\\+[1-9][0-9]{7,14}$")

    /**
     * Normalizes user-entered Indian mobile input into canonical E.164 format (`+91XXXXXXXXXX`),
     * or validates an explicit E.164 number prefixed with `+`.
     * Returns `null` when the input is not a valid phone number.
     */
    fun normalizeToE164(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null

        val stripped = trimmed.replace(Regex("[\\s\\-().]"), "")
        if (stripped.startsWith("+")) {
            return if (stripped.startsWith("+91")) {
                val localTen = stripped.removePrefix("+91")
                if (INDIAN_MOBILE_TEN_DIGIT_REGEX.matches(localTen)) "+91$localTen" else null
            } else {
                if (GENERIC_E164_REGEX.matches(stripped)) stripped else null
            }
        }

        val digitsOnly = stripped.filter(Char::isDigit)
        return when {
            digitsOnly.length == 10 && INDIAN_MOBILE_TEN_DIGIT_REGEX.matches(digitsOnly) -> "+91$digitsOnly"
            digitsOnly.length == 11 && digitsOnly.startsWith("0") &&
                INDIAN_MOBILE_TEN_DIGIT_REGEX.matches(digitsOnly.drop(1)) -> "+91${digitsOnly.drop(1)}"
            digitsOnly.length == 12 && digitsOnly.startsWith("91") &&
                INDIAN_MOBILE_TEN_DIGIT_REGEX.matches(digitsOnly.drop(2)) -> "+91${digitsOnly.drop(2)}"
            else -> null
        }
    }

    /**
     * Returns a customer-friendly validation error message for Indian mobile input, or `null` if valid.
     */
    fun validateIndianMobileInput(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return "Enter your 10-digit mobile number."
        val normalized = normalizeToE164(trimmed)
        if (normalized != null) return null

        val digitsOnly = trimmed.filter(Char::isDigit)
        return when {
            digitsOnly.length < 10 -> "Mobile number must be 10 digits."
            digitsOnly.length == 10 && digitsOnly.firstOrNull() !in '6'..'9' ->
                "Enter a valid Indian mobile number starting with 6, 7, 8, or 9."
            else -> "Please enter a valid 10-digit Indian mobile number."
        }
    }

    /**
     * Formats canonical E.164 phone for clean customer display (e.g. `+91 98765 43210`).
     */
    fun formatForDisplay(e164Phone: String): String {
        val cleaned = e164Phone.trim()
        if (cleaned.startsWith("+91") && cleaned.length == 13) {
            val local = cleaned.substring(3)
            return "+91 ${local.substring(0, 5)} ${local.substring(5)}"
        }
        return cleaned
    }

    /**
     * Sanitizes pasted or typed OTP code to strictly digits, max 6 characters.
     */
    fun sanitizeOtpInput(raw: String): String = raw.filter(Char::isDigit).take(6)
}

/**
 * Persistent device-level session gate store ensuring:
 * 1. Explicit Logout writes [CloudAppSessionMode.AUTH_REQUIRED], so cold restarts NEVER reopen
 *    a logged-out workspace.
 * 2. Authenticated sessions persist [CloudAppSessionMode.AUTHENTICATED] and restore smoothly on
 *    cold start when FirebaseAuth retains a valid currentUser.
 * 3. Explicit Local-Only selection persists [CloudAppSessionMode.LOCAL_ONLY], while recording
 *    whether an authenticated cloud session previously ran on this device so Local-Only mode
 *    can remain strictly isolated from authenticated cloud business records.
 */
class CloudSessionGateStore(appContext: Context) {
    private val prefs = appContext.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun readSessionMode(): CloudAppSessionMode {
        val raw = prefs.getString(KEY_SESSION_MODE, null)
        return CloudAppSessionMode.entries.firstOrNull { it.name == raw }
            ?: CloudAppSessionMode.AUTH_REQUIRED
    }

    fun writeSessionMode(mode: CloudAppSessionMode) {
        prefs.edit().putString(KEY_SESSION_MODE, mode.name).apply()
    }

    fun hasRecordedAuthenticatedSession(): Boolean =
        prefs.getBoolean(KEY_HAD_AUTHENTICATED_SESSION, false)

    fun recordAuthenticatedSession(uid: String) {
        prefs.edit()
            .putString(KEY_SESSION_MODE, CloudAppSessionMode.AUTHENTICATED.name)
            .putBoolean(KEY_HAD_AUTHENTICATED_SESSION, true)
            .putString(KEY_LAST_AUTHENTICATED_UID, uid)
            .apply()
    }

    fun recordExplicitLogout() {
        prefs.edit()
            .putString(KEY_SESSION_MODE, CloudAppSessionMode.AUTH_REQUIRED.name)
            .remove(KEY_LAST_ACTIVE_BUSINESS_ID)
            .remove(KEY_LAST_ACTIVE_OUTLET_ID)
            .apply()
    }

    fun readLastActiveBusinessId(): String? =
        prefs.getString(KEY_LAST_ACTIVE_BUSINESS_ID, null)?.takeIf { it.isNotBlank() }

    fun writeLastActiveWorkspace(businessId: String?, outletId: String?) {
        prefs.edit().apply {
            if (businessId.isNullOrBlank()) remove(KEY_LAST_ACTIVE_BUSINESS_ID)
            else putString(KEY_LAST_ACTIVE_BUSINESS_ID, businessId)
            if (outletId.isNullOrBlank()) remove(KEY_LAST_ACTIVE_OUTLET_ID)
            else putString(KEY_LAST_ACTIVE_OUTLET_ID, outletId)
        }.apply()
    }

    companion object {
        private const val PREFS_NAME = "mark_os_session_gate_prefs"
        private const val KEY_SESSION_MODE = "session_mode"
        private const val KEY_HAD_AUTHENTICATED_SESSION = "had_authenticated_session"
        private const val KEY_LAST_AUTHENTICATED_UID = "last_authenticated_uid"
        private const val KEY_LAST_ACTIVE_BUSINESS_ID = "last_active_business_id"
        private const val KEY_LAST_ACTIVE_OUTLET_ID = "last_active_outlet_id"
    }
}

/**
 * Native Android authentication coordinator supporting:
 * - Genuine Firebase Phone Authentication (`PhoneAuthProvider`) with E.164 normalization and
 *   Firebase Console test phone number compatibility (zero hardcoded numbers or codes).
 * - Native Google Sign-In via Jetpack Credential Manager (`GetSignInWithGoogleOption`).
 * - Verified credential linking (`linkWithCredential`) without merging unverified contacts.
 * - Reliable teardown sign-out clearing Credential Manager + FirebaseAuth.
 *
 * Security invariants:
 * - Resolves OAuth Web Client ID exclusively from `CloudWebClientIdProvider`.
 * - Uses real Firebase UID as the authoritative cloud identity; never fabricates profiles.
 * - Never calls `signInAnonymously()` or client-side PIN verification.
 */
class CloudAuthManager(
    private val appContext: Context,
    private val authProvider: () -> FirebaseAuth? = {
        MarkOsCloudFoundation.getActiveAuthOrNull(appContext)
    },
    private val webClientIdProvider: () -> String? = {
        CloudWebClientIdProvider.resolveDefaultWebClientId(appContext)
    }
) {
    private val credentialManager: CredentialManager by lazy {
        CredentialManager.create(appContext)
    }

    fun getCurrentAccount(): AuthenticatedCloudAccount? {
        val user = authProvider()?.currentUser ?: return null
        return user.toAuthenticatedAccount()
    }

    fun getActiveAuth(): FirebaseAuth? = authProvider()

    /**
     * Initiates genuine Firebase Phone Authentication (`PhoneAuthProvider.verifyPhoneNumber`)
     * for [e164Phone]. Supports Firebase Console configured test numbers & 6-digit codes with
     * zero SMS cost as well as production SMS delivery.
     */
    fun startPhoneNumberVerification(
        activityContext: Context,
        e164Phone: String,
        forceResendingToken: PhoneAuthProvider.ForceResendingToken? = null,
        onCodeSent: (verificationId: String, resendToken: PhoneAuthProvider.ForceResendingToken) -> Unit,
        onAutoVerifiedCredential: (PhoneAuthCredential) -> Unit,
        onFailed: (ClassifiedCloudError) -> Unit
    ) {
        val auth = authProvider()
        if (auth == null) {
            onFailed(
                ClassifiedCloudError(
                    category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                    code = "FIREBASE_AUTH_UNAVAILABLE",
                    userMessage = "Authentication service is not configured for this build.",
                    actionGuidance = "You can continue in local-only mode.",
                    isPermanent = true,
                    operation = "phone_verify_start"
                )
            )
            return
        }

        val normalized = PhoneNumberNormalizer.normalizeToE164(e164Phone)
        if (normalized == null) {
            onFailed(
                ClassifiedCloudError(
                    category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                    code = "INVALID_PHONE_NUMBER",
                    userMessage = PhoneNumberNormalizer.validateIndianMobileInput(e164Phone)
                        ?: "Enter a valid 10-digit Indian mobile number.",
                    isPermanent = false,
                    operation = "phone_verify_start"
                )
            )
            return
        }

        val activity = activityContext.findActivityOrNull()
        if (activity == null) {
            onFailed(
                ClassifiedCloudError(
                    category = CloudFailureCategory.UNKNOWN,
                    code = "ACTIVITY_CONTEXT_REQUIRED",
                    userMessage = "Unable to start mobile verification from this screen.",
                    actionGuidance = "Please try again.",
                    isPermanent = false,
                    operation = "phone_verify_start"
                )
            )
            return
        }

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                onAutoVerifiedCredential(credential)
            }

            override fun onVerificationFailed(e: FirebaseException) {
                runCatching { Log.w(TAG, "Phone verification failed: ${e.message}", e) }
                onFailed(CloudFirestoreErrorClassifier.classifyPhoneAuthException(e, operation = "phone_verify_start"))
            }

            override fun onCodeSent(
                verificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                onCodeSent(verificationId, token)
            }
        }

        try {
            val optionsBuilder = PhoneAuthOptions.newBuilder(auth)
                .setPhoneNumber(normalized)
                .setTimeout(60L, TimeUnit.SECONDS)
                .setActivity(activity)
                .setCallbacks(callbacks)
            if (forceResendingToken != null) {
                optionsBuilder.setForceResendingToken(forceResendingToken)
            }
            PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
        } catch (e: Exception) {
            runCatching { Log.e(TAG, "PhoneAuthProvider.verifyPhoneNumber threw", e) }
            onFailed(CloudFirestoreErrorClassifier.classifyPhoneAuthException(e, operation = "phone_verify_start"))
        }
    }

    /**
     * Completes Firebase Phone Authentication using the server-issued [verificationId] and
     * user-entered 6-digit [smsCode].
     */
    suspend fun signInWithPhoneOtp(
        verificationId: String,
        smsCode: String
    ): CloudAuthActionResult {
        val cleanCode = PhoneNumberNormalizer.sanitizeOtpInput(smsCode)
        if (cleanCode.length != 6) {
            return CloudAuthActionResult.Failure(
                ClassifiedCloudError(
                    category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                    code = "INVALID_OTP_LENGTH",
                    userMessage = "Enter the complete 6-digit verification code.",
                    isPermanent = false,
                    operation = "phone_verify_otp"
                )
            )
        }
        val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
        return signInWithPhoneCredential(credential)
    }

    suspend fun signInWithPhoneCredential(credential: PhoneAuthCredential): CloudAuthActionResult {
        val auth = authProvider()
            ?: return CloudAuthActionResult.Failure(
                ClassifiedCloudError(
                    category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                    code = "FIREBASE_AUTH_UNAVAILABLE",
                    userMessage = "Authentication service is not available on this build.",
                    isPermanent = true,
                    operation = "phone_sign_in_credential"
                )
            )
        return try {
            val authResult = auth.signInWithCredential(credential).await()
            val signedInUser = authResult.user
                ?: auth.currentUser
                ?: return CloudAuthActionResult.Failure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.UNAUTHENTICATED,
                        code = "FIREBASE_USER_NULL",
                        userMessage = "Verification completed, but your account session could not be opened. Please retry.",
                        isPermanent = false,
                        operation = "phone_sign_in_credential"
                    )
                )
            CloudAuthActionResult.Success(signedInUser.toAuthenticatedAccount())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Phone sign-in with credential failed", e) }
            CloudAuthActionResult.Failure(
                CloudFirestoreErrorClassifier.classifyPhoneAuthException(e, operation = "phone_sign_in_credential")
            )
        }
    }

    /**
     * Verified credential linking: links a verified Phone OTP credential onto an already signed-in
     * Firebase user (e.g. Google user adding verified mobile identity). Never merges accounts on
     * unverified phone/email matches.
     */
    suspend fun linkPhoneCredentialToCurrentUser(credential: PhoneAuthCredential): CloudAuthActionResult {
        val currentUser = authProvider()?.currentUser
            ?: return CloudAuthActionResult.Failure(
                ClassifiedCloudError(
                    category = CloudFailureCategory.UNAUTHENTICATED,
                    code = "UNAUTHENTICATED",
                    userMessage = "Sign in first before linking a verified mobile number.",
                    isPermanent = true,
                    operation = "link_phone_credential"
                )
            )
        return try {
            val linkResult = currentUser.linkWithCredential(credential).await()
            val updatedUser = linkResult.user ?: currentUser
            CloudAuthActionResult.Success(updatedUser.toAuthenticatedAccount())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { Log.w(TAG, "Phone credential linking failed", e) }
            CloudAuthActionResult.Failure(
                CloudFirestoreErrorClassifier.classifyPhoneAuthException(e, operation = "link_phone_credential")
            )
        }
    }

    /**
     * Launches interactive native Google Sign-In via Jetpack Credential Manager and exchanges the
     * resulting Google ID token with Firebase Authentication (or links it when [linkToCurrentUser] is true).
     */
    suspend fun signInWithGoogle(
        activityContext: Context,
        linkToCurrentUser: Boolean = false
    ): CloudAuthActionResult {
        val auth = authProvider()
            ?: return CloudAuthActionResult.Failure(
                ClassifiedCloudError(
                    category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                    code = "FIREBASE_AUTH_UNAVAILABLE",
                    userMessage = "Sign-in service is not configured for this build.",
                    actionGuidance = "Continue in local-only mode or verify app configuration.",
                    isPermanent = true,
                    operation = "google_sign_in"
                )
            )

        val webClientId = webClientIdProvider()
        if (webClientId.isNullOrBlank()) {
            return CloudAuthActionResult.Failure(
                ClassifiedCloudError(
                    category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                    code = "MISSING_DEFAULT_WEB_CLIENT_ID",
                    userMessage = "Google Sign-In is not configured for this build.",
                    actionGuidance = "Sign in with your mobile number instead.",
                    isPermanent = true,
                    operation = "google_sign_in"
                )
            )
        }

        val activity = activityContext.findActivityOrNull()
            ?: return CloudAuthActionResult.Failure(
                ClassifiedCloudError(
                    category = CloudFailureCategory.UNKNOWN,
                    code = "ACTIVITY_CONTEXT_REQUIRED",
                    userMessage = "Unable to present Google account selector from this screen.",
                    actionGuidance = "Please try again.",
                    isPermanent = false,
                    operation = "google_sign_in"
                )
            )

        // Single credential option per GetCredentialRequest for Android API 36 bottom-sheet reliability
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )
            val credential = response.credential
            if (credential !is CustomCredential ||
                credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                return CloudAuthActionResult.Failure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                        code = "UNEXPECTED_CREDENTIAL_TYPE",
                        userMessage = "Google Sign-In returned an unsupported credential type.",
                        actionGuidance = "Retry Google Sign-In or update Google Play Services.",
                        isPermanent = false,
                        operation = "google_sign_in"
                    )
                )
            }

            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val idToken = googleIdTokenCredential.idToken
            if (idToken.isBlank()) {
                return CloudAuthActionResult.Failure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                        code = "EMPTY_GOOGLE_ID_TOKEN",
                        userMessage = "Google Sign-In did not return a valid verification token.",
                        actionGuidance = "Try again or sign in with your mobile number.",
                        isPermanent = true,
                        operation = "google_sign_in"
                    )
                )
            }

            val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = if (linkToCurrentUser && auth.currentUser != null) {
                auth.currentUser!!.linkWithCredential(firebaseCredential).await()
            } else {
                auth.signInWithCredential(firebaseCredential).await()
            }
            val signedInUser = authResult.user
                ?: auth.currentUser
                ?: return CloudAuthActionResult.Failure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.UNAUTHENTICATED,
                        code = "FIREBASE_USER_NULL",
                        userMessage = "Could not open your account session. Please retry.",
                        actionGuidance = "Tap Continue with Google again.",
                        isPermanent = false,
                        operation = "google_sign_in"
                    )
                )

            CloudAuthActionResult.Success(signedInUser.toAuthenticatedAccount())
        } catch (e: GetCredentialCancellationException) {
            runCatching {
                Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            }
            CloudAuthActionResult.Cancelled
        } catch (e: NoCredentialException) {
            runCatching {
                Log.w(TAG, "No Google credentials available: ${e.message}", e)
            }
            CloudAuthActionResult.Failure(
                ClassifiedCloudError(
                    category = CloudFailureCategory.NO_ACCOUNT_AVAILABLE,
                    code = "NO_GOOGLE_ACCOUNT",
                    userMessage = "No Google account was found for sign-in on this device.",
                    actionGuidance = "Sign into a Google account in device Settings, or use your mobile number.",
                    isPermanent = false,
                    operation = "google_sign_in"
                )
            )
        } catch (e: GoogleIdTokenParsingException) {
            runCatching { Log.e(TAG, "Invalid Google ID token response", e) }
            CloudAuthActionResult.Failure(
                ClassifiedCloudError(
                    category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                    code = "GOOGLE_ID_TOKEN_PARSE_ERROR",
                    userMessage = "Google Sign-In response could not be verified.",
                    actionGuidance = "Try again or sign in with your mobile number.",
                    isPermanent = true,
                    operation = "google_sign_in"
                )
            )
        } catch (e: GetCredentialException) {
            runCatching { Log.e(TAG, "Credential Manager sign-in failed: ${e.type}", e) }
            CloudAuthActionResult.Failure(
                CloudFirestoreErrorClassifier.classifyAuthException(e, operation = "credential_manager_google_sign_in")
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { Log.e(TAG, "Firebase Google credential exchange failed", e) }
            CloudAuthActionResult.Failure(
                CloudFirestoreErrorClassifier.classifyAuthException(e, operation = "firebase_sign_in_with_credential")
            )
        }
    }

    /**
     * Explicit cloud sign-out wrapped in [NonCancellable] so UI unmount never interrupts teardown.
     * Clears Credential Manager state and signs out FirebaseAuth while preserving local data safely.
     */
    suspend fun signOut() {
        withContext(NonCancellable) {
            try {
                withTimeoutOrNull(1_000L) {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
            } catch (e: Exception) {
                runCatching { Log.w(TAG, "Credential state clear skipped: ${e.message}") }
            } finally {
                runCatching { authProvider()?.signOut() }
            }
        }
    }

    companion object {
        private const val TAG = "MarkOsCloudAuth"

        fun FirebaseUser.toAuthenticatedAccount(): AuthenticatedCloudAccount {
            val providers = providerData
                .mapNotNull { it.providerId?.takeIf { id -> id.isNotBlank() } }
                .distinct()
            val resolvedPhone = phoneNumber?.trim()?.takeIf { it.isNotEmpty() }
                ?: providerData.firstNotNullOfOrNull { it.phoneNumber?.trim()?.takeIf(String::isNotEmpty) }
            return AuthenticatedCloudAccount(
                uid = uid,
                displayName = displayName?.trim()?.takeIf { it.isNotEmpty() },
                email = email?.trim()?.takeIf { it.isNotEmpty() },
                isEmailVerified = isEmailVerified,
                providerIds = providers,
                phoneNumber = resolvedPhone
            )
        }

        fun Context.findActivityOrNull(): Activity? {
            var current: Context? = this
            while (current is ContextWrapper) {
                if (current is Activity) return current
                current = current.baseContext
            }
            return current as? Activity
        }
    }
}

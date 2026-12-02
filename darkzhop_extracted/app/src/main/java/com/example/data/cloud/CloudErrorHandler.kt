package com.example.data.cloud

import android.util.Log
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

enum class CloudFailureCategory {
    PERMISSION_DENIED,
    UNAUTHENTICATED,
    UNAVAILABLE,
    NETWORK_INTERRUPTED,
    CONFIGURATION_MISMATCH,
    INVALID_DOCUMENT_DATA,
    DOCUMENT_CONFLICT,
    ATOMIC_REGISTRATION_FAILED,
    USER_CANCELLED,
    NO_ACCOUNT_AVAILABLE,
    UNKNOWN
}

/**
 * Merchant-friendly error representation paired with sanitized non-sensitive debug codes.
 * Never embeds Firebase tokens, OAuth credentials, or personal contact data.
 */
data class ClassifiedCloudError(
    val category: CloudFailureCategory,
    val code: String,
    val userMessage: String,
    val actionGuidance: String? = null,
    val isPermanent: Boolean = false,
    val operation: String? = null,
    val sanitizedPath: String? = null
)

/**
 * Standardized structured error logger for all Firestore operations.
 * Safe to invoke even when Firebase is not yet initialized (offline/unconfigured state).
 */
fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching {
        val defaultApp = com.google.firebase.FirebaseApp.getInstance()
        FirebaseAuth.getInstance(defaultApp).currentUser
    }.getOrNull()

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    runCatching { Log.e("FirestoreError", "Firestore Error: $jsonString") }
    return jsonString
}

/**
 * Pure classifier converting Firebase Auth, Credential Manager, and Cloud Firestore exceptions
 * into accurate, concise merchant-facing messages and safe diagnostic codes.
 */
object CloudFirestoreErrorClassifier {

    fun classifyFirestoreError(
        exception: Throwable,
        operationType: OperationType,
        path: String?,
        isAtomicBusinessBatch: Boolean = false
    ): ClassifiedCloudError {
        val causes = generateSequence(exception) { it.cause }.toList()
        val firestoreEx = causes.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        val authEx = causes.filterIsInstance<FirebaseAuthException>().firstOrNull()
        val networkEx = causes.filterIsInstance<FirebaseNetworkException>().firstOrNull()
        val sanitized = sanitizePathForDiagnostics(path)

        if (firestoreEx != null) {
            return classifyFirestoreCode(
                code = firestoreEx.code,
                operationType = operationType,
                sanitizedPath = sanitized,
                isAtomicBusinessBatch = isAtomicBusinessBatch
            )
        }

        if (authEx != null) {
            return classifyAuthException(authEx, operationType.value, sanitized)
        }

        if (networkEx != null) {
            return ClassifiedCloudError(
                category = CloudFailureCategory.NETWORK_INTERRUPTED,
                code = "NETWORK_INTERRUPTED",
                userMessage = "Network connection was interrupted while reaching Mark OS Cloud.",
                actionGuidance = "Local POS billing continues offline. Retry when internet connectivity stabilizes.",
                isPermanent = false,
                operation = operationType.value,
                sanitizedPath = sanitized
            )
        }

        if (exception is IllegalArgumentException) {
            return ClassifiedCloudError(
                category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                code = "INVALID_DOCUMENT_DATA",
                userMessage = exception.message?.take(160)
                    ?: "Cloud document fields did not match the approved schema.",
                actionGuidance = "Check profile or business field lengths and try again.",
                isPermanent = true,
                operation = operationType.value,
                sanitizedPath = sanitized
            )
        }

        if (exception is IllegalStateException &&
            exception.message?.contains("signed in", ignoreCase = true) == true
        ) {
            return ClassifiedCloudError(
                category = CloudFailureCategory.UNAUTHENTICATED,
                code = "UNAUTHENTICATED",
                userMessage = "Sign in with Google before accessing cloud database records.",
                actionGuidance = "Use Continue with Google to authorize this session.",
                isPermanent = true,
                operation = operationType.value,
                sanitizedPath = sanitized
            )
        }

        return ClassifiedCloudError(
            category = if (isAtomicBusinessBatch) {
                CloudFailureCategory.ATOMIC_REGISTRATION_FAILED
            } else {
                CloudFailureCategory.UNKNOWN
            },
            code = exception::class.java.simpleName.ifBlank { "CLOUD_ERROR" },
            userMessage = if (isAtomicBusinessBatch) {
                "Atomic business registration could not be completed. No partial business records were saved."
            } else {
                "Cloud operation did not complete. Local POS data remains unaffected."
            },
            actionGuidance = "Retry when online or verify Firebase project configuration.",
            isPermanent = false,
            operation = operationType.value,
            sanitizedPath = sanitized
        )
    }

    fun classifyFirestoreCode(
        code: FirebaseFirestoreException.Code,
        operationType: OperationType,
        sanitizedPath: String?,
        isAtomicBusinessBatch: Boolean = false
    ): ClassifiedCloudError {
        return when (code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED -> ClassifiedCloudError(
                category = CloudFailureCategory.PERMISSION_DENIED,
                code = "PERMISSION_DENIED",
                userMessage = if (isAtomicBusinessBatch) {
                    "Cloud database denied atomic business registration. No partial documents were created."
                } else {
                    "Cloud database access was denied by Firestore security rules."
                },
                actionGuidance = "Publish the prepared Phase 1C firestore.rules to pos-development-7fa10, then verify again. Automatic retries are paused.",
                isPermanent = true,
                operation = operationType.value,
                sanitizedPath = sanitizedPath
            )

            FirebaseFirestoreException.Code.UNAUTHENTICATED -> ClassifiedCloudError(
                category = CloudFailureCategory.UNAUTHENTICATED,
                code = "UNAUTHENTICATED",
                userMessage = "Your cloud authentication session expired or is no longer valid.",
                actionGuidance = "Sign in again with Google to refresh your Firebase session.",
                isPermanent = true,
                operation = operationType.value,
                sanitizedPath = sanitizedPath
            )

            FirebaseFirestoreException.Code.UNAVAILABLE,
            FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> ClassifiedCloudError(
                category = CloudFailureCategory.UNAVAILABLE,
                code = code.name,
                userMessage = "Cloud database is currently unreachable or offline.",
                actionGuidance = "Local POS operations continue normally. Retry when internet access is available.",
                isPermanent = false,
                operation = operationType.value,
                sanitizedPath = sanitizedPath
            )

            FirebaseFirestoreException.Code.INVALID_ARGUMENT,
            FirebaseFirestoreException.Code.OUT_OF_RANGE -> ClassifiedCloudError(
                category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                code = code.name,
                userMessage = "The cloud request contained invalid document data.",
                actionGuidance = "Verify field formatting against the Phase 1C schema before retrying.",
                isPermanent = true,
                operation = operationType.value,
                sanitizedPath = sanitizedPath
            )

            FirebaseFirestoreException.Code.ALREADY_EXISTS,
            FirebaseFirestoreException.Code.ABORTED,
            FirebaseFirestoreException.Code.FAILED_PRECONDITION -> ClassifiedCloudError(
                category = CloudFailureCategory.DOCUMENT_CONFLICT,
                code = code.name,
                userMessage = if (isAtomicBusinessBatch) {
                    "Business registration conflicted with an existing record. No partial business data was written."
                } else {
                    "A conflicting document or missing index prevented this operation."
                },
                actionGuidance = "Refresh server status or deploy firestore.indexes.json if an index is required.",
                isPermanent = true,
                operation = operationType.value,
                sanitizedPath = sanitizedPath
            )

            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED -> ClassifiedCloudError(
                category = CloudFailureCategory.UNAVAILABLE,
                code = "RESOURCE_EXHAUSTED",
                userMessage = "Cloud database daily free-tier quota has been reached.",
                actionGuidance = "Local POS remains fully available. Retry after quota resets.",
                isPermanent = true,
                operation = operationType.value,
                sanitizedPath = sanitizedPath
            )

            else -> ClassifiedCloudError(
                category = if (isAtomicBusinessBatch) {
                    CloudFailureCategory.ATOMIC_REGISTRATION_FAILED
                } else {
                    CloudFailureCategory.UNKNOWN
                },
                code = code.name,
                userMessage = "Cloud database returned ${code.name}. Local POS data is safe.",
                actionGuidance = "Retry after checking connectivity and project configuration.",
                isPermanent = false,
                operation = operationType.value,
                sanitizedPath = sanitizedPath
            )
        }
    }

    fun classifyAuthException(
        exception: Throwable,
        operation: String = "google_sign_in",
        sanitizedPath: String? = null
    ): ClassifiedCloudError {
        val rawMessage = exception.message.orEmpty()
        val authCode = (exception as? FirebaseAuthException)?.errorCode.orEmpty()

        return when {
            exception is FirebaseNetworkException -> ClassifiedCloudError(
                category = CloudFailureCategory.NETWORK_INTERRUPTED,
                code = "AUTH_NETWORK_ERROR",
                userMessage = "Unable to reach Google Sign-In or Firebase Authentication.",
                actionGuidance = "Check your internet connection and retry. Local POS remains available.",
                isPermanent = false,
                operation = operation,
                sanitizedPath = sanitizedPath
            )

            authCode == "ERROR_OPERATION_NOT_ALLOWED" ||
                rawMessage.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) -> ClassifiedCloudError(
                category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                code = "GOOGLE_PROVIDER_DISABLED",
                userMessage = "Google Sign-In provider is not enabled in Firebase Authentication.",
                actionGuidance = "Open Firebase Console -> Authentication -> Sign-in method for pos-development-7fa10 and enable Google.",
                isPermanent = true,
                operation = operation,
                sanitizedPath = sanitizedPath
            )

            exception is FirebaseAuthInvalidUserException ||
                authCode in setOf("ERROR_USER_DISABLED", "ERROR_USER_TOKEN_EXPIRED", "ERROR_INVALID_USER_TOKEN") -> ClassifiedCloudError(
                category = CloudFailureCategory.UNAUTHENTICATED,
                code = authCode.ifBlank { "AUTH_SESSION_EXPIRED" },
                userMessage = "Your cloud sign-in session expired or the account was disabled.",
                actionGuidance = "Sign in again with Google to establish a fresh cloud session.",
                isPermanent = true,
                operation = operation,
                sanitizedPath = sanitizedPath
            )

            exception is FirebaseAuthInvalidCredentialsException ||
                rawMessage.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                rawMessage.contains("default_web_client_id", ignoreCase = true) ||
                rawMessage.contains("10:", ignoreCase = true) ||
                rawMessage.contains("28444", ignoreCase = true) -> ClassifiedCloudError(
                category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                code = authCode.ifBlank { "OAUTH_CONFIGURATION_ERROR" },
                userMessage = "Google Sign-In OAuth configuration mismatch detected.",
                actionGuidance = "Verify the debug SHA-1/SHA-256 fingerprints and Web Client ID in Firebase Console for pos-development-7fa10.",
                isPermanent = true,
                operation = operation,
                sanitizedPath = sanitizedPath
            )

            else -> ClassifiedCloudError(
                category = CloudFailureCategory.UNKNOWN,
                code = authCode.ifBlank { exception::class.java.simpleName.ifBlank { "AUTH_ERROR" } },
                userMessage = "Google Sign-In could not be completed.",
                actionGuidance = "Ensure Google Play Services is available and a Google account is signed in on this device, then retry.",
                isPermanent = false,
                operation = operation,
                sanitizedPath = sanitizedPath
            )
        }
    }

    /**
     * Classifies Firebase Phone Authentication (`PhoneAuthProvider`) failures into clear,
     * customer-friendly messages without exposing raw SDK internals or Firebase jargon.
     */
    fun classifyPhoneAuthException(
        exception: Throwable,
        operation: String = "phone_auth"
    ): ClassifiedCloudError {
        val rawMessage = exception.message.orEmpty()
        val authCode = (exception as? FirebaseAuthException)?.errorCode.orEmpty()

        return when {
            exception is FirebaseNetworkException ||
                rawMessage.contains("network", ignoreCase = true) -> ClassifiedCloudError(
                category = CloudFailureCategory.NETWORK_INTERRUPTED,
                code = "PHONE_AUTH_NETWORK_ERROR",
                userMessage = "Could not connect to verify your mobile number. Check your internet connection and try again.",
                actionGuidance = "You can retry once online or continue in local-only mode.",
                isPermanent = false,
                operation = operation
            )

            authCode == "ERROR_INVALID_PHONE_NUMBER" ||
                rawMessage.contains("INVALID_PHONE_NUMBER", ignoreCase = true) -> ClassifiedCloudError(
                category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                code = "INVALID_PHONE_NUMBER",
                userMessage = "Please enter a valid 10-digit Indian mobile number.",
                actionGuidance = "Check the number and try again.",
                isPermanent = false,
                operation = operation
            )

            authCode == "ERROR_INVALID_VERIFICATION_CODE" ||
                rawMessage.contains("INVALID_VERIFICATION_CODE", ignoreCase = true) -> ClassifiedCloudError(
                category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                code = "INVALID_VERIFICATION_CODE",
                userMessage = "That 6-digit verification code is incorrect. Please check and try again.",
                actionGuidance = "Re-enter the 6-digit code or tap Resend Code.",
                isPermanent = false,
                operation = operation
            )

            authCode == "ERROR_SESSION_EXPIRED" ||
                rawMessage.contains("SESSION_EXPIRED", ignoreCase = true) -> ClassifiedCloudError(
                category = CloudFailureCategory.UNAUTHENTICATED,
                code = "SESSION_EXPIRED",
                userMessage = "This verification code has expired. Tap Resend Code to request a new one.",
                actionGuidance = "Request a fresh 6-digit code.",
                isPermanent = false,
                operation = operation
            )

            authCode == "ERROR_TOO_MANY_REQUESTS" ||
                authCode == "ERROR_QUOTA_EXCEEDED" ||
                rawMessage.contains("TOO_MANY_REQUESTS", ignoreCase = true) ||
                rawMessage.contains("QUOTA_EXCEEDED", ignoreCase = true) -> ClassifiedCloudError(
                category = CloudFailureCategory.UNAVAILABLE,
                code = authCode.ifBlank { "TOO_MANY_REQUESTS" },
                userMessage = "Too many verification attempts right now. Please wait a little while before trying again.",
                actionGuidance = "You can also sign in immediately using Continue with Google.",
                isPermanent = false,
                operation = operation
            )

            authCode == "ERROR_CREDENTIAL_ALREADY_IN_USE" ||
                authCode == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ||
                rawMessage.contains("CREDENTIAL_ALREADY_IN_USE", ignoreCase = true) -> ClassifiedCloudError(
                category = CloudFailureCategory.DOCUMENT_CONFLICT,
                code = authCode.ifBlank { "CREDENTIAL_ALREADY_IN_USE" },
                userMessage = "This mobile number is already linked to another Mark OS account.",
                actionGuidance = "Sign in directly with that account instead.",
                isPermanent = true,
                operation = operation
            )

            authCode == "ERROR_OPERATION_NOT_ALLOWED" ||
                rawMessage.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) -> ClassifiedCloudError(
                category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                code = "PHONE_PROVIDER_DISABLED",
                userMessage = "Mobile OTP sign-in is not enabled yet for this store app.",
                actionGuidance = "Please use Continue with Google or enable Phone sign-in in your project settings.",
                isPermanent = true,
                operation = operation
            )

            authCode == "ERROR_APP_NOT_AUTHORIZED" ||
                authCode == "ERROR_MISSING_CLIENT_IDENTIFIER" ||
                rawMessage.contains("APP_NOT_AUTHORIZED", ignoreCase = true) ||
                rawMessage.contains("PLAY_INTEGRITY", ignoreCase = true) ||
                rawMessage.contains("RECAPTCHA", ignoreCase = true) -> ClassifiedCloudError(
                category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                code = authCode.ifBlank { "APP_VERIFICATION_FAILED" },
                userMessage = "App verification could not be completed on this device.",
                actionGuidance = "Try again on a supported device or use Continue with Google.",
                isPermanent = false,
                operation = operation
            )

            else -> ClassifiedCloudError(
                category = CloudFailureCategory.UNKNOWN,
                code = authCode.ifBlank { exception::class.java.simpleName.ifBlank { "PHONE_AUTH_ERROR" } },
                userMessage = "We could not verify your mobile number right now. Please try again.",
                actionGuidance = "Check your connection or use Continue with Google.",
                isPermanent = false,
                operation = operation
            )
        }
    }

    /**
     * Masks dynamic user/business IDs in paths for safe debug display without leaking identifiers.
     */
    fun sanitizePathForDiagnostics(path: String?): String? {
        if (path.isNullOrBlank()) return null
        val segments = path.split("/")
        return segments.mapIndexed { index, segment ->
            if (index % 2 == 1 && segment.length > 10 && segment != "contact") {
                "${segment.take(4)}...${segment.takeLast(3)}"
            } else {
                segment
            }
        }.joinToString("/")
    }
}


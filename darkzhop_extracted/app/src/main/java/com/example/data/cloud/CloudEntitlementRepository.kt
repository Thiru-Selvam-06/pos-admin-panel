package com.example.data.cloud

import android.content.Context
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Thin coroutine wrapper around the trusted Mark OS subscription callables.
 *
 * Security invariants:
 * - The phone number is never sent in any request body; the callable derives it from the verified
 *   Firebase token / Admin SDK user record.
 * - Only `getMyEntitlement` data is parsed into an entitlement. Client-supplied tiers are ignored.
 * - Offline, unauthenticated, unconfigured, and malformed responses never grant entitlement.
 */
class CloudEntitlementRepository(
    private val appContext: Context,
    private val functionsProvider: () -> FirebaseFunctions? = {
        MarkOsCloudFoundation.getFunctionsOrNull(appContext)
    },
    private val authProvider: () -> FirebaseAuth? = {
        MarkOsCloudFoundation.getActiveAuthOrNull(appContext)
    },
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    /** One-call entitlement refresh. FREE / NO_SUBSCRIPTION is a valid, non-error outcome. */
    suspend fun getMyEntitlement(): Result<CloudEntitlement> {
        val callableResult = callCallable(GET_MY_ENTITLEMENT, emptyMap<String, Any>())
            .getOrElse { return Result.failure(it) }
        val data = callableResult.data as? Map<*, *>
            ?: return Result.success(CloudEntitlement.free(clock()))
        return Result.success(CloudEntitlement.fromCallableResult(data, clock()))
    }

    /**
     * Claims a subscription for the signed-in verified phone. [businessId] is the only request field;
     * no phone number is ever included.
     */
    suspend fun claimSubscription(businessId: String): Result<Unit> {
        val invalid = validateBusinessId(businessId)
        if (invalid != null) return Result.failure(invalid)
        callCallable(CLAIM_SUBSCRIPTION, mapOf("businessId" to businessId))
            .getOrElse { return Result.failure(it) }
        return Result.success(Unit)
    }

    /**
     * Explicitly links the verified-phone subscription to a registered business. [businessId] is
     * the only request field; no phone number is ever included.
     */
    suspend fun linkMySubscription(businessId: String): Result<Unit> {
        val invalid = validateBusinessId(businessId)
        if (invalid != null) return Result.failure(invalid)
        callCallable(LINK_MY_SUBSCRIPTION, mapOf("businessId" to businessId))
            .getOrElse { return Result.failure(it) }
        return Result.success(Unit)
    }

    private suspend fun callCallable(
        name: String,
        data: Map<String, Any>
    ): Result<com.google.firebase.functions.HttpsCallableResult> {
        if (authProvider()?.currentUser?.uid.isNullOrBlank()) {
            return Result.failure(
                CloudOperationFailure(
                    ClassifiedCloudError(
                        category = CloudFailureCategory.UNAUTHENTICATED,
                        code = "UNAUTHENTICATED",
                        userMessage = "Sign in before checking subscription access.",
                        actionGuidance = "Use Continue with Google or phone sign-in first.",
                        isPermanent = true,
                        operation = OperationType.GET.value
                    )
                )
            )
        }
        val functions = functionsProvider() ?: return Result.failure(
            CloudOperationFailure(
                ClassifiedCloudError(
                    category = CloudFailureCategory.CONFIGURATION_MISMATCH,
                    code = "FUNCTIONS_UNAVAILABLE",
                    userMessage = "Subscription service is not configured for this build.",
                    isPermanent = true,
                    operation = OperationType.GET.value
                )
            )
        )
        return try {
            Result.success(functions.getHttpsCallable(name).call(data).await())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                CloudOperationFailure(classifyCallableFailure(e, name), e)
            )
        }
    }

    private fun validateBusinessId(businessId: String): CloudOperationFailure? {
        val cleaned = businessId.trim()
        if (cleaned.isEmpty() || !CloudPaths.isValidDocumentId(cleaned)) {
            return CloudOperationFailure(
                ClassifiedCloudError(
                    category = CloudFailureCategory.INVALID_DOCUMENT_DATA,
                    code = "INVALID_BUSINESS_ID",
                    userMessage = "Invalid business identifier.",
                    isPermanent = true,
                    operation = OperationType.UPDATE.value
                )
            )
        }
        return null
    }

    private fun classifyCallableFailure(e: Exception, name: String): ClassifiedCloudError {
        val codeName = (e as? FirebaseFunctionsException)?.code?.name.orEmpty()
        val category = when {
            e is FirebaseNetworkException -> CloudFailureCategory.NETWORK_INTERRUPTED
            codeName == "UNAUTHENTICATED" -> CloudFailureCategory.UNAUTHENTICATED
            name == GET_MY_ENTITLEMENT && codeName == "FAILED_PRECONDITION" ->
                CloudFailureCategory.UNAUTHENTICATED
            e is FirebaseFunctionsException -> CloudFailureCategory.UNAVAILABLE
            else -> CloudFailureCategory.UNKNOWN
        }
        return ClassifiedCloudError(
            category = category,
            code = "SUBSCRIPTION_CALL_FAILED",
            userMessage = if (category == CloudFailureCategory.UNAUTHENTICATED) {
                "Verify your phone number to check subscription access."
            } else {
                "Subscription service is unavailable. Paid access is not granted."
            },
            actionGuidance = if (category == CloudFailureCategory.UNAUTHENTICATED) {
                "Re-sign in with your verified phone number and try again."
            } else {
                "Check connectivity and retry. Local POS use is unaffected."
            },
            isPermanent = category == CloudFailureCategory.UNAUTHENTICATED,
            operation = OperationType.GET.value
        )
    }

    private companion object {
        const val GET_MY_ENTITLEMENT = "getMyEntitlement"
        const val CLAIM_SUBSCRIPTION = "claimSubscription"
        const val LINK_MY_SUBSCRIPTION = "linkMySubscription"
    }
}

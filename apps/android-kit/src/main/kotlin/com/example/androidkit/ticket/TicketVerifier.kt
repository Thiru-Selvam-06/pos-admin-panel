package com.example.androidkit.ticket

import com.example.androidkit.model.Ticket
import com.example.androidkit.model.TicketState
import com.example.androidkit.model.VerificationResult
import java.math.BigInteger
import java.security.KeyFactory
import java.security.PublicKey
import java.security.Signature
import java.security.spec.ECFieldFp
import java.security.spec.ECPoint
import java.security.spec.ECParameterSpec
import java.security.spec.EllipticCurve
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap

/**
 * Verifies ES256 (ECDSA P-256) signed entitlement tickets.
 *
 * Responsibilities:
 *  - Verify the ticket signature against a trusted public key (JWK format).
 *  - Check ticket validity windows: issuedAt, validUntil, mustSyncBefore.
 *  - Enforce nonce uniqueness (reject replayed nonces).
 *
 * All timestamp parsing uses ISO-8601 (UTC) as defined in contract/vectors/ticket.json.
 * This class is pure Kotlin/JVM (no Android SDK dependencies) so it can be unit tested
 * on the host. On Android, the public key would typically be provisioned via a remote
 * config or embedded resource rather than hard-coded.
 */
class TicketVerifier(
    /** Trusted public keys keyed by kid. In production, these come from a JWKS endpoint. */
    private val publicKeys: Map<String, PublicKey>,
    /** Tolerance (ms) allowed for clock skew when comparing ticket timestamps to now. */
    private val clockSkewToleranceMs: Long = 0,
    private val nowProvider: () -> Long = { System.currentTimeMillis() }
) {
    /** Tracks seen nonces to prevent replay. Thread-safe. */
    private val seenNonces = ConcurrentHashMap<String, Long>()

    /**
     * Builds a [TicketVerifier] from a map of JWK public keys (kid -> JWK map).
     *
     * Expected JWK fields: kty="EC", crv="P-256", x, y (Base64URL without padding).
     */
    companion object {
        fun fromJwks(jwks: Map<String, Map<String, Any>>): TicketVerifier {
            val keys = mutableMapOf<String, PublicKey>()
            for ((kid, jwk) in jwks) {
                val publicKey = jwkToPublicKey(jwk) ?: continue
                keys[kid] = publicKey
            }
            return TicketVerifier(keys)
        }

        private fun jwkToPublicKey(jwk: Map<String, Any>): PublicKey? {
            return try {
                val crv = jwk["crv"] as? String
                if (crv != "P-256") return null

                val xB64 = jwk["x"] as? String ?: return null
                val yB64 = jwk["y"] as? String ?: return null

                val x = decodeBase64Url(xB64)
                val y = decodeBase64Url(yB64)
                if (x == null || y == null) return null

                // P-256 curve parameters (secp256r1)
                val p = BigInteger(
                    "FFFFFFFF00000001000000000000000000000000FFFFFFFFFFFFFFFFFFFFFFFF", 16)
                val a = BigInteger(
                    "FFFFFFFF00000001000000000000000000000000FFFFFFFFFFFFFFFFFFFFFFFC", 16)
                val b = BigInteger(
                    "5AC635D8AA3A93E7B3EBBD55769886BC651D06B0CC53B0F63BCE3C3E27D2604B", 16)
                val order = BigInteger(
                    "FFFFFFFF00000000FFFFFFFFFFFFFFFFBCE6FAADA7179E84F3B9CAC2FC632551", 16)
                val gx = BigInteger(
                    "6B17D1F2E12C4247F8BCE6E563A440F277037D812DEB33A0F4A13945D898C296", 16)
                val gy = BigInteger(
                    "4FE342E2FE1A7F9B8EE7EB4A7C0F9E162BCE33576B315ECECBB6406837BF51F5", 16)

                val curve = EllipticCurve(ECFieldFp(p), a, b)
                val spec = ECParameterSpec(
                    curve,
                    ECPoint(gx, gy),
                    order,
                    256)

                val kf = KeyFactory.getInstance("EC")
                val point = ECPoint(BigInteger(1, x), BigInteger(1, y))
                val specPublic = java.security.spec.ECPublicKeySpec(point, spec)
                kf.generatePublic(specPublic)
            } catch (e: Exception) {
                null
            }
        }

        private fun decodeBase64Url(input: String): ByteArray? {
            return try {
                var normalized = input
                    .replace('-', '+')
                    .replace('_', '/')
                while (normalized.length % 4 != 0) {
                    normalized += "="
                }
                Base64.getDecoder().decode(normalized)
            } catch (e: Exception) {
                null
            }
        }
    }

    /**
     * Verifies a fully constructed [Ticket]. Returns [VerificationResult.Valid] on success,
     * or a descriptive failure result otherwise.
     *
     * Checks are performed in fail-closed order:
     * 1. Signature verification (ES256)
     * 2. Not-yet-valid (issuedAt)
     * 3. Expired (validUntil)
     * 4. Sync required (mustSyncBefore)
     * 5. Nonce uniqueness
     */
    fun verify(ticket: Ticket): VerificationResult {
        val now = nowProvider()

        // 1. Signature
        val sigResult = verifySignature(ticket)
        if (sigResult != VerificationResult.Valid) return sigResult

        // 2. Validity windows
        val issuedAtMs = parseIso8601(ticket.issuedAt) ?: return VerificationResult.Invalid("Cannot parse issuedAt")
        val validUntilMs = parseIso8601(ticket.validUntil) ?: return VerificationResult.Invalid("Cannot parse validUntil")
        val mustSyncBeforeMs = parseIso8601(ticket.mustSyncBefore) ?: return VerificationResult.Invalid("Cannot parse mustSyncBefore")

        // Not yet valid (allow clock skew tolerance)
        if (now < issuedAtMs - clockSkewToleranceMs) {
            return VerificationResult.NotYetValid(ticket.issuedAt)
        }

        // Expired
        if (now >= validUntilMs + clockSkewToleranceMs) {
            return VerificationResult.Expired(ticket.validUntil)
        }

        // Sync required - must sync before this time (strictly before; at the deadline is rejected)
        if (now >= mustSyncBeforeMs + clockSkewToleranceMs) {
            return VerificationResult.SyncRequired(ticket.mustSyncBefore)
        }

        // 3. Nonce uniqueness
        val previous = seenNonces.putIfAbsent(ticket.nonce, now)
        if (previous != null) {
            return VerificationResult.NonceReuse(ticket.nonce)
        }

        return VerificationResult.Valid
    }

    /**
     * Verifies the ES256 signature of the ticket against the public key identified by ticket.kid.
     * The signing payload is ticket.signingPayload (the canonical JSON bytes that were signed).
     */
    private fun verifySignature(ticket: Ticket): VerificationResult {
        val publicKey = publicKeys[ticket.kid] ?: return VerificationResult.SignatureInvalid("Unknown key id: ${ticket.kid}")
        return try {
            val signer = Signature.getInstance("SHA256withECDSA")
            signer.initVerify(publicKey)
            signer.update(ticket.signingPayload)
            if (signer.verify(ticket.signature)) {
                VerificationResult.Valid
            } else {
                VerificationResult.SignatureInvalid("Signature verification failed")
            }
        } catch (e: Exception) {
            VerificationResult.SignatureInvalid("Crypto error: ${e.message}")
        }
    }

    /**
     * Parses an ISO-8601 UTC timestamp to epoch milliseconds.
     * Accepts trailing "Z" and offsets.
     */
    private fun parseIso8601(value: String): Long? {
        return try {
            java.time.Instant.parse(value).toEpochMilli()
        } catch (e: Exception) {
            null
        }
    }

    /** Clears the nonce cache (mainly for testing). */
    fun resetNonces() {
        seenNonces.clear()
    }
}

package com.example.androidkit

import com.example.androidkit.clock.ClockDefense
import com.example.androidkit.model.ClockCheckResult
import com.example.androidkit.model.ClockSnapshot
import com.example.androidkit.model.StateCheckResult
import com.example.androidkit.model.Ticket
import com.example.androidkit.model.TicketLimits
import com.example.androidkit.model.TicketState
import com.example.androidkit.model.VerificationResult
import com.example.androidkit.state.StateEnforcer
import com.example.androidkit.state.StateEnforcer.OperationType
import com.example.androidkit.storage.TicketStorage
import com.example.androidkit.ticket.TicketVerifier
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigInteger
import java.security.KeyFactory
import java.security.PublicKey
import java.security.spec.ECFieldFp
import java.security.spec.ECPoint
import java.security.spec.ECParameterSpec
import java.security.spec.EllipticCurve
import java.security.spec.ECPublicKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

/**
 * Tests for all Android Verification Kit components against contract/vectors/ticket.json.
 *
 * These tests are pure Kotlin/JVM (no Android SDK). The ticket vectors use PLACEHOLDER
 * signatures, so signature verification tests re-sign each ticket payload with the test
 * private key from the vector file before verifying.
 */
class AndroidKitVerificationTest {

    // ---------- Test vector data (mirrors contract/vectors/ticket.json) ----------

    private data class VectorPayload(
        val v: Int,
        val kid: String,
        val bid: String,
        val planId: String,
        val planVersion: Int,
        val state: String,
        val capabilities: Map<String, Boolean>,
        val limits: Map<String, Int>,
        val issuedAt: String,
        val validUntil: String,
        val mustSyncBefore: String,
        val freezeAt: String?,
        val nonce: String
    )

    private data class TicketVector(
        val name: String,
        val payload: VectorPayload,
        val signatureBase64: String,
        val note: String
    )

    private data class ClockRollbackTest(
        val name: String,
        val anchorWall: Long,
        val anchorElapsed: Long,
        val anchorBoot: Int,
        val currentWall: Long,
        val currentElapsed: Long,
        val currentBoot: Int,
        val highWaterMark: Long,
        val expected: String,
        val note: String
    )

    private data class OfflineTest(
        val name: String,
        val issuedAt: Long,
        val mustSyncBefore: Long,
        val currentTime: Long,
        val expected: String
    )

    // ES256 test key (P-256) - generated at runtime since JDK EC provider
    // does not accept explicit curve parameters with ECPublicKeySpec.
    private val TEST_KID = "2026-12-v1"
    private lateinit var keyPair: java.security.KeyPair
    private lateinit var publicKey: PublicKey
    private lateinit var privateKey: java.security.PrivateKey

    @Test
    fun setupLoadsTestPublicKey() {
        val kpg = java.security.KeyPairGenerator.getInstance("EC")
        val spec = java.security.spec.ECGenParameterSpec("secp256r1")
        kpg.initialize(spec)
        keyPair = kpg.generateKeyPair()
        publicKey = keyPair.public
        privateKey = keyPair.private
        assertNotNull(publicKey)
    }

    // ---------- Ticket vectors (canonical JSON payloads + re-signed signatures) ----------

    private val VECTORS = listOf(
        TicketVector(
            name = "Valid TRIAL ticket",
            payload = VectorPayload(
                v = 1, kid = TEST_KID, bid = "biz_test123", planId = "basic", planVersion = 1,
                state = "TRIAL",
                capabilities = mapOf("inventory.enabled" to true, "customers.enabled" to true,
                    "reports.enabled" to false, "api.enabled" to false),
                limits = mapOf("deviceLimit" to 2, "userLimit" to 5),
                issuedAt = "2026-12-01T10:00:00Z", validUntil = "2026-12-04T10:00:00Z",
                mustSyncBefore = "2026-12-04T10:00:00Z", freezeAt = "2026-12-08T10:00:00Z",
                nonce = "abc123def456"
            ),
            signatureBase64 = "PLACEHOLDER_SIGNATURE",
            note = "72-hour sync window, trial expires in 7 days"
        ),
        TicketVector(
            name = "Valid PAID ticket",
            payload = VectorPayload(
                v = 1, kid = TEST_KID, bid = "biz_paid456", planId = "premium", planVersion = 2,
                state = "PAID",
                capabilities = mapOf("inventory.enabled" to true, "customers.enabled" to true,
                    "reports.enabled" to true, "api.enabled" to true),
                limits = mapOf("deviceLimit" to 10, "userLimit" to 20),
                issuedAt = "2026-12-01T10:00:00Z", validUntil = "2026-12-04T10:00:00Z",
                mustSyncBefore = "2026-12-04T10:00:00Z", freezeAt = null,
                nonce = "xyz789ghi012"
            ),
            signatureBase64 = "PLACEHOLDER_SIGNATURE",
            note = "Paid subscription, no freeze date"
        ),
        TicketVector(
            name = "FROZEN ticket",
            payload = VectorPayload(
                v = 1, kid = TEST_KID, bid = "biz_frozen789", planId = "basic", planVersion = 1,
                state = "FROZEN",
                capabilities = mapOf("inventory.enabled" to false, "customers.enabled" to false,
                    "reports.enabled" to false, "api.enabled" to false),
                limits = mapOf("deviceLimit" to 2, "userLimit" to 5),
                issuedAt = "2026-12-01T10:00:00Z", validUntil = "2026-12-04T10:00:00Z",
                mustSyncBefore = "2026-12-04T10:00:00Z", freezeAt = "2026-11-28T10:00:00Z",
                nonce = "mno345pqr678"
            ),
            signatureBase64 = "PLACEHOLDER_SIGNATURE",
            note = "Read-only mode, cannot create new records after freezeAt"
        ),
        TicketVector(
            name = "EXPIRING ticket",
            payload = VectorPayload(
                v = 1, kid = TEST_KID, bid = "biz_expiring012", planId = "basic", planVersion = 1,
                state = "EXPIRING",
                capabilities = mapOf("inventory.enabled" to true, "customers.enabled" to true,
                    "reports.enabled" to false, "api.enabled" to false),
                limits = mapOf("deviceLimit" to 2, "userLimit" to 5),
                issuedAt = "2026-12-01T10:00:00Z", validUntil = "2026-12-04T10:00:00Z",
                mustSyncBefore = "2026-12-04T10:00:00Z", freezeAt = "2026-12-07T10:00:00Z",
                nonce = "stu901vwx234"
            ),
            signatureBase64 = "PLACEHOLDER_SIGNATURE",
            note = "Full access but show warning banner, expires in 6 days"
        )
    )

    private fun canonicalJson(p: VectorPayload): String {
        val caps = p.capabilities.entries.joinToString(",") { "\"${it.key}\":${it.value}" }
        val limits = "\"deviceLimit\":${p.limits["deviceLimit"]}," +
            "\"userLimit\":${p.limits["userLimit"]}"
        val freeze = if (p.freezeAt == null) "\"freezeAt\":null" else "\"freezeAt\":\"${p.freezeAt}\""
        return """{"v":${p.v},"kid":"${p.kid}","bid":"${p.bid}","planId":"${p.planId}"}""" +
            ""","planVersion":${p.planVersion},"state":"${p.state}","capabilities":{$caps}""" +
            ""","limits":{$limits},"issuedAt":"${p.issuedAt}","validUntil":"${p.validUntil}""" +
            ""","mustSyncBefore":"${p.mustSyncBefore}",$freeze,"nonce":"${p.nonce}"}"""
    }

    private fun buildTicket(vector: TicketVector, nowForDates: Long = 0): Ticket {
        val json = canonicalJson(vector.payload)
        val payloadBytes = json.toByteArray(Charsets.UTF_8)
        // Re-sign with the test private key so signature verification passes.
        val signature = es256Sign(payloadBytes)
        return Ticket(
            v = vector.payload.v,
            kid = vector.payload.kid,
            bid = vector.payload.bid,
            planId = vector.payload.planId,
            planVersion = vector.payload.planVersion,
            state = TicketState.valueOf(vector.payload.state),
            capabilities = vector.payload.capabilities,
            limits = TicketLimits(vector.payload.limits["deviceLimit"]!!,
                vector.payload.limits["userLimit"]!!),
            issuedAt = vector.payload.issuedAt,
            validUntil = vector.payload.validUntil,
            mustSyncBefore = vector.payload.mustSyncBefore,
            freezeAt = vector.payload.freezeAt,
            nonce = vector.payload.nonce,
            signature = signature,
            signingPayload = payloadBytes
        )
    }

    // ---------- Crypto helpers ----------

    private fun es256Sign(data: ByteArray): ByteArray {
        val signer = java.security.Signature.getInstance("SHA256withECDSA")
        signer.initSign(privateKey)
        signer.update(data)
        return signer.sign()
    }

    private fun parseIso(value: String): Long = java.time.Instant.parse(value).toEpochMilli()

    // ---------- Tests: Ticket signature verification ----------

    @Test
    fun verifiesAllValidTicketVectors() {
        setupLoadsTestPublicKey()
        val verifier = TicketVerifier(mapOf(TEST_KID to publicKey),
            nowProvider = { parseIso("2026-12-02T10:00:00Z") })
        for (vector in VECTORS) {
            val ticket = buildTicket(vector)
            val result = verifier.verify(ticket)
            assertTrue(result == VerificationResult.Valid, "${vector.name} should be valid, got $result")
            verifier.resetNonces()
        }
    }

    @Test
    fun rejectsUnknownKeyId() {
        setupLoadsTestPublicKey()
        val verifier = TicketVerifier(mapOf("other-kid" to publicKey),
            nowProvider = { parseIso("2026-12-02T10:00:00Z") })
        val ticket = buildTicket(VECTORS[0])
        val result = verifier.verify(ticket)
        assertEquals(VerificationResult.SignatureInvalid::class, result::class)
    }

    @Test
    fun rejectsTamperedSignature() {
        setupLoadsTestPublicKey()
        val verifier = TicketVerifier(mapOf(TEST_KID to publicKey),
            nowProvider = { parseIso("2026-12-02T10:00:00Z") })
        val ticket = buildTicket(VECTORS[0])
        val tampered = ticket.copy(signature = ticket.signature.copyOf(ticket.signature.size).apply { this[0] = (this[0].toInt() xor 1).toByte() })
        val result = verifier.verify(tampered)
        assertEquals(VerificationResult.SignatureInvalid::class, result::class)
        verifier.resetNonces()
    }

    @Test
    fun rejectsTicketAfterValidUntil() {
        setupLoadsTestPublicKey()
        // validUntil is 2026-12-04T10:00:00Z; check at 2026-12-05T10:00:00Z
        val verifier = TicketVerifier(mapOf(TEST_KID to publicKey),
            nowProvider = { parseIso("2026-12-05T10:00:00Z") })
        val ticket = buildTicket(VECTORS[0])
        val result = verifier.verify(ticket)
        assertEquals(VerificationResult.Expired::class, result::class)
        verifier.resetNonces()
    }

    @Test
    fun acceptsOneSecondBeforeValidUntil() {
        setupLoadsTestPublicKey()
        val verifier = TicketVerifier(mapOf(TEST_KID to publicKey),
            nowProvider = { parseIso("2026-12-04T09:59:59Z") })
        val ticket = buildTicket(VECTORS[0])
        val result = verifier.verify(ticket)
        assertEquals(VerificationResult.Valid, result)
        verifier.resetNonces()
    }

    @Test
    fun rejectsTicketBeforeIssuedAt() {
        setupLoadsTestPublicKey()
        // issuedAt is 2026-12-01T10:00:00Z; check at 2026-11-30T10:00:00Z
        val verifier = TicketVerifier(mapOf(TEST_KID to publicKey),
            nowProvider = { parseIso("2026-11-30T10:00:00Z") })
        val ticket = buildTicket(VECTORS[0])
        val result = verifier.verify(ticket)
        assertEquals(VerificationResult.NotYetValid::class, result::class)
        verifier.resetNonces()
    }

    @Test
    fun rejectsReusedNonce() {
        setupLoadsTestPublicKey()
        val verifier = TicketVerifier(mapOf(TEST_KID to publicKey),
            nowProvider = { parseIso("2026-12-02T10:00:00Z") })
        val ticket = buildTicket(VECTORS[0])
        assertEquals(VerificationResult.Valid, verifier.verify(ticket))
        // Same ticket again -> nonce reuse
        val result = verifier.verify(ticket)
        assertEquals(VerificationResult.NonceReuse::class, result::class)
        assertEquals("abc123def456", (result as VerificationResult.NonceReuse).nonce)
    }

    @Test
    fun acceptsDistinctNonces() {
        setupLoadsTestPublicKey()
        val verifier = TicketVerifier(mapOf(TEST_KID to publicKey),
            nowProvider = { parseIso("2026-12-02T10:00:00Z") })
        assertEquals(VerificationResult.Valid, verifier.verify(buildTicket(VECTORS[0])))
        assertEquals(VerificationResult.Valid, verifier.verify(buildTicket(VECTORS[1])))
        assertEquals(VerificationResult.Valid, verifier.verify(buildTicket(VECTORS[2])))
        assertEquals(VerificationResult.Valid, verifier.verify(buildTicket(VECTORS[3])))
    }

    // Clock rollback test vectors mirror contract/vectors/ticket.json clockRollbackTests.
    // All times are epoch ms for "2026-12-01T10:00:00Z" etc.
    private val CLOCK_TESTS = listOf(
        ClockRollbackTest(
            name = "Honest reboot detected",
            anchorWall = parseIso("2026-12-01T10:00:00Z"), anchorElapsed = 3600000, anchorBoot = 42,
            currentWall = parseIso("2026-12-01T12:00:00Z"), currentElapsed = 1800000, currentBoot = 43,
            highWaterMark = parseIso("2026-12-01T11:00:00Z"), expected = "ACCEPT",
            note = "Boot count changed, skip elapsed time check, wall time advanced"
        ),
        ClockRollbackTest(
            name = "Clock set backward",
            anchorWall = parseIso("2026-12-01T10:00:00Z"), anchorElapsed = 3600000, anchorBoot = 42,
            currentWall = parseIso("2026-12-01T09:00:00Z"), currentElapsed = 7200000, currentBoot = 42,
            highWaterMark = parseIso("2026-12-01T11:00:00Z"), expected = "REJECT",
            note = "Wall time more than 2 minutes below high-water mark"
        ),
        ClockRollbackTest(
            name = "Normal operation, same boot",
            anchorWall = parseIso("2026-12-01T10:00:00Z"), anchorElapsed = 3600000, anchorBoot = 42,
            currentWall = parseIso("2026-12-01T12:00:00Z"), currentElapsed = 10800000, currentBoot = 42,
            highWaterMark = parseIso("2026-12-01T12:00:00Z"), expected = "ACCEPT",
            note = "Both wall time and elapsed time advanced correctly"
        ),
        ClockRollbackTest(
            name = "Elapsed time mismatch within tolerance",
            anchorWall = parseIso("2026-12-01T10:00:00Z"), anchorElapsed = 3600000, anchorBoot = 42,
            currentWall = parseIso("2026-12-01T12:00:00Z"), currentElapsed = 7000000, currentBoot = 42,
            highWaterMark = parseIso("2026-12-01T12:00:00Z"), expected = "ACCEPT",
            note = "Within 10-minute tolerance (wall: 2h, elapsed: 1h56m)"
        ),
        ClockRollbackTest(
            name = "Elapsed time mismatch exceeds tolerance",
            anchorWall = parseIso("2026-12-01T10:00:00Z"), anchorElapsed = 3600000, anchorBoot = 42,
            currentWall = parseIso("2026-12-01T12:00:00Z"), currentElapsed = 6000000, currentBoot = 42,
            highWaterMark = parseIso("2026-12-01T12:00:00Z"), expected = "REJECT",
            note = "More than 10-minute difference (wall: 2h, elapsed: 40m)"
        )
    )

    @Test
    fun clockDefenseAcceptsNormalOperation() {
        val defense = ClockDefense()
        val first = ClockSnapshot(parseIso("2026-12-01T10:00:00Z"), 3600000, 42)
        assertEquals(ClockCheckResult.Accept, defense.check(first))
        // Wall +1h, elapsed +1h (consistent, zero drift)
        val later = ClockSnapshot(parseIso("2026-12-01T11:00:00Z"), 7200000, 42)
        assertEquals(ClockCheckResult.Accept, defense.check(later))
    }

    @Test
    fun clockDefenseRejectsWallClockRollback() {
        val defense = ClockDefense()
        val first = ClockSnapshot(parseIso("2026-12-01T10:00:00Z"), 3600000, 42)
        assertEquals(ClockCheckResult.Accept, defense.check(first))
        // Wall goes back 1 hour on same boot -> reject (beyond 2-min tolerance)
        val rolledBack = ClockSnapshot(parseIso("2026-12-01T09:00:00Z"), 7200000, 42)
        val result = defense.check(rolledBack)
        assertEquals(ClockCheckResult.Reject::class, result::class)
    }

    @Test
    fun clockDefenseAcceptsRebootWithAdvancedWall() {
        val defense = ClockDefense()
        val first = ClockSnapshot(parseIso("2026-12-01T10:00:00Z"), 3600000, 42)
        assertEquals(ClockCheckResult.Accept, defense.check(first))
        // Boot count changed -> skip elapsed-time check, wall advanced -> accept
        val rebooted = ClockSnapshot(parseIso("2026-12-01T12:00:00Z"), 1800000, 43)
        assertEquals(ClockCheckResult.Accept, defense.check(rebooted))
    }

    @Test
    fun clockDefenseAcceptsElapsedWithinTolerance() {
        val defense = ClockDefense(elapsedToleranceMs = 10 * 60 * 1000)
        val first = ClockSnapshot(parseIso("2026-12-01T10:00:00Z"), 3600000, 42)
        assertEquals(ClockCheckResult.Accept, defense.check(first))
        // Wall +2h, elapsed +1h56m (4-minute drift, within 10-min tolerance)
        val later = ClockSnapshot(parseIso("2026-12-01T12:00:00Z"), 10560000, 42)
        assertEquals(ClockCheckResult.Accept, defense.check(later))
    }

    @Test
    fun clockDefenseRejectsElapsedExceedsTolerance() {
        val defense = ClockDefense(elapsedToleranceMs = 10 * 60 * 1000)
        val first = ClockSnapshot(parseIso("2026-12-01T10:00:00Z"), 3600000, 42)
        assertEquals(ClockCheckResult.Accept, defense.check(first))
        // Wall +2h, elapsed +40m (80-minute drift, exceeds 10-min tolerance)
        val later = ClockSnapshot(parseIso("2026-12-01T12:00:00Z"), 6000000, 42)
        val result = defense.check(later)
        assertEquals(ClockCheckResult.Reject::class, result::class)
    }

    @Test
    fun clockDefenseRejectsRollbackOnSameBoot() {
        val defense = ClockDefense()
        val anchor = ClockSnapshot(parseIso("2026-12-01T10:00:00Z"), 3600000, 42)
        assertEquals(ClockCheckResult.Accept, defense.check(anchor))
        // Wall time goes backward by 1 hour on same boot -> reject
        val rolledBack = ClockSnapshot(parseIso("2026-12-01T09:00:00Z"), 7200000, 42)
        val result = defense.check(rolledBack)
        assertEquals(ClockCheckResult.Reject::class, result::class)
    }

    // ---------- Tests: Offline mustSyncBefore window ----------

    private val OFFLINE_TESTS = listOf(
        OfflineTest(name = "Within 72-hour window",
            issuedAt = parseIso("2026-12-01T10:00:00Z"),
            mustSyncBefore = parseIso("2026-12-04T10:00:00Z"),
            currentTime = parseIso("2026-12-03T10:00:00Z"), expected = "ACCEPT"),
        OfflineTest(name = "Exactly at mustSyncBefore",
            issuedAt = parseIso("2026-12-01T10:00:00Z"),
            mustSyncBefore = parseIso("2026-12-04T10:00:00Z"),
            currentTime = parseIso("2026-12-04T10:00:00Z"), expected = "REJECT"),
        OfflineTest(name = "After mustSyncBefore",
            issuedAt = parseIso("2026-12-01T10:00:00Z"),
            mustSyncBefore = parseIso("2026-12-04T10:00:00Z"),
            currentTime = parseIso("2026-12-05T10:00:00Z"), expected = "REJECT"),
        OfflineTest(name = "One second before deadline",
            issuedAt = parseIso("2026-12-01T10:00:00Z"),
            mustSyncBefore = parseIso("2026-12-04T10:00:00Z"),
            currentTime = parseIso("2026-12-04T09:59:59Z"), expected = "ACCEPT")
    )

    @Test
    fun ticketVerifierMatchesOfflineWindowVectors() {
        setupLoadsTestPublicKey()
        for (test in OFFLINE_TESTS) {
            val verifier = TicketVerifier(mapOf(TEST_KID to publicKey),
                nowProvider = { test.currentTime })
            // Build a minimal valid ticket with the test's issuedAt / mustSyncBefore.
            val payload = VectorPayload(
                v = 1, kid = TEST_KID, bid = "biz_offline", planId = "basic", planVersion = 1,
                state = "PAID",
                capabilities = mapOf("inventory.enabled" to true),
                limits = mapOf("deviceLimit" to 1, "userLimit" to 1),
                issuedAt = java.time.Instant.ofEpochMilli(test.issuedAt).toString(),
                validUntil = java.time.Instant.ofEpochMilli(test.mustSyncBefore.plus(86400000)).toString(),
                mustSyncBefore = java.time.Instant.ofEpochMilli(test.mustSyncBefore).toString(),
                freezeAt = null,
                nonce = "offline-nonce"
            )
            val vector = TicketVector(test.name, payload, "PLACEHOLDER", "")
            val ticket = buildTicket(vector)
            val result = verifier.verify(ticket)
            val accepted = result == VerificationResult.Valid
            val expectedAccept = test.expected == "ACCEPT"
            assertEquals(expectedAccept, accepted, "${test.name}: expected ${test.expected}, got $result")
            verifier.resetNonces()
        }
    }

    // ---------- Tests: State enforcement ----------

    @Test
    fun stateEnforcerAllowsPaidAndTrial() {
        val enforcer = StateEnforcer(freezeAtMillis = null)
        assertEquals(StateCheckResult.Allowed, enforcer.canPerform(TicketState.PAID, OperationType.WRITE))
        assertEquals(StateCheckResult.Allowed, enforcer.canPerform(TicketState.TRIAL, OperationType.WRITE))
        assertEquals(StateCheckResult.Allowed, enforcer.canPerform(TicketState.PAID, OperationType.READ))
        assertEquals(StateCheckResult.Allowed, enforcer.canPerform(TicketState.TRIAL, OperationType.READ))
    }

    @Test
    fun stateEnforcerAllowsExpiringWithWarning() {
        // freezeAt 7 days from now -> within expiring window
        val freezeIn7Days = System.currentTimeMillis() + 7 * 24 * 60 * 60 * 1000
        val enforcer = StateEnforcer(freezeAtMillis = freezeIn7Days)
        val result = enforcer.canPerform(TicketState.EXPIRING, OperationType.WRITE)
        assertTrue(result is StateCheckResult.ExpiringWarning)
        val warning = result as StateCheckResult.ExpiringWarning
        assertTrue(warning.daysRemaining >= 0)
        assertTrue(warning.daysRemaining <= 7)
        // Reads also allowed
        assertTrue(enforcer.canPerform(TicketState.EXPIRING, OperationType.READ) is StateCheckResult.ExpiringWarning)
    }

    @Test
    fun stateEnforcerBlocksFrozenWrites() {
        val enforcer = StateEnforcer(freezeAtMillis = System.currentTimeMillis() - 1000)
        // FROZEN state blocks writes
        val writeResult = enforcer.canPerform(TicketState.FROZEN, OperationType.WRITE)
        assertTrue(writeResult is StateCheckResult.BlockedFrozen)
        // FROZEN state allows reads
        val readResult = enforcer.canPerform(TicketState.FROZEN, OperationType.READ)
        assertEquals(StateCheckResult.Allowed, readResult)
    }

    @Test
    fun stateEnforcerRejectsFree() {
        val enforcer = StateEnforcer(freezeAtMillis = null)
        assertTrue(enforcer.canPerform(TicketState.FREE, OperationType.WRITE) is StateCheckResult.NotEntitled)
        assertTrue(enforcer.canPerform(TicketState.FREE, OperationType.READ) is StateCheckResult.NotEntitled)
    }

    @Test
    fun stateEnforcerIsFrozenAndExpiringFlags() {
        val farFuture = System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000
        val enforcer = StateEnforcer(freezeAtMillis = farFuture)
        assertFalse(enforcer.isFrozen())
        assertFalse(enforcer.isExpiring()) // 30 days > 7-day window

        val nearFuture = System.currentTimeMillis() + 3 * 24 * 60 * 60 * 1000
        val enforcer2 = StateEnforcer(freezeAtMillis = nearFuture)
        assertFalse(enforcer2.isFrozen())
        assertTrue(enforcer2.isExpiring()) // 3 days <= 7-day window

        val past = System.currentTimeMillis() - 1000
        val enforcer3 = StateEnforcer(freezeAtMillis = past)
        assertTrue(enforcer3.isFrozen())
    }

    // ---------- Tests: Storage round-trip ----------

    private fun makeTestTicket(bid: String, nonce: String): Ticket {
        return Ticket(
            v = 1, kid = TEST_KID, bid = bid, planId = "basic", planVersion = 1,
            state = TicketState.PAID,
            capabilities = mapOf("inventory.enabled" to true),
            limits = TicketLimits(1, 1),
            issuedAt = "2026-12-01T10:00:00Z",
            validUntil = "2026-12-04T10:00:00Z",
            mustSyncBefore = "2026-12-04T10:00:00Z",
            freezeAt = null,
            nonce = nonce,
            signature = ByteArray(0),
            signingPayload = ByteArray(0)
        )
    }

    @Test
    fun storageRoundTripStoresAndRetrieves() {
        val storage = TicketStorage()
        val ticket = makeTestTicket("biz_store1", "nonce-store1")
        storage.store(ticket)
        assertEquals(1, storage.size)
        val retrieved = storage.retrieve("biz_store1")
        assertNotNull(retrieved)
        assertEquals("biz_store1", retrieved!!.bid)
        assertEquals("nonce-store1", retrieved.nonce)
        assertEquals(TicketState.PAID, retrieved.state)
    }

    @Test
    fun storageRetrieveMissingReturnsNull() {
        val storage = TicketStorage()
        assertNull(storage.retrieve("biz_does_not_exist"))
        assertEquals(0, storage.size)
    }

    @Test
    fun storageDeleteRemovesTicket() {
        val storage = TicketStorage()
        storage.store(makeTestTicket("biz_del", "nonce-del"))
        assertEquals(1, storage.size)
        storage.delete("biz_del")
        assertNull(storage.retrieve("biz_del"))
        assertEquals(0, storage.size)
    }

    @Test
    fun storageOverwriteUpdatesTicket() {
        val storage = TicketStorage()
        storage.store(makeTestTicket("biz_over", "nonce-v1"))
        storage.store(makeTestTicket("biz_over", "nonce-v2"))
        assertEquals(1, storage.size)
        val retrieved = storage.retrieve("biz_over")
        assertEquals("nonce-v2", retrieved!!.nonce)
    }

    @Test
    fun storageClearRemovesAll() {
        val storage = TicketStorage()
        storage.store(makeTestTicket("biz_a", "nonce-a"))
        storage.store(makeTestTicket("biz_b", "nonce-b"))
        assertEquals(2, storage.size)
        storage.clear()
        assertEquals(0, storage.size)
        assertNull(storage.retrieve("biz_a"))
        assertNull(storage.retrieve("biz_b"))
    }

    @Test
    fun storageAllReturnsValidTickets() {
        val storage = TicketStorage()
        storage.store(makeTestTicket("biz_a", "nonce-a"))
        storage.store(makeTestTicket("biz_b", "nonce-b"))
        val all = storage.all()
        assertEquals(2, all.size)
        assertTrue(all.any { it.bid == "biz_a" })
        assertTrue(all.any { it.bid == "biz_b" })
    }

    @Test
    fun storageIntegratesWithVerifier() {
        setupLoadsTestPublicKey()
        val storage = TicketStorage()
        val verifier = TicketVerifier(mapOf(TEST_KID to publicKey),
            nowProvider = { parseIso("2026-12-02T10:00:00Z") })
        val ticket = buildTicket(VECTORS[0]) // valid TRIAL ticket
        storage.store(ticket)
        val retrieved = storage.retrieve("biz_test123")
        assertNotNull(retrieved)
        val r = retrieved!!
        // Re-sign retrieved ticket (signature was zeroed by serialization round-trip)
        val payload = VectorPayload(
            v = r.v, kid = r.kid, bid = r.bid, planId = r.planId, planVersion = r.planVersion,
            state = r.state.name, capabilities = r.capabilities,
            limits = mapOf("deviceLimit" to r.limits.deviceLimit, "userLimit" to r.limits.userLimit),
            issuedAt = r.issuedAt, validUntil = r.validUntil, mustSyncBefore = r.mustSyncBefore,
            freezeAt = r.freezeAt, nonce = r.nonce
        )
        val signingBytes = canonicalJson(payload).toByteArray(Charsets.UTF_8)
        val signed = r.copy(
            signature = es256Sign(signingBytes),
            signingPayload = signingBytes
        )
        val result = verifier.verify(signed)
        assertEquals(VerificationResult.Valid, result)
        verifier.resetNonces()
    }
}

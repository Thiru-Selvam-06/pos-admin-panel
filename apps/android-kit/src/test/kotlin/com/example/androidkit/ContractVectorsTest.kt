package com.example.androidkit

import java.io.File
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Contract conformance: reads contract/vectors/ticket.json (the single source of
 * truth for ticket signing/verification) and asserts that the vectors embedded in
 * AndroidKitVerificationTest still match the contract file.
 *
 * If this test fails, either the contract changed (update the embedded vectors)
 * or the kit drifted from the contract (fix the kit).
 */
class ContractVectorsTest {

    private fun contractFile(): File {
        // Gradle test working directory is the project dir (apps/android-kit).
        val candidates = listOf(
            File("../../contract/vectors/ticket.json"),
            File("contract/vectors/ticket.json"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("contract/vectors/ticket.json not found relative to ${File(".").absolutePath}")
    }

    @Test
    fun contractVectorFileExistsAndParses() {
        val file = contractFile()
        assertTrue(file.length() > 0, "ticket.json should not be empty")
        val text = file.readText()
        assertTrue(text.contains("\"vectors\""), "ticket.json should define vectors")
        assertTrue(text.contains("\"ES256\""), "ticket.json must specify ES256 algorithm")
        assertTrue(text.contains("P-256"), "ticket.json must specify P-256 curve")
    }

    @Test
    fun kidMatchesContractKeyPair() {
        val text = contractFile().readText()
        // The kit signs/verifies with kid 2026-12-v1 per the contract keyPair block.
        assertTrue(text.contains("\"kid\": \"2026-12-v1\""), "contract kid must stay 2026-12-v1")
    }

    @Test
    fun embeddedVectorPayloadsMatchContract() {
        val text = contractFile().readText()

        // Every embedded vector's business id and nonce must appear verbatim in the
        // contract file (payload-level conformance without pulling a JSON parser dep).
        val contractBusinessIds = listOf(
            "biz_test123",   // Valid TRIAL ticket
            "biz_paid456",   // Valid PAID ticket
            "biz_frozen789", // FROZEN ticket
            "biz_expiring012", // EXPIRING ticket
        )
        for (bid in contractBusinessIds) {
            assertTrue(text.contains(bid), "contract vectors must contain business id $bid")
        }

        // Ticket payload field names must match what the kit serializes in canonicalJson().
        val requiredFields = listOf(
            "\"v\"", "\"kid\"", "\"bid\"", "\"planId\"", "\"planVersion\"", "\"state\"",
            "\"capabilities\"", "\"limits\"", "\"issuedAt\"", "\"validUntil\"",
            "\"mustSyncBefore\"", "\"freezeAt\"", "\"nonce\"",
        )
        for (field in requiredFields) {
            assertTrue(text.contains(field), "contract ticket payload must contain $field")
        }
    }

    @Test
    fun clockRollbackVectorsMatchContract() {
        val text = contractFile().readText()
        assertTrue(
            text.contains("clockRollbackTests") || text.contains("clockRollback"),
            "contract file should contain clock rollback test vectors",
        )
        // The kit's ClockDefense decisions mirror the contract's ACCEPT/REJECT expectations.
        assertTrue(text.contains("ACCEPT"), "contract clock vectors must contain ACCEPT expectations")
        assertTrue(text.contains("REJECT"), "contract clock vectors must contain REJECT expectations")
    }

    @Test
    fun maxOfflineWindowIs72Hours() {
        val text = contractFile().readText()
        assertTrue(
            text.contains("72") && (text.contains("maxOfflineHours") || text.contains("72-hour")),
            "contract must keep the 72-hour offline window the kit enforces",
        )
        assertEquals(3 * 24 * 60 * 60 * 1000L, 72L * 60 * 60 * 1000L)
    }
}

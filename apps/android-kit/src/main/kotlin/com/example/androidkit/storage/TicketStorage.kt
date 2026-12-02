package com.example.androidkit.storage

import com.example.androidkit.model.Ticket
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.util.concurrent.ConcurrentHashMap

/**
 * Secure, encrypted storage for entitlement tickets.
 *
 * Responsibilities:
 *  - Encrypt tickets at rest (AES-256-GCM) before persisting.
 *  - Secure retrieval and deletion (overwrite-then-remove).
 *  - In-memory cache with per-ticket expiration (TTL).
 *
 * This is pure Kotlin/JVM so it can be unit tested on the host. On Android the underlying
 * store would be EncryptedSharedPreferences / Security library and the key would live in
 * the Android Keystore; the interface stays the same.
 */
class TicketStorage private constructor(
    private val secretKey: SecretKey,
    /** Per-business-id ticket cache. */
    private val cache: ConcurrentHashMap<String, CacheEntry> = ConcurrentHashMap()
) {
    private val random = SecureRandom()
    private val ivLength = 12 // 96-bit IV for GCM
    private val tagLengthBits = 128

    /**
     * Creates a [TicketStorage] with a randomly generated AES-256 key.
     * In production on Android, the key should be loaded from the Android Keystore,
     * not generated randomly on each process start (otherwise old tickets become undecryptable).
     */
    constructor() : this(generateAesKey())

    /** Stores a ticket, encrypted, keyed by ticket.bid. Any existing entry is overwritten. */
    fun store(ticket: Ticket, ttlMs: Long = java.util.concurrent.TimeUnit.DAYS.toMillis(30)) {
        val serialized = ticketToJson(ticket)
        val encrypted = encrypt(serialized.toByteArray(Charsets.UTF_8))
        val entry = CacheEntry(
            ticket = ticket,
            encryptedBlob = encrypted,
            expiresAtMs = System.currentTimeMillis() + ttlMs
        )
        cache[ticket.bid] = entry
    }

    /**
     * Retrieves and decrypts a ticket by business id.
     * Returns null if not found, expired, or decryption fails (fail-closed).
     */
    fun retrieve(bid: String): Ticket? {
        val entry = cache[bid] ?: return null
        val now = System.currentTimeMillis()
        if (now >= entry.expiresAtMs) {
            // Expired: securely delete and return null.
            delete(bid)
            return null
        }
        return try {
            val decrypted = decrypt(entry.encryptedBlob)
            String(decrypted, Charsets.UTF_8).let { json -> jsonToTicket(json) }
        } catch (e: Exception) {
            // Decryption failure: treat as compromised; securely delete.
            delete(bid)
            null
        }
    }

    /** Securely deletes a ticket: overwrites the blob then removes from cache. */
    fun delete(bid: String) {
        val entry = cache.remove(bid)
        if (entry != null) {
            // Overwrite the encrypted blob in memory before dropping the reference.
            java.util.Arrays.fill(entry.encryptedBlob, 0.toByte())
        }
    }

    /** Removes all tickets (secure wipe). */
    fun clear() {
        for (entry in cache.values) {
            java.util.Arrays.fill(entry.encryptedBlob, 0.toByte())
        }
        cache.clear()
    }

    /** Returns all currently valid (non-expired) tickets. */
    fun all(): List<Ticket> {
        val now = System.currentTimeMillis()
        val valid = mutableListOf<Ticket>()
        val toRemove = mutableListOf<String>()
        for ((bid, entry) in cache) {
            if (now >= entry.expiresAtMs) {
                toRemove.add(bid)
            } else {
                try {
                    val decrypted = decrypt(entry.encryptedBlob)
                    val ticket = jsonToTicket(String(decrypted, Charsets.UTF_8))
                    valid.add(ticket)
                } catch (e: Exception) {
                    toRemove.add(bid)
                }
            }
        }
        for (bid in toRemove) {
            delete(bid)
        }
        return valid
    }

    /** Number of tickets currently in cache (including expired). */
    val size: Int get() = cache.size

    // ---------- encryption ----------

    private fun encrypt(plaintext: ByteArray): ByteArray {
        val iv = ByteArray(ivLength)
        random.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val spec = GCMParameterSpec(tagLengthBits, iv)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, spec)
        val ciphertext = cipher.doFinal(plaintext)
        // Prepend IV so it can be recovered on decrypt: [iv (12 bytes)][ciphertext]
        val out = ByteArray(ivLength + ciphertext.size)
        System.arraycopy(iv, 0, out, 0, ivLength)
        System.arraycopy(ciphertext, 0, out, ivLength, ciphertext.size)
        return out
    }

    private fun decrypt(blob: ByteArray): ByteArray {
        if (blob.size < ivLength) throw IllegalArgumentException("Blob too short for IV")
        val iv = ByteArray(ivLength)
        System.arraycopy(blob, 0, iv, 0, ivLength)
        val ciphertext = ByteArray(blob.size - ivLength)
        System.arraycopy(blob, ivLength, ciphertext, 0, ciphertext.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val spec = GCMParameterSpec(tagLengthBits, iv)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
        return cipher.doFinal(ciphertext)
    }

    // ---------- serialization (minimal JSON, no external libs) ----------

    private fun ticketToJson(ticket: Ticket): String {
        val caps = ticket.capabilities.entries.joinToString(",") { "\"${it.key}\":${it.value}" }
        val limits = "\"deviceLimit\":${ticket.limits.deviceLimit},\"userLimit\":${ticket.limits.userLimit}"
        val freezeAt = ticket.freezeAt?.let { "\"freezeAt\":\"$it\"" } ?: "\"freezeAt\":null"
        return """{"v":${ticket.v},"kid":"${ticket.kid}","bid":"${ticket.bid}","planId":"${ticket.planId}","planVersion":${ticket.planVersion},"state":"${ticket.state}","capabilities":{$caps},"limits":{$limits},"issuedAt":"${ticket.issuedAt}","validUntil":"${ticket.validUntil}","mustSyncBefore":"${ticket.mustSyncBefore}",$freezeAt,"nonce":"${ticket.nonce}"}"""
    }

    private fun jsonToTicket(json: String): Ticket {
        // Minimal hand-rolled parser sufficient for the ticket format we produce.
        fun str(key: String): String {
            val pattern = "\"$key\":\"([^\"]*)\"".toRegex()
            return pattern.find(json)!!.groups[1]!!.value
        }
        fun num(key: String): Int {
            val pattern = "\"$key\":(-?\\d+)".toRegex()
            return pattern.find(json)!!.groups[1]!!.value.toInt()
        }
        fun bool(key: String): Boolean {
            val pattern = "\"$key\":(true|false)".toRegex()
            return pattern.find(json)!!.groups[1]!!.value == "true"
        }

        val capabilities = mutableMapOf<String, Boolean>()
        // Extract capabilities block
        val capRegex = "\"capabilities\":\\{([^}]*)\\}".toRegex()
        val capsMatch = capRegex.find(json)
        if (capsMatch != null) {
            for (pair in capsMatch.groups[1]!!.value.split(",")) {
                val kv = pair.split(":")
                if (kv.size == 2) {
                    val k = kv[0].trim().removeSurrounding("\"")
                    val v = kv[1].trim() == "true"
                    capabilities[k] = v
                }
            }
        }

        val limitsStr = "\"limits\":\\{([^}]*)\\}".toRegex().find(json)!!
        val deviceLimit = "\"deviceLimit\":(\\d+)".toRegex().find(limitsStr.value)!!.groups[1]!!.value.toInt()
        val userLimit = "\"userLimit\":(\\d+)".toRegex().find(limitsStr.value)!!.groups[1]!!.value.toInt()

        val freezeAtRaw = "\"freezeAt\":\"([^\"]*)\"".toRegex().find(json)
        val freezeAt = freezeAtRaw?.groups[1]?.value

        return Ticket(
            v = num("v"),
            kid = str("kid"),
            bid = str("bid"),
            planId = str("planId"),
            planVersion = num("planVersion"),
            state = com.example.androidkit.model.TicketState.valueOf(str("state")),
            capabilities = capabilities,
            limits = com.example.androidkit.model.TicketLimits(deviceLimit, userLimit),
            issuedAt = str("issuedAt"),
            validUntil = str("validUntil"),
            mustSyncBefore = str("mustSyncBefore"),
            freezeAt = freezeAt,
            nonce = str("nonce"),
            signature = ByteArray(0),
            signingPayload = ByteArray(0)
        )
    }

    private companion object {
        fun generateAesKey(): SecretKey {
            return KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        }
    }
}

/** A single cached ticket entry with its encrypted blob and expiry. */
data class CacheEntry(
    val ticket: Ticket,
    val encryptedBlob: ByteArray,
    val expiresAtMs: Long
)



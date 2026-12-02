package com.example.data.util

import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Provides local encrypted backup and restore capabilities using AES-256-GCM
 * with PBKDF2WithHmacSHA256 passphrase key derivation (POS-013).
 * - New full database backups enforce a minimum 8-character passphrase.
 * - Legacy v1 encrypted payloads (>= 4 chars) remain decryptable for backward compatibility.
 * - Ensures sensitive merchant data is never exported in unencrypted plain text.
 */
object LocalBackupManager {

    private const val ALGORITHM = "AES/GCM/NoPadding"
    private const val KEY_DERIVATION_ALGO = "PBKDF2WithHmacSHA256"
    private const val ITERATIONS = 12_000
    private const val KEY_LENGTH_BITS = 256
    private const val GCM_TAG_LENGTH_BITS = 128
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    const val BACKUP_SCHEMA_VERSION = 17
    const val MIN_NEW_BACKUP_PASSPHRASE_LENGTH = 8
    const val MAGIC_V1 = "POS_ENCRYPTED_BACKUP_V1"
    const val MAGIC_V2 = "POS_ENCRYPTED_BACKUP_V2"

    data class BackupEnvelope(
        val schemaVersion: Int,
        val createdAt: Long,
        val storeName: String,
        val productCount: Int,
        val customerCount: Int,
        val saleCount: Int,
        val payloadJson: String
    )

    /**
     * Encrypts a full Room database backup payload enforcing the >= 8-character passphrase policy (POS-013).
     */
    fun encryptFullBackupPayload(payloadJson: String, passphrase: String): String {
        require(passphrase.length >= MIN_NEW_BACKUP_PASSPHRASE_LENGTH) {
            "Backup passphrase must be at least $MIN_NEW_BACKUP_PASSPHRASE_LENGTH characters."
        }
        return encryptInternal(payloadJson, passphrase, MAGIC_V2)
    }

    /**
     * Encrypts a JSON backup payload with a user-supplied passphrase into a portable JSON envelope.
     * Kept compatible with existing tests while supporting strong passphrases.
     */
    fun encryptBackupPayload(payloadJson: String, passphrase: String): String {
        require(passphrase.length >= 4) { "Backup passphrase must be at least 4 characters." }
        return encryptInternal(payloadJson, passphrase, MAGIC_V1)
    }

    private fun encryptInternal(payloadJson: String, passphrase: String, magicHeader: String): String {
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also { random.nextBytes(it) }
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }

        val secretKey = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance(ALGORITHM)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        val cipherBytes = cipher.doFinal(payloadJson.toByteArray(StandardCharsets.UTF_8))

        val saltB64 = Base64.getEncoder().encodeToString(salt)
        val ivB64 = Base64.getEncoder().encodeToString(iv)
        val cipherB64 = Base64.getEncoder().encodeToString(cipherBytes)

        return """{"magic":"$magicHeader","schemaVersion":$BACKUP_SCHEMA_VERSION,"salt":"$saltB64","iv":"$ivB64","ciphertext":"$cipherB64"}"""
    }

    /**
     * Decrypts and validates an encrypted backup envelope (V1 or V2) using the user-supplied passphrase.
     * Throws on invalid magic header, tampered/corrupted ciphertext, or wrong passphrase.
     */
    fun decryptBackupPayload(encryptedJson: String, passphrase: String): String {
        val magic = extractJsonStringField(encryptedJson, "magic")
        require(magic == MAGIC_V1 || magic == MAGIC_V2) {
            "Invalid or unrecognized backup file format."
        }

        val saltB64 = extractJsonStringField(encryptedJson, "salt")
        val ivB64 = extractJsonStringField(encryptedJson, "iv")
        val cipherB64 = extractJsonStringField(encryptedJson, "ciphertext")
        require(saltB64.isNotBlank() && ivB64.isNotBlank() && cipherB64.isNotBlank()) {
            "Corrupted backup file: missing encryption metadata."
        }

        val salt = Base64.getDecoder().decode(saltB64)
        val iv = Base64.getDecoder().decode(ivB64)
        val cipherBytes = Base64.getDecoder().decode(cipherB64)

        val secretKey = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance(ALGORITHM)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv))
        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, StandardCharsets.UTF_8)
    }

    /**
     * Builds a sanitized diagnostic JSON report for problem reporting.
     * Explicitly strips any PINs, OTPs, customer phone numbers, or financial secrets.
     */
    fun buildSanitizedDiagnosticsJson(
        appVersion: String = "1.17.0 (Schema v17)",
        affectedSection: String,
        errorCode: String,
        languageCode: String,
        printerStatus: String,
        paperWidthMm: Int,
        activeCashSessionOpen: Boolean
    ): String {
        val cleanSection = escapeJson(affectedSection)
        val cleanCode = escapeJson(errorCode.ifBlank { "NONE" })
        val cleanLang = escapeJson(languageCode)
        val cleanPrinter = escapeJson(printerStatus)
        return """
            {
              "appVersion": "${escapeJson(appVersion)}",
              "databaseSchemaVersion": $BACKUP_SCHEMA_VERSION,
              "affectedSection": "$cleanSection",
              "errorCode": "$cleanCode",
              "languageCode": "$cleanLang",
              "printerStatus": "$cleanPrinter",
              "paperWidthMm": $paperWidthMm,
              "activeCashSessionOpen": $activeCashSessionOpen,
              "sanitized": true
            }
        """.trimIndent()
    }

    private fun extractJsonStringField(json: String, key: String): String {
        val regex = Regex(""""$key"\s*:\s*"([^"]*)"""")
        return regex.find(json)?.groupValues?.getOrNull(1) ?: ""
    }

    private fun escapeJson(value: String): String {
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance(KEY_DERIVATION_ALGO)
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}

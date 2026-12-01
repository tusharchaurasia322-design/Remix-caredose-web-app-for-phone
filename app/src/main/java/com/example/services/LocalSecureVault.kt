package com.example.services

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class PinHashRecord(
    val saltBase64: String,
    val hashBase64: String
)

/**
 * Hardware-backed Android Keystore AES-256-GCM vault + PBKDF2-HMAC-SHA256 PIN verifier.
 * Safely degrades in pure-JVM unit tests where AndroidKeyStore provider is unavailable.
 */
object LocalSecureVault {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val MASTER_ALIAS = "caredose_vault_master_v1"
    private const val VAULT_PREFIX = "vault_v1:"
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 120_000
    private const val PBKDF2_BITS = 256

    @Volatile
    private var jvmFallbackKey: SecretKey? = null

    private fun encodeB64(bytes: ByteArray): String = try {
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: RuntimeException) {
        java.util.Base64.getEncoder().encodeToString(bytes)
    }

    private fun decodeB64(str: String): ByteArray = try {
        Base64.decode(str.trim(), Base64.DEFAULT)
    } catch (_: RuntimeException) {
        java.util.Base64.getDecoder().decode(str.trim())
    }

    fun isHardwareKeystoreAvailable(): Boolean {
        return runCatching {
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER)
            ks.load(null)
            true
        }.getOrDefault(false)
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keystoreKey = runCatching {
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            val existing = (ks.getEntry(MASTER_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
            if (existing != null) return@runCatching existing

            val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
            val specBuilder = KeyGenParameterSpec.Builder(
                MASTER_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // StrongBox optional: fall back cleanly to TEE if unsupported
                runCatching { specBuilder.setIsStrongBoxBacked(false) }
            }
            kg.init(specBuilder.build())
            kg.generateKey()
        }.getOrNull()

        if (keystoreKey != null) return keystoreKey

        return jvmFallbackKey ?: synchronized(this) {
            jvmFallbackKey ?: ByteArray(32).also { SecureRandom().nextBytes(it) }
                .let { SecretKeySpec(it, "AES") }
                .also { jvmFallbackKey = it }
        }
    }

    fun sealString(plaintext: String): String {
        if (plaintext.isEmpty()) return ""
        if (plaintext.startsWith(VAULT_PREFIX)) return plaintext
        val key = getOrCreateMasterKey()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return "$VAULT_PREFIX${encodeB64(iv)}:${encodeB64(ciphertext)}"
    }

    fun unsealString(stored: String?): String? {
        if (stored.isNullOrBlank()) return null
        if (!stored.startsWith(VAULT_PREFIX)) {
            // Transparent legacy migration: plaintext stored before Keystore sealing
            return stored
        }
        val parts = stored.removePrefix(VAULT_PREFIX).split(":", limit = 2)
        if (parts.size != 2) return null
        return runCatching {
            val key = getOrCreateMasterKey()
            val iv = decodeB64(parts[0])
            val cipherBytes = decodeB64(parts[1])
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        }.getOrNull()
    }

    fun isSealedValue(value: String?): Boolean = value?.startsWith(VAULT_PREFIX) == true

    fun destroyMasterKey() {
        runCatching {
            val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            if (ks.containsAlias(MASTER_ALIAS)) {
                ks.deleteEntry(MASTER_ALIAS)
            }
        }
        jvmFallbackKey = null
    }

    fun hashPin(pin: String, existingSaltBase64: String? = null): PinHashRecord {
        val salt = if (!existingSaltBase64.isNullOrBlank()) {
            decodeB64(existingSaltBase64)
        } else {
            ByteArray(16).also { SecureRandom().nextBytes(it) }
        }
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(pin.toCharArray(), salt, PBKDF2_ITERATIONS, PBKDF2_BITS)
        val derived = factory.generateSecret(spec).encoded
        return PinHashRecord(
            saltBase64 = encodeB64(salt),
            hashBase64 = encodeB64(derived)
        )
    }

    fun verifyPin(candidatePin: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (candidatePin.isBlank() || saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
        return runCatching {
            val computed = hashPin(candidatePin, saltBase64)
            val a = decodeB64(computed.hashBase64)
            val b = decodeB64(expectedHashBase64)
            MessageDigest.isEqual(a, b)
        }.getOrDefault(false)
    }
}

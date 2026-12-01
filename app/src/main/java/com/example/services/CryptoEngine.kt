package com.example.services

import android.util.Base64
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

data class EncryptedPacket(
    val ivBase64: String,
    val cipherBase64: String
)

object CryptoEngine {
    private const val CURVE = "secp256r1"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private const val HKDF_INFO = "CareDose-E2EE-AES256-GCM-v2"

    fun generateKeyPair(): KeyPair {
        val kpg = KeyPairGenerator.getInstance("EC")
        kpg.initialize(ECGenParameterSpec(CURVE))
        return kpg.generateKeyPair()
    }

    private fun encodeBase64(bytes: ByteArray): String = try {
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: RuntimeException) {
        java.util.Base64.getEncoder().encodeToString(bytes)
    }

    private fun decodeBase64(str: String): ByteArray = try {
        Base64.decode(str.trim(), Base64.DEFAULT)
    } catch (_: RuntimeException) {
        java.util.Base64.getDecoder().decode(str.trim())
    }

    fun exportPublicKeyBase64(publicKey: PublicKey): String =
        encodeBase64(publicKey.encoded)

    fun exportPrivateKeyBase64(privateKey: PrivateKey): String =
        encodeBase64(privateKey.encoded)

    fun importPublicKey(base64: String): PublicKey {
        val bytes = decodeBase64(base64)
        return KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(bytes))
    }

    fun importPrivateKey(base64: String): PrivateKey {
        val bytes = decodeBase64(base64)
        return KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(bytes))
    }

    fun deriveSharedSecret(myPrivateKey: PrivateKey, peerPublicKey: PublicKey): SecretKey {
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(myPrivateKey)
        agreement.doPhase(peerPublicKey, true)
        val sharedBytes = agreement.generateSecret()
        val keyBytes = MessageDigest.getInstance("SHA-256").digest(sharedBytes)
        return SecretKeySpec(keyBytes, "AES")
    }

    /**
     * RFC-5869 HKDF-SHA256 shared-secret derivation with domain separation for v2 channels.
     */
    fun deriveSharedSecretHkdf(
        myPrivateKey: PrivateKey,
        peerPublicKey: PublicKey,
        salt: ByteArray = "CareDose-HKDF-Salt".toByteArray(Charsets.UTF_8),
        info: ByteArray = HKDF_INFO.toByteArray(Charsets.UTF_8)
    ): SecretKey {
        val agreement = KeyAgreement.getInstance("ECDH")
        agreement.init(myPrivateKey)
        agreement.doPhase(peerPublicKey, true)
        val ikm = agreement.generateSecret()

        // Extract: PRK = HMAC-SHA256(salt, ikm)
        val extractMac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(salt, "HmacSHA256"))
        }
        val prk = extractMac.doFinal(ikm)

        // Expand: OKM (32 bytes = T(1)) = HMAC-SHA256(PRK, info || 0x01)
        val expandMac = Mac.getInstance("HmacSHA256").apply {
            init(SecretKeySpec(prk, "HmacSHA256"))
            update(info)
            update(0x01.toByte())
        }
        val okm = expandMac.doFinal().copyOf(32)
        return SecretKeySpec(okm, "AES")
    }

    fun deriveSharedSecretBase64(myPrivateKeyBase64: String, peerPublicKeyBase64: String): String {
        val priv = importPrivateKey(myPrivateKeyBase64)
        val pub = importPublicKey(peerPublicKeyBase64)
        return exportSecretKeyBase64(deriveSharedSecret(priv, pub))
    }

    fun exportSecretKeyBase64(secretKey: SecretKey): String =
        encodeBase64(secretKey.encoded)

    fun importSecretKey(base64: String): SecretKey =
        SecretKeySpec(decodeBase64(base64), "AES")

    fun encryptPayload(sharedKey: SecretKey, jsonPlaintext: String): EncryptedPacket {
        return encryptPayloadWithAad(sharedKey, jsonPlaintext, null)
    }

    fun decryptPayload(sharedKey: SecretKey, ivBase64: String, cipherBase64: String): String {
        return decryptPayloadWithAad(sharedKey, ivBase64, cipherBase64, null)
    }

    fun encryptPayloadWithAad(
        sharedKey: SecretKey,
        jsonPlaintext: String,
        aadText: String?
    ): EncryptedPacket {
        val iv = ByteArray(GCM_IV_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, sharedKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (!aadText.isNullOrEmpty()) {
            cipher.updateAAD(aadText.toByteArray(Charsets.UTF_8))
        }
        val encrypted = cipher.doFinal(jsonPlaintext.toByteArray(Charsets.UTF_8))
        return EncryptedPacket(
            ivBase64 = encodeBase64(iv),
            cipherBase64 = encodeBase64(encrypted)
        )
    }

    fun decryptPayloadWithAad(
        sharedKey: SecretKey,
        ivBase64: String,
        cipherBase64: String,
        aadText: String?
    ): String {
        val iv = decodeBase64(ivBase64)
        val cipherBytes = decodeBase64(cipherBase64)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, sharedKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        if (!aadText.isNullOrEmpty()) {
            cipher.updateAAD(aadText.toByteArray(Charsets.UTF_8))
        }
        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, Charsets.UTF_8)
    }

    fun signData(privateKeyBase64: String, message: String): String {
        val priv = importPrivateKey(privateKeyBase64)
        val sig = Signature.getInstance("SHA256withECDSA").apply {
            initSign(priv)
            update(message.toByteArray(Charsets.UTF_8))
        }.sign()
        return encodeBase64(sig)
    }

    fun verifySignature(publicKeyBase64: String, message: String, signatureBase64: String): Boolean {
        return runCatching {
            val pub = importPublicKey(publicKeyBase64)
            val sigBytes = decodeBase64(signatureBase64)
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(pub)
                update(message.toByteArray(Charsets.UTF_8))
                verify(sigBytes)
            }
        }.getOrDefault(false)
    }

    fun constantTimeEquals(a: String?, b: String?): Boolean {
        if (a == null || b == null) return false
        return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
    }

    fun get6DigitVerificationCode(publicKeyStr: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(publicKeyStr.toByteArray(Charsets.UTF_8))
        val b0 = digest[0].toInt() and 0xFF
        val b1 = digest[1].toInt() and 0xFF
        val b2 = digest[2].toInt() and 0xFF
        val num = ((b0 shl 16) or (b1 shl 8) or b2) % 1_000_000
        return num.toString().padStart(6, '0')
    }

    fun get6DigitVerificationCode(publicKeyA: String, publicKeyB: String): String {
        val canonical = listOf(publicKeyA.trim(), publicKeyB.trim()).sorted().joinToString("|")
        return get6DigitVerificationCode(canonical)
    }

    fun getFingerprint(publicKeyStr: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(publicKeyStr.toByteArray(Charsets.UTF_8))
        return digest.take(4).joinToString(":") { byte ->
            (byte.toInt() and 0xFF).toString(16).padStart(2, '0').uppercase()
        }
    }

    data class CryptoSelfTestResult(
        val passed: Boolean,
        val sasCode: String,
        val ciphertextPreview: String,
        val decryptedText: String
    )

    fun runSelfTest(payload: String): CryptoSelfTestResult {
        val alice = generateKeyPair()
        val bob = generateKeyPair()
        val alicePubB64 = exportPublicKeyBase64(alice.public)
        val alicePrivB64 = exportPrivateKeyBase64(alice.private)
        val bobPubB64 = exportPublicKeyBase64(bob.public)
        val bobPubDecoded = importPublicKey(bobPubB64)
        val alicePubDecoded = importPublicKey(alicePubB64)

        val aliceShared = deriveSharedSecretHkdf(alice.private, bobPubDecoded)
        val bobShared = deriveSharedSecretHkdf(bob.private, alicePubDecoded)

        val aad = "CareDose:SelfTest"
        val encrypted = encryptPayloadWithAad(aliceShared, payload, aad)
        val decrypted = decryptPayloadWithAad(bobShared, encrypted.ivBase64, encrypted.cipherBase64, aad)
        val sig = signData(alicePrivB64, payload)
        val sigValid = verifySignature(alicePubB64, payload, sig)
        val sas = get6DigitVerificationCode(alicePubB64)

        return CryptoSelfTestResult(
            passed = decrypted == payload && sigValid,
            sasCode = sas,
            ciphertextPreview = encrypted.cipherBase64.take(28) + "...",
            decryptedText = decrypted
        )
    }
}

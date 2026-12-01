package com.example.services

import com.example.data.model.DecodedJoinProfile
import com.example.data.model.Medicine
import com.example.data.model.MyProfile
import com.example.data.model.PatientProfile
import com.example.data.model.QrSharePreferences
import com.example.data.model.SharedMedicineSummary
import com.example.data.model.UserRole
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

data class ProfileQrPayload(
    val url: String,
    val wasCompressed: Boolean = false,
    val medicinesDropped: Boolean = false
)

object ProfileQrCodec {
    const val DEFAULT_WEB_ORIGIN = "https://caredose.ai.studio"
    const val MAX_QR_URL_CHARS = 1400
    private const val GZIP_PREFIX = "z_"

    const val MAX_QR_AGE_MS = 24L * 3600_000L

    fun encodeProfileQr(
        profile: MyProfile,
        linkedPatient: PatientProfile?,
        medicines: List<Medicine>,
        sharePrefs: QrSharePreferences,
        publicKeyBase64: String,
        sasCode: String,
        origin: String = DEFAULT_WEB_ORIGIN,
        maxQrLength: Int = MAX_QR_URL_CHARS,
        ownerFirebaseUid: String? = null,
        privateKeyBase64: String? = null,
        issuedAtMs: Long = System.currentTimeMillis()
    ): ProfileQrPayload {
        val normalizedOrigin = origin.trimEnd('/')

        fun buildJson(includeMeds: Boolean): String {
            val fields = linkedMapOf<String, Any?>()
            fields["v"] = 1
            fields["role"] = profile.role.name
            fields["id"] = profile.profileId
            if (!ownerFirebaseUid.isNullOrBlank()) {
                fields["uid"] = ownerFirebaseUid
            }

            val resolvedName = profile.name.ifBlank { linkedPatient?.name.orEmpty() }
            if (sharePrefs.includeName && resolvedName.isNotBlank()) {
                fields["name"] = resolvedName
            }

            val resolvedAge = profile.age ?: linkedPatient?.age
            if (sharePrefs.includeAge && resolvedAge != null) {
                fields["age"] = resolvedAge
            } else if (sharePrefs.includeAge && !profile.dob.isNullOrBlank()) {
                fields["dob"] = profile.dob
            }

            val resolvedPhone = profile.phone ?: linkedPatient?.phone
            if (sharePrefs.includePhone && !resolvedPhone.isNullOrBlank()) {
                fields["phone"] = resolvedPhone
            }

            val resolvedCondition = profile.condition ?: linkedPatient?.condition
            if (sharePrefs.includeCondition && !resolvedCondition.isNullOrBlank()) {
                fields["condition"] = resolvedCondition
            }

            if (profile.role == UserRole.GUARDIAN && !profile.relationship.isNullOrBlank()) {
                fields["rel"] = profile.relationship
            }

            val resolvedDisabilities = profile.disabilities.ifEmpty { linkedPatient?.disabilities.orEmpty() }
            val resolvedOther = profile.disabilityOther ?: linkedPatient?.disabilityOther
            if (sharePrefs.includeDisability && resolvedDisabilities.isNotEmpty()) {
                fields["dis"] = resolvedDisabilities
                if (!resolvedOther.isNullOrBlank()) {
                    fields["disOther"] = resolvedOther
                }
            }

            // Never include medicine photos in QR payloads
            if (includeMeds && sharePrefs.includeMedicines && profile.role == UserRole.PATIENT && medicines.isNotEmpty()) {
                fields["meds"] = medicines.map { med ->
                    linkedMapOf<String, Any?>(
                        "n" to med.name,
                        "d" to med.dosage,
                        "t" to med.scheduledTimes
                    ).apply {
                        if (!med.pillColor.isNullOrBlank()) put("c", med.pillColor)
                        if (med.instructions.isNotBlank()) put("i", med.instructions)
                    }
                }
            }

            if (publicKeyBase64.isNotBlank()) {
                fields["pk"] = publicKeyBase64
            }
            if (sasCode.isNotBlank() && sasCode != "------") {
                fields["sas"] = sasCode
            }
            fields["ts"] = issuedAtMs
            if (!privateKeyBase64.isNullOrBlank() && publicKeyBase64.isNotBlank()) {
                val canonicalDigestInput = canonicalSigningPayload(
                    profileId = profile.profileId,
                    role = profile.role.name,
                    publicKey = publicKeyBase64,
                    issuedAtMs = issuedAtMs,
                    ownerUid = ownerFirebaseUid
                )
                runCatching {
                    CryptoEngine.signData(privateKeyBase64, canonicalDigestInput)
                }.getOrNull()?.let { sig ->
                    fields["sig"] = sig
                }
            }

            return toJsonString(fields)
        }

        val rawJson = buildJson(includeMeds = true)
        val rawToken = base64UrlEncode(rawJson.toByteArray(StandardCharsets.UTF_8))
        val rawUrl = "$normalizedOrigin/#/join?d=$rawToken"
        if (rawUrl.length <= maxQrLength) {
            return ProfileQrPayload(url = rawUrl, wasCompressed = false, medicinesDropped = false)
        }

        val compressedToken = GZIP_PREFIX + base64UrlEncode(gzipCompress(rawJson))
        val compressedUrl = "$normalizedOrigin/#/join?d=$compressedToken"
        if (compressedUrl.length <= maxQrLength) {
            return ProfileQrPayload(url = compressedUrl, wasCompressed = true, medicinesDropped = false)
        }

        // Still too large for scannable QR density: drop medicines list and notify user
        val strippedJson = buildJson(includeMeds = false)
        val strippedRawUrl = "$normalizedOrigin/#/join?d=${base64UrlEncode(strippedJson.toByteArray(StandardCharsets.UTF_8))}"
        if (strippedRawUrl.length <= maxQrLength) {
            return ProfileQrPayload(url = strippedRawUrl, wasCompressed = false, medicinesDropped = true)
        }

        val strippedCompressedUrl = "$normalizedOrigin/#/join?d=$GZIP_PREFIX${base64UrlEncode(gzipCompress(strippedJson))}"
        return ProfileQrPayload(url = strippedCompressedUrl, wasCompressed = true, medicinesDropped = true)
    }

    @Suppress("UNCHECKED_CAST")
    fun decodeJoinUrl(input: String?): DecodedJoinProfile? {
        if (input.isNullOrBlank()) return null
        val token = extractToken(input.trim()) ?: return null
        return runCatching {
            val jsonStr = if (token.startsWith(GZIP_PREFIX)) {
                val compressedBytes = base64UrlDecode(token.removePrefix(GZIP_PREFIX))
                gzipDecompress(compressedBytes)
            } else {
                String(base64UrlDecode(token), StandardCharsets.UTF_8)
            }
            val obj = JsonMiniParser(jsonStr).parseObject()
            val role = runCatching {
                UserRole.valueOf((obj["role"] as? String).orEmpty().ifBlank { "PATIENT" })
            }.getOrDefault(UserRole.PATIENT)

            val disabilities = (obj["dis"] as? List<*>)
                ?.mapNotNull { it as? String }
                ?.filter { it.isNotBlank() }
                .orEmpty()

            val meds = (obj["meds"] as? List<*>)
                ?.mapNotNull { item ->
                    val m = item as? Map<String, Any?> ?: return@mapNotNull null
                    val name = (m["n"] as? String).orEmpty()
                    if (name.isBlank()) return@mapNotNull null
                    val times = (m["t"] as? List<*>)
                        ?.mapNotNull { it as? String }
                        ?.filter { it.isNotBlank() }
                        .orEmpty()
                    SharedMedicineSummary(
                        name = name,
                        dosage = (m["d"] as? String).orEmpty(),
                        scheduledTimes = times,
                        pillColor = (m["c"] as? String)?.ifBlank { null },
                        instructions = (m["i"] as? String).orEmpty()
                    )
                }.orEmpty()

            val parsedProfileId = SecuritySanitizer.sanitizeTextInput(obj["id"] as? String, 128)
            val parsedPk = (obj["pk"] as? String)?.ifBlank { null }
            val parsedUid = (obj["uid"] as? String)?.ifBlank { null }
            val parsedTs = (obj["ts"] as? Number)?.toLong()
            val parsedSig = (obj["sig"] as? String)?.ifBlank { null }
            val isExpired = parsedTs != null && (System.currentTimeMillis() - parsedTs) > MAX_QR_AGE_MS
            val sigVerified = if (!parsedSig.isNullOrBlank() && !parsedPk.isNullOrBlank() && parsedTs != null) {
                val canonical = canonicalSigningPayload(
                    profileId = parsedProfileId,
                    role = role.name,
                    publicKey = parsedPk,
                    issuedAtMs = parsedTs,
                    ownerUid = parsedUid
                )
                CryptoEngine.verifySignature(parsedPk, canonical, parsedSig)
            } else {
                false
            }

            DecodedJoinProfile(
                version = (obj["v"] as? Number)?.toInt() ?: 1,
                role = role,
                profileId = parsedProfileId,
                name = (obj["name"] as? String)?.let { SecuritySanitizer.sanitizeTextInput(it, 80).ifBlank { null } },
                age = (obj["age"] as? Number)?.toInt(),
                phone = (obj["phone"] as? String)?.let { SecuritySanitizer.sanitizeTextInput(it, 32).ifBlank { null } },
                condition = (obj["condition"] as? String)?.let { SecuritySanitizer.sanitizeTextInput(it, 120).ifBlank { null } },
                disabilities = disabilities,
                disabilityOther = (obj["disOther"] as? String)?.let { SecuritySanitizer.sanitizeTextInput(it, 80).ifBlank { null } },
                relationship = (obj["rel"] as? String)?.let { SecuritySanitizer.sanitizeTextInput(it, 48).ifBlank { null } },
                medicines = meds,
                publicKey = parsedPk,
                sasCode = (obj["sas"] as? String)?.ifBlank { null },
                ownerUid = parsedUid,
                signatureVerified = sigVerified,
                issuedAtMs = parsedTs,
                isExpired = isExpired
            )
        }.getOrNull()
    }

    private fun canonicalSigningPayload(
        profileId: String,
        role: String,
        publicKey: String,
        issuedAtMs: Long,
        ownerUid: String?
    ): String {
        return listOf(profileId, role, publicKey, issuedAtMs.toString(), ownerUid.orEmpty()).joinToString("|")
    }

    fun isCareDoseJoinLink(input: String?): Boolean {
        if (input.isNullOrBlank()) return false
        val trimmed = input.trim()
        val hasRoute = trimmed.contains("#/join?d=", ignoreCase = true) ||
            trimmed.contains("caredose://join?d=", ignoreCase = true) ||
            trimmed.contains("/join?d=", ignoreCase = true)
        return hasRoute && decodeJoinUrl(trimmed) != null
    }

    fun decodeStrictJoinLink(input: String?): DecodedJoinProfile? {
        if (!isCareDoseJoinLink(input)) return null
        return decodeJoinUrl(input)
    }

    private fun extractToken(input: String): String? {
        val markerIdx = input.indexOf("?d=")
        if (markerIdx >= 0) {
            return input.substring(markerIdx + 3).substringBefore("&")
        }
        val ampIdx = input.indexOf("&d=")
        if (ampIdx >= 0) {
            return input.substring(ampIdx + 3).substringBefore("&")
        }
        return null
    }

    private fun gzipCompress(text: String): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { gzip ->
            gzip.write(text.toByteArray(StandardCharsets.UTF_8))
        }
        return bos.toByteArray()
    }

    private fun gzipDecompress(bytes: ByteArray): String {
        GZIPInputStream(ByteArrayInputStream(bytes)).use { gzip ->
            return String(gzip.readBytes(), StandardCharsets.UTF_8)
        }
    }

    // --- Pure Kotlin RFC-4648 Base64URL (works across Android API >= 24 & pure JVM unit tests) ---

    private const val B64URL_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    private fun base64UrlEncode(input: ByteArray): String {
        val out = StringBuilder((input.size * 4 + 2) / 3)
        var i = 0
        while (i < input.size) {
            val b0 = input[i++].toInt() and 0xFF
            val hasB1 = i < input.size
            val b1 = if (hasB1) input[i++].toInt() and 0xFF else 0
            val hasB2 = i < input.size
            val b2 = if (hasB2) input[i++].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            out.append(B64URL_ALPHABET[(triple ushr 18) and 0x3F])
            out.append(B64URL_ALPHABET[(triple ushr 12) and 0x3F])
            if (hasB1) out.append(B64URL_ALPHABET[(triple ushr 6) and 0x3F])
            if (hasB2) out.append(B64URL_ALPHABET[triple and 0x3F])
        }
        return out.toString()
    }

    private fun base64UrlDecode(text: String): ByteArray {
        val clean = text.trimEnd('=')
        val out = ByteArrayOutputStream((clean.length * 3) / 4)
        var buffer = 0
        var bitsCollected = 0
        for (ch in clean) {
            val value = when (ch) {
                in 'A'..'Z' -> ch - 'A'
                in 'a'..'z' -> ch - 'a' + 26
                in '0'..'9' -> ch - '0' + 52
                '-', '+' -> 62
                '_', '/' -> 63
                else -> continue
            }
            buffer = (buffer shl 6) or value
            bitsCollected += 6
            if (bitsCollected >= 8) {
                bitsCollected -= 8
                out.write((buffer ushr bitsCollected) and 0xFF)
            }
        }
        return out.toByteArray()
    }

    // --- Pure Kotlin RFC-8259 JSON serializer & parser ---

    private fun toJsonString(value: Any?): String = when (value) {
        null -> "null"
        is Boolean, is Number -> value.toString()
        is String -> buildString {
            append('"')
            for (ch in value) {
                when (ch) {
                    '"' -> append("\\\"")
                    '\\' -> append("\\\\")
                    '\b' -> append("\\b")
                    '\u000C' -> append("\\f")
                    '\n' -> append("\\n")
                    '\r' -> append("\\r")
                    '\t' -> append("\\t")
                    else -> if (ch.code < 0x20) {
                        append("\\u%04x".format(ch.code))
                    } else {
                        append(ch)
                    }
                }
            }
            append('"')
        }
        is Map<*, *> -> value.entries.joinToString(prefix = "{", postfix = "}", separator = ",") { (k, v) ->
            "${toJsonString(k.toString())}:${toJsonString(v)}"
        }
        is Iterable<*> -> value.joinToString(prefix = "[", postfix = "]", separator = ",") { item ->
            toJsonString(item)
        }
        else -> toJsonString(value.toString())
    }

    private class JsonMiniParser(private val src: String) {
        private var pos = 0

        fun parseObject(): Map<String, Any?> {
            skipWhitespace()
            expect('{')
            val map = linkedMapOf<String, Any?>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return map
            }
            while (true) {
                skipWhitespace()
                val key = parseString()
                skipWhitespace()
                expect(':')
                skipWhitespace()
                map[key] = parseValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> error("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            expect('[')
            val list = mutableListOf<Any?>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return list
            }
            while (true) {
                skipWhitespace()
                list.add(parseValue())
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> error("Expected ',' or ']' at $pos")
                }
            }
        }

        private fun parseValue(): Any? {
            skipWhitespace()
            return when (val ch = peek()) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> {
                    if (src.startsWith("true", pos)) {
                        pos += 4
                        true
                    } else error("Invalid literal at $pos")
                }
                'f' -> {
                    if (src.startsWith("false", pos)) {
                        pos += 5
                        false
                    } else error("Invalid literal at $pos")
                }
                'n' -> {
                    if (src.startsWith("null", pos)) {
                        pos += 4
                        null
                    } else error("Invalid literal at $pos")
                }
                '-', in '0'..'9' -> parseNumber()
                else -> error("Unexpected char '$ch' at $pos")
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= src.length) error("Unterminated escape")
                        when (val esc = src[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                val hex = src.substring(pos, pos + 4)
                                pos += 4
                                sb.append(hex.toInt(16).toChar())
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            error("Unterminated JSON string")
        }

        private fun parseNumber(): Number {
            val start = pos
            if (peek() == '-') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            var isFloat = false
            if (pos < src.length && src[pos] == '.') {
                isFloat = true
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val token = src.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'

        private fun expect(expected: Char) {
            if (pos >= src.length || src[pos] != expected) {
                error("Expected '$expected' at $pos")
            }
            pos++
        }
    }
}

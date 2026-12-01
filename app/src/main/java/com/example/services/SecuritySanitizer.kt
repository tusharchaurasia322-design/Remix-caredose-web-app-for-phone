package com.example.services

import java.io.File

data class RedactionResult(
    val sanitizedText: String,
    val redactedCount: Int,
    val redactedCategories: List<String>
)

object SecuritySanitizer {

    private val emailRegex = Regex("[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}")
    // 10-12 digit Indian/international phone numbers or 12-digit ID numbers (keep short doses/times like 500, 8:30 untouched)
    private val phoneOrLongIdRegex = Regex("(?<!\\d)(?:\\+?\\d{1,3}[\\s\\-]?)?(?:\\d[\\s\\-]?){10,13}(?!\\d)")
    private val pinOtpMentionRegex = Regex("(?i)\\b(pin|otp|password|passcode|aadhaar|aadhar|pan)\\s*(?:is|=|:)?\\s*[a-zA-Z0-9]{4,12}\\b")
    private val controlCharsRegex = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]")

    fun sanitizeTextInput(raw: String?, maxLength: Int = 240): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .replace(controlCharsRegex, "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(maxLength)
    }

    fun redactSensitiveForCloudNlp(raw: String): RedactionResult {
        var text = sanitizeTextInput(raw, maxLength = 500)
        var count = 0
        val categories = linkedSetOf<String>()

        text = emailRegex.replace(text) {
            count++
            categories.add("Email")
            "[REDACTED_EMAIL]"
        }
        text = pinOtpMentionRegex.replace(text) {
            count++
            categories.add("Credential/ID")
            "[REDACTED_ID]"
        }
        text = phoneOrLongIdRegex.replace(text) { match ->
            // Do not redact if it somehow looks like an explicit dosage list unless 10+ digits
            val digitsOnly = match.value.count { it.isDigit() }
            if (digitsOnly >= 10) {
                count++
                categories.add("Phone/ID")
                "[REDACTED_NUMBER]"
            } else {
                match.value
            }
        }

        return RedactionResult(
            sanitizedText = text,
            redactedCount = count,
            redactedCategories = categories.toList()
        )
    }

    fun isSafeInternalFile(baseDir: File, candidatePath: String?): Boolean {
        if (candidatePath.isNullOrBlank()) return false
        return runCatching {
            val baseCanonical = baseDir.canonicalFile
            val targetCanonical = File(candidatePath).canonicalFile
            val basePrefix = baseCanonical.path.let {
                if (it.endsWith(File.separator)) it else "$it${File.separator}"
            }
            targetCanonical.path.startsWith(basePrefix)
        }.getOrDefault(false)
    }

    fun isAllowedJoinUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val trimmed = url.trim()
        if (trimmed.length > 4096) return false
        val lower = trimmed.lowercase()
        val hasSafeScheme = lower.startsWith("caredose://") || lower.startsWith("https://")
        if (!hasSafeScheme) return false
        return lower.startsWith("caredose://join") ||
            lower.startsWith("https://caredose.ai.studio") ||
            lower.contains("#/join?d=") ||
            lower.contains("/join?d=")
    }
}

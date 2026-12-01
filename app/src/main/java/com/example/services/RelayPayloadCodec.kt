package com.example.services

import com.example.data.model.AlertType
import com.example.data.model.GuardianActionType
import java.io.ByteArrayOutputStream

/**
 * Pure Kotlin JSON codec for encrypted relay inner payloads (works on Android & JVM tests).
 * All fields encoded here stay strictly inside AES-256-GCM ciphertext; never written in plaintext to Firestore.
 */
object RelayPayloadCodec {

    data class EncryptedPairMeta(
        val guardianName: String,
        val guardianPhone: String? = null,
        val guardianRelationship: String = "Caregiver",
        val guardianProfileId: String = ""
    )

    sealed class DecryptedRelayEnvelope {
        data class AlertPacket(
            val alertId: String,
            val patientId: String,
            val patientName: String,
            val patientPhone: String? = null,
            val medicineName: String? = null,
            val dosage: String? = null,
            val scheduledTimeText: String? = null,
            val alertType: AlertType,
            val doseEventId: String? = null,
            val details: String,
            val timestamp: Long
        ) : DecryptedRelayEnvelope()

        data class ReceiptPacket(
            val alertId: String,
            val receivedAt: Long,
            val guardianName: String
        ) : DecryptedRelayEnvelope()

        data class AckPacket(
            val alertId: String,
            val doseEventId: String? = null,
            val action: GuardianActionType,
            val guardianId: String,
            val guardianName: String,
            val ackAt: Long
        ) : DecryptedRelayEnvelope()
    }

    fun encodePairMeta(meta: EncryptedPairMeta): String {
        val map = linkedMapOf<String, Any?>(
            "kind" to "PAIR_META",
            "name" to meta.guardianName,
            "rel" to meta.guardianRelationship,
            "profileId" to meta.guardianProfileId
        )
        if (!meta.guardianPhone.isNullOrBlank()) {
            map["phone"] = meta.guardianPhone
        }
        return toJson(map)
    }

    fun decodePairMeta(json: String): EncryptedPairMeta? {
        return runCatching {
            val obj = MiniJsonParser(json).parseObject()
            if ((obj["kind"] as? String) != "PAIR_META") return null
            EncryptedPairMeta(
                guardianName = (obj["name"] as? String).orEmpty().ifBlank { "Guardian" },
                guardianPhone = (obj["phone"] as? String)?.ifBlank { null },
                guardianRelationship = (obj["rel"] as? String).orEmpty().ifBlank { "Caregiver" },
                guardianProfileId = (obj["profileId"] as? String).orEmpty()
            )
        }.getOrNull()
    }

    fun encodeAlertPacket(packet: DecryptedRelayEnvelope.AlertPacket): String {
        val map = linkedMapOf<String, Any?>(
            "kind" to "ALERT",
            "alertId" to packet.alertId,
            "patientId" to packet.patientId,
            "patientName" to packet.patientName,
            "alertType" to packet.alertType.name,
            "details" to packet.details,
            "ts" to packet.timestamp
        )
        if (!packet.patientPhone.isNullOrBlank()) map["patientPhone"] = packet.patientPhone
        if (!packet.medicineName.isNullOrBlank()) map["medName"] = packet.medicineName
        if (!packet.dosage.isNullOrBlank()) map["dosage"] = packet.dosage
        if (!packet.scheduledTimeText.isNullOrBlank()) map["sched"] = packet.scheduledTimeText
        if (!packet.doseEventId.isNullOrBlank()) map["doseId"] = packet.doseEventId
        return toJson(map)
    }

    fun encodeReceiptPacket(packet: DecryptedRelayEnvelope.ReceiptPacket): String {
        return toJson(
            linkedMapOf<String, Any?>(
                "kind" to "RECEIPT",
                "alertId" to packet.alertId,
                "receivedAt" to packet.receivedAt,
                "guardianName" to packet.guardianName
            )
        )
    }

    fun encodeAckPacket(packet: DecryptedRelayEnvelope.AckPacket): String {
        val map = linkedMapOf<String, Any?>(
            "kind" to "ACK",
            "alertId" to packet.alertId,
            "action" to packet.action.name,
            "guardianId" to packet.guardianId,
            "guardianName" to packet.guardianName,
            "ackAt" to packet.ackAt
        )
        if (!packet.doseEventId.isNullOrBlank()) map["doseId"] = packet.doseEventId
        return toJson(map)
    }

    fun decodeEnvelope(json: String): DecryptedRelayEnvelope? {
        return runCatching {
            val obj = MiniJsonParser(json).parseObject()
            when (obj["kind"] as? String) {
                "ALERT" -> {
                    val alertId = (obj["alertId"] as? String).orEmpty()
                    val patientId = (obj["patientId"] as? String).orEmpty()
                    if (alertId.isBlank() || patientId.isBlank()) return null
                    val rawType = (obj["alertType"] as? String).orEmpty()
                    val alertType = AlertType.entries.firstOrNull { it.name == rawType } ?: AlertType.MISSED_DOSE
                    DecryptedRelayEnvelope.AlertPacket(
                        alertId = alertId,
                        patientId = patientId,
                        patientName = (obj["patientName"] as? String).orEmpty().ifBlank { "Patient" },
                        patientPhone = (obj["patientPhone"] as? String)?.ifBlank { null },
                        medicineName = (obj["medName"] as? String)?.ifBlank { null },
                        dosage = (obj["dosage"] as? String)?.ifBlank { null },
                        scheduledTimeText = (obj["sched"] as? String)?.ifBlank { null },
                        alertType = alertType,
                        doseEventId = (obj["doseId"] as? String)?.ifBlank { null },
                        details = (obj["details"] as? String).orEmpty(),
                        timestamp = (obj["ts"] as? Number)?.toLong() ?: System.currentTimeMillis()
                    )
                }
                "RECEIPT" -> {
                    val alertId = (obj["alertId"] as? String).orEmpty()
                    if (alertId.isBlank()) return null
                    DecryptedRelayEnvelope.ReceiptPacket(
                        alertId = alertId,
                        receivedAt = (obj["receivedAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                        guardianName = (obj["guardianName"] as? String).orEmpty().ifBlank { "Guardian" }
                    )
                }
                "ACK" -> {
                    val alertId = (obj["alertId"] as? String).orEmpty()
                    if (alertId.isBlank()) return null
                    val rawAction = (obj["action"] as? String).orEmpty()
                    val action = GuardianActionType.entries.firstOrNull { it.name == rawAction }
                        ?: GuardianActionType.ACKNOWLEDGED_ONLY
                    DecryptedRelayEnvelope.AckPacket(
                        alertId = alertId,
                        doseEventId = (obj["doseId"] as? String)?.ifBlank { null },
                        action = action,
                        guardianId = (obj["guardianId"] as? String).orEmpty().ifBlank { "guardian" },
                        guardianName = (obj["guardianName"] as? String).orEmpty().ifBlank { "Guardian" },
                        ackAt = (obj["ackAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
                    )
                }
                else -> null
            }
        }.getOrNull()
    }

    fun sanitizeFirestoreId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
        return if (cleaned.length >= 3) cleaned else "id_${cleaned.padEnd(3, '0')}"
    }

    private fun toJson(value: Any?): String = when (value) {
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
                    else -> if (ch.code < 0x20) append("\\u%04x".format(ch.code)) else append(ch)
                }
            }
            append('"')
        }
        is Map<*, *> -> value.entries.joinToString(prefix = "{", postfix = "}", separator = ",") { (k, v) ->
            "${toJson(k.toString())}:${toJson(v)}"
        }
        is Iterable<*> -> value.joinToString(prefix = "[", postfix = "]", separator = ",") { toJson(it) }
        else -> toJson(value.toString())
    }

    private class MiniJsonParser(private val src: String) {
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
                't' -> if (src.startsWith("true", pos)) { pos += 4; true } else error("Invalid literal")
                'f' -> if (src.startsWith("false", pos)) { pos += 5; false } else error("Invalid literal")
                'n' -> if (src.startsWith("null", pos)) { pos += 4; null } else error("Invalid literal")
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
                        val esc = src[pos++]
                        when (esc) {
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
            error("Unterminated string")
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
            val token = src.substring(start, pos)
            return if (isFloat) token.toDouble() else token.toLong()
        }

        private fun skipWhitespace() {
            while (pos < src.length && src[pos].isWhitespace()) pos++
        }

        private fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'

        private fun expect(expected: Char) {
            if (pos >= src.length || src[pos] != expected) error("Expected '$expected'")
            pos++
        }
    }
}

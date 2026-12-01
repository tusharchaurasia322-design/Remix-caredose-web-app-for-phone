package com.example.services

import android.util.Log
import com.example.data.model.Medicine
import com.example.data.model.SupportedLanguage
import com.example.data.model.VoiceAddKind
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

enum class NlpIntentKind {
    CONFIRM_TAKEN,
    DECLINE_NOT_TAKEN,
    QUERY_NEXT_MEDICINE,
    QUERY_MISSED_TODAY,
    CHECK_IN_SAFE,
    ADD_MEDICINE,
    ADD_PATIENT,
    ADD_GUARDIAN,
    TIMED_REMINDER,
    CORRECTION,
    CONFIRM_YES,
    CONFIRM_NO,
    CANCEL,
    UNCLEAR
}

data class NlpCommandResult(
    val intent: NlpIntentKind,
    val medicineName: String? = null,
    val dosage: String? = null,
    val timeHHmm: String? = null,
    val pillColor: String? = null,
    val instructions: String? = null,
    val personName: String? = null,
    val relationship: String? = null,
    val ageYears: Int? = null,
    val phone: String? = null,
    val condition: String? = null,
    val delayMinutes: Int? = null,
    val correctionField: String? = null,
    val correctionValue: String? = null,
    val assistantReply: String? = null,
    val usedCloudGemini: Boolean = false,
    val redactedCount: Int = 0,
    val errorDetail: String? = null
)

object CareDoseNlpService {
    private const val TAG = "CareDoseNlpService"
    private const val NLP_TIMEOUT_MS = 30_000L

    private val commandSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "intent" to Schema.enumeration(
                    values = NlpIntentKind.entries.map { it.name },
                    description = "Classified user intent for CareDose medication assistant."
                ),
                "medicineName" to Schema.string(description = "Extracted medication name, e.g. Metformin or BP medicine.", nullable = true),
                "dosage" to Schema.string(description = "Extracted dosage with unit, e.g. 500 mg, 1 tablet.", nullable = true),
                "timeHHmm" to Schema.string(description = "24-hour HH:mm time in Asia/Kolkata IST, e.g. 20:00 for 8 PM.", nullable = true),
                "pillColor" to Schema.string(description = "Explicit pill color name or #RRGGBB hex if mentioned.", nullable = true),
                "instructions" to Schema.string(description = "Intake instructions like after food or empty stomach.", nullable = true),
                "personName" to Schema.string(description = "Extracted patient or guardian person name.", nullable = true),
                "relationship" to Schema.string(description = "Guardian relationship such as Daughter, Son, Caregiver.", nullable = true),
                "ageYears" to Schema.integer(description = "Patient age in years if provided.", nullable = true),
                "phone" to Schema.string(description = "Phone number only if explicitly provided and unredacted.", nullable = true),
                "condition" to Schema.string(description = "Health condition such as Diabetes or Hypertension.", nullable = true),
                "delayMinutes" to Schema.integer(description = "Relative delay in minutes for one-time timed reminders.", nullable = true),
                "correctionField" to Schema.enumeration(
                    values = listOf("none", "name", "dosage", "time", "color", "phone", "relationship"),
                    description = "Which field to update when intent is CORRECTION.",
                    nullable = true
                ),
                "correctionValue" to Schema.string(description = "Updated field value when intent is CORRECTION (HH:mm for time).", nullable = true),
                "assistantReply" to Schema.string(description = "Short friendly spoken confirmation or clarification in user language.", nullable = true)
            ),
            optionalProperties = listOf(
                "medicineName", "dosage", "timeHHmm", "pillColor", "instructions",
                "personName", "relationship", "ageYears", "phone", "condition",
                "delayMinutes", "correctionField", "correctionValue", "assistantReply"
            )
        )
    }

    private val parserModel by lazy {
        val config = generationConfig {
            responseMimeType = "application/json"
            responseSchema = commandSchema
            temperature = 0.1f
        }
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = config,
            systemInstruction = content {
                text(
                    "You are CareDose's clinical voice/text NLU parser supporting English, Hindi, and Hinglish. " +
                        "Extract ONLY entities explicitly stated by the user. NEVER invent or guess a medicine name, dosage, time, or person name. " +
                        "Normalize times into 24-hour HH:mm IST format (e.g. '8 PM' -> '20:00', '9 30 pm' -> '21:30', 'subah 7 baje' -> '07:00'). " +
                        "Normalize natural delays like 'half an hour' or 'aadhe ghante baad' to delayMinutes=30. " +
                        "Keep assistantReply concise (under 20 words) in the same language (English or Hindi)."
                )
            }
        )
    }

    private val insightSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "summary" to Schema.string(description = "Brief plain-language summary of the medication schedule in user language."),
                "tips" to Schema.array(
                    items = Schema.string(),
                    description = "2 to 3 helpful adherence and reminder organization tips (non-diagnostic)."
                )
            )
        )
    }

    private val insightModel by lazy {
        val config = generationConfig {
            responseMimeType = "application/json"
            responseSchema = insightSchema
            temperature = 0.2f
        }
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = config
        )
    }

    /**
     * Parses natural English, Hindi, or Hinglish commands with Gemini NLP (guarded by App Check + PII redaction),
     * or runs strictly locally when strictLocalOnly is enabled.
     */
    suspend fun understandNaturalCommand(
        rawText: String,
        activeFlow: VoiceAddKind,
        missingFieldPrompt: String,
        language: SupportedLanguage,
        strictLocalOnly: Boolean,
        redactPii: Boolean
    ): NlpCommandResult {
        val cleaned = SecuritySanitizer.sanitizeTextInput(rawText, maxLength = 400)
        if (cleaned.isBlank()) {
            return NlpCommandResult(intent = NlpIntentKind.UNCLEAR)
        }

        if (strictLocalOnly) {
            return fallbackLocalParse(
                rawText = cleaned,
                usedCloud = false,
                redactedCount = 0,
                errorDetail = null
            )
        }

        val redaction = if (redactPii) {
            SecuritySanitizer.redactSensitiveForCloudNlp(cleaned)
        } else {
            RedactionResult(cleaned, 0, emptyList())
        }

        val prompt = buildString {
            appendLine("User language preference: ${language.displayName} (${language.code})")
            appendLine("Current assistant flow: ${activeFlow.name}")
            if (missingFieldPrompt.isNotBlank()) {
                appendLine("Currently prompting user for: $missingFieldPrompt")
            }
            appendLine("User utterance: \"${redaction.sanitizedText}\"")
        }

        return try {
            val response = withTimeout(NLP_TIMEOUT_MS) {
                parserModel.generateContent(prompt)
            }
            val jsonStr = response.text ?: throw IllegalStateException("Gemini NLP returned an empty response.")
            parseJsonCommand(jsonStr, redactedCount = redaction.redactedCount)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini NLP timed out", e)
            fallbackLocalParse(
                rawText = cleaned,
                usedCloud = false,
                redactedCount = redaction.redactedCount,
                errorDetail = "Cloud NLP timed out after 30s; used offline parser."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini NLP failed", e)
            fallbackLocalParse(
                rawText = cleaned,
                usedCloud = false,
                redactedCount = redaction.redactedCount,
                errorDetail = e.localizedMessage ?: "Cloud NLP unavailable; used offline parser."
            )
        }
    }

    suspend fun generateScheduleInsight(
        medicines: List<Medicine>,
        language: SupportedLanguage,
        strictLocalOnly: Boolean
    ): Result<Pair<String, List<String>>> {
        if (medicines.isEmpty()) {
            return Result.success(
                "No active medicines yet." to listOf("Add your medicines to see daily IST schedule guidance.")
            )
        }
        if (strictLocalOnly) {
            val slotCount = medicines.sumOf { it.scheduledTimes.size }
            return Result.success(
                "Local Privacy Summary: ${medicines.size} active medicine(s) across $slotCount daily IST dose slot(s)." to listOf(
                    "Keep 30-minute early reminders enabled for critical doses.",
                    "Record a short voice note per medicine for quick recognition.",
                    "Review permissions so alarms fire reliably when locked."
                )
            )
        }
        val safeScheduleSummary = medicines.joinToString("\n") { med ->
            val times = med.scheduledTimes.joinToString(", ") { CaregiverAssistantEngine.formatTime12Hour(it) }
            "- ${SecuritySanitizer.sanitizeTextInput(med.name, 60)} (${SecuritySanitizer.sanitizeTextInput(med.dosage, 30)}) at $times IST"
        }
        val prompt = """
            Provide a concise non-diagnostic daily routine overview and 3 adherence tips in ${language.displayName}.
            Do not mention patient names or personal identifiers.
            Medication routine:
            $safeScheduleSummary
        """.trimIndent()

        return try {
            val response = withTimeout(NLP_TIMEOUT_MS) {
                insightModel.generateContent(prompt)
            }
            val json = JSONObject(response.text ?: throw IllegalStateException("Empty NLP insight response."))
            val summary = json.optString("summary").ifBlank { "Routine analyzed." }
            val tipsArr = json.optJSONArray("tips")
            val tips = buildList {
                if (tipsArr != null) {
                    for (i in 0 until tipsArr.length()) {
                        val item = tipsArr.optString(i).trim()
                        if (item.isNotBlank()) add(item)
                    }
                }
            }
            Result.success(summary to tips)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Schedule insight failed", e)
            Result.failure(e)
        }
    }

    private fun parseJsonCommand(jsonString: String, redactedCount: Int): NlpCommandResult {
        val json = JSONObject(jsonString)
        val rawIntent = json.optString("intent", "UNCLEAR")
        val intent = runCatching { NlpIntentKind.valueOf(rawIntent) }.getOrDefault(NlpIntentKind.UNCLEAR)

        fun optClean(key: String, maxLen: Int = 100): String? {
            if (json.isNull(key)) return null
            val v = SecuritySanitizer.sanitizeTextInput(json.optString(key, ""), maxLen)
            return v.ifBlank { null }
        }

        val timeHHmm = optClean("timeHHmm", 10)?.let { candidate ->
            if (Regex("^([01]?\\d|2[0-3]):[0-5]\\d$").matches(candidate)) {
                val parts = candidate.split(":")
                String.format(Locale.US, "%02d:%02d", parts[0].toInt(), parts[1].toInt())
            } else {
                CaregiverAssistantEngine.parseSpokenTimeToHHmm(candidate)
            }
        }
        val age = if (json.has("ageYears") && !json.isNull("ageYears")) {
            json.optInt("ageYears", -1).takeIf { it in 0..130 }
        } else null
        val delay = if (json.has("delayMinutes") && !json.isNull("delayMinutes")) {
            json.optInt("delayMinutes", -1).takeIf { it in 1..1440 }
        } else null

        val corrField = optClean("correctionField", 20)?.takeUnless { it == "none" }
        val corrVal = optClean("correctionValue", 100)?.let { rawVal ->
            when (corrField) {
                "time" -> CaregiverAssistantEngine.parseSpokenTimeToHHmm(rawVal) ?: rawVal
                "color" -> rawVal.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
                else -> rawVal
            }
        }

        return NlpCommandResult(
            intent = intent,
            medicineName = optClean("medicineName", 80),
            dosage = optClean("dosage", 60),
            timeHHmm = timeHHmm,
            pillColor = optClean("pillColor", 24),
            instructions = optClean("instructions", 120),
            personName = optClean("personName", 80),
            relationship = optClean("relationship", 40),
            ageYears = age,
            phone = optClean("phone", 24),
            condition = optClean("condition", 80),
            delayMinutes = delay,
            correctionField = corrField,
            correctionValue = corrVal,
            assistantReply = optClean("assistantReply", 180),
            usedCloudGemini = true,
            redactedCount = redactedCount,
            errorDetail = null
        )
    }

    private fun fallbackLocalParse(
        rawText: String,
        usedCloud: Boolean,
        redactedCount: Int,
        errorDetail: String?
    ): NlpCommandResult {
        val yesNo = CaregiverAssistantEngine.parseSpokenYesNo(rawText)
        if (yesNo == true) {
            return NlpCommandResult(NlpIntentKind.CONFIRM_YES, usedCloudGemini = usedCloud, redactedCount = redactedCount, errorDetail = errorDetail)
        }
        if (yesNo == false) {
            return NlpCommandResult(NlpIntentKind.CONFIRM_NO, usedCloudGemini = usedCloud, redactedCount = redactedCount, errorDetail = errorDetail)
        }
        if (CaregiverAssistantEngine.isCancelCommand(rawText)) {
            return NlpCommandResult(NlpIntentKind.CANCEL, usedCloudGemini = usedCloud, redactedCount = redactedCount, errorDetail = errorDetail)
        }
        val corr = CaregiverAssistantEngine.parseFieldCorrection(rawText)
        if (corr != null) {
            return NlpCommandResult(
                intent = NlpIntentKind.CORRECTION,
                correctionField = corr.field,
                correctionValue = corr.value,
                usedCloudGemini = usedCloud,
                redactedCount = redactedCount,
                errorDetail = errorDetail
            )
        }

        val parsed = CaregiverAssistantEngine.parseUtterance(
            rawText = rawText,
            caregiverName = null,
            hasPendingDisambiguation = false,
            hasPendingAddMedicine = false,
            requireWakeWord = false
        )
        return when (parsed.intent) {
            com.example.data.model.AssistantIntent.ADD_MEDICINE -> {
                val f = CaregiverAssistantEngine.extractMedicineFieldsFromSentence(rawText)
                NlpCommandResult(
                    intent = NlpIntentKind.ADD_MEDICINE,
                    medicineName = f.name,
                    dosage = f.dosage,
                    timeHHmm = f.timeHHmm,
                    pillColor = f.pillColor,
                    usedCloudGemini = usedCloud,
                    redactedCount = redactedCount,
                    errorDetail = errorDetail
                )
            }
            com.example.data.model.AssistantIntent.ADD_PATIENT -> {
                val f = CaregiverAssistantEngine.extractPatientFieldsFromSentence(rawText)
                NlpCommandResult(
                    intent = NlpIntentKind.ADD_PATIENT,
                    personName = f.name,
                    ageYears = f.ageText?.toIntOrNull(),
                    phone = f.phone,
                    condition = f.condition,
                    usedCloudGemini = usedCloud,
                    redactedCount = redactedCount,
                    errorDetail = errorDetail
                )
            }
            com.example.data.model.AssistantIntent.ADD_GUARDIAN -> {
                val f = CaregiverAssistantEngine.extractGuardianFieldsFromSentence(rawText)
                NlpCommandResult(
                    intent = NlpIntentKind.ADD_GUARDIAN,
                    personName = f.name,
                    relationship = f.relationship,
                    phone = f.phone,
                    usedCloudGemini = usedCloud,
                    redactedCount = redactedCount,
                    errorDetail = errorDetail
                )
            }
            com.example.data.model.AssistantIntent.TIMED_REMINDER -> {
                val now = System.currentTimeMillis()
                val f = CaregiverAssistantEngine.parseTimedReminderCommand(rawText, now)
                val mins = f.triggerAtMs?.let { ((it - now) / 60_000L).toInt().coerceAtLeast(1) }
                NlpCommandResult(
                    intent = NlpIntentKind.TIMED_REMINDER,
                    medicineName = f.medicineName,
                    dosage = f.dosage.ifBlank { null },
                    delayMinutes = mins,
                    usedCloudGemini = usedCloud,
                    redactedCount = redactedCount,
                    errorDetail = errorDetail
                )
            }
            com.example.data.model.AssistantIntent.CONFIRM_TAKEN -> NlpCommandResult(NlpIntentKind.CONFIRM_TAKEN, usedCloudGemini = usedCloud, redactedCount = redactedCount, errorDetail = errorDetail)
            com.example.data.model.AssistantIntent.DECLINE_NOT_TAKEN -> NlpCommandResult(NlpIntentKind.DECLINE_NOT_TAKEN, usedCloudGemini = usedCloud, redactedCount = redactedCount, errorDetail = errorDetail)
            com.example.data.model.AssistantIntent.QUERY_NEXT_MEDICINE -> NlpCommandResult(NlpIntentKind.QUERY_NEXT_MEDICINE, usedCloudGemini = usedCloud, redactedCount = redactedCount, errorDetail = errorDetail)
            com.example.data.model.AssistantIntent.QUERY_MISSED_TODAY -> NlpCommandResult(NlpIntentKind.QUERY_MISSED_TODAY, usedCloudGemini = usedCloud, redactedCount = redactedCount, errorDetail = errorDetail)
            com.example.data.model.AssistantIntent.CHECK_IN_SAFE -> NlpCommandResult(NlpIntentKind.CHECK_IN_SAFE, usedCloudGemini = usedCloud, redactedCount = redactedCount, errorDetail = errorDetail)
            else -> NlpCommandResult(NlpIntentKind.UNCLEAR, usedCloudGemini = usedCloud, redactedCount = redactedCount, errorDetail = errorDetail)
        }
    }
}

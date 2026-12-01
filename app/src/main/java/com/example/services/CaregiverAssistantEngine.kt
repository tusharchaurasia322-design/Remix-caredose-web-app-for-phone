package com.example.services

import com.example.data.model.AssistantIntent
import com.example.data.model.DoseEvent
import com.example.data.model.DoseStatus
import com.example.data.model.Medicine
import com.example.data.model.SupportedLanguage
import java.util.Locale

data class ParsedAssistantUtterance(
    val intent: AssistantIntent,
    val matchedWakeWord: String,
    val commandText: String,
    val normalized: String
)

data class ParsedMedicineFields(
    val name: String? = null,
    val dosage: String? = null,
    val timeHHmm: String? = null,
    val pillColor: String? = null
)

data class ParsedPatientFields(
    val name: String? = null,
    val ageText: String? = null,
    val phone: String? = null,
    val condition: String? = null
)

data class ParsedGuardianFields(
    val name: String? = null,
    val relationship: String? = null,
    val phone: String? = null
)

data class ParsedTimedReminder(
    val medicineName: String? = null,
    val dosage: String = "",
    val triggerAtMs: Long? = null,
    val delayLabel: String = ""
)

data class ParsedCorrection(
    val field: String,
    val value: String
)

object CaregiverAssistantEngine {

    private val careDoseWakeVariants = setOf(
        "caredose", "care dose", "care doze", "care does", "caredoze",
        "care doors", "care toast", "care doss", "car dose", "care toes",
        "kardos", "cardos", "careduse", "care those", "share dose",
        "केयरडोज़", "केयरडोज", "केअरडोस", "কেয়ারডোজ"
    )

    private val greetingPrefixes = setOf(
        "hey", "hi", "hello", "ok", "okay", "listen", "excuse me", "please",
        "अरे", "सुनो", "सुनिए", "नमस्ते", "हैलो"
    )

    private val commonMishearings: Map<String, Set<String>> = mapOf(
        "jack" to setOf("jak", "jac", "zack", "zak", "jacks", "jake", "jock", "check", "जैक", "जक"),
        "john" to setOf("jon", "jhon", "johan", "जॉन"),
        "maya" to setOf("maia", "miya", "maaya", "माया"),
        "priya" to setOf("preeya", "pria", "प्रिया"),
        "rahul" to setOf("raool", "rahool", "राहुल"),
        "rohan" to setOf("rowan", "rohan", "रोहन"),
        "sara" to setOf("sarah", "sahara", "सारा"),
        "sarah" to setOf("sara", "sera", "सारा"),
        "emma" to setOf("ema", "amma", "एम्मा"),
        "david" to setOf("dave", "dawid", "डेविड"),
        "neha" to setOf("nehaa", "नेहा"),
        "amit" to setOf("ameet", "अमित"),
        "ravi" to setOf("ravee", "रवि"),
        "meera" to setOf("mira", "meeraa", "मीरा"),
        "mira" to setOf("meera", "मीरा"),
        "anita" to setOf("aneeta", "अनीता"),
        "arjun" to setOf("arjoon", "अर्जुन")
    )

    private val negativeDosePhrases = listOf(
        "did not take", "didn't take", "didnt take",
        "have not taken", "haven't taken", "havent taken",
        "have not took", "haven't took", "did not took",
        "did not have", "didn't have", "haven't had", "have not had",
        "not taken", "not took", "not yet", "no i did not", "no i didn't",
        "did not", "didn't", "haven't", "have not",
        "skip", "skipped", "couldn't take", "could not take",
        "नहीं ली", "नहीं खाई", "अभी नहीं ली", "अभी तक नहीं",
        "दवाई नहीं ली", "दवा नहीं ली", "गोली नहीं ली",
        "nahi li", "nahin li", "abhi nahi li", "nahi khayi", "dawai nahi li"
    )

    private val positiveDosePhrases = listOf(
        "i have taken", "i've taken", "ive taken", "i took",
        "took my medicine", "taken my medicine", "took the medicine", "taken the medicine",
        "took my med", "taken my med", "took my pill", "took my tablet",
        "had my medicine", "took it", "taken it", "already took", "just took",
        "medicine taken", "dose taken", "confirm yes", "yes i took",
        "yes", "taken", "done",
        "मैंने दवाई ले ली", "दवाई ले ली", "दवा ले ली", "गोली ले ली", "मैंने दवा खा ली", "खा ली",
        "मैंने ले ली", "ले ली है", "मैंने गोली खा ली", "हाँ ले ली",
        "maine dawai le li", "dawai le li", "dawa le li", "goli kha li", "goli le li", "le li"
    )

    private val nextMedicinePhrases = listOf(
        "what is my next", "what's my next", "whats my next",
        "when is my next", "when's my next", "whens my next",
        "next medicine", "next med", "next dose", "next pill", "next tablet",
        "which medicine next", "upcoming medicine", "upcoming dose",
        "what should i take next", "which dose is next",
        "अगली दवाई", "अगली दवा", "अगली खुराक", "अगली गोली", "अगला डोज",
        "मेरी अगली दवाई", "कब लेनी है", "अगली कब",
        "agli dawai", "agli dawa", "agli goli", "next dawai", "agli dose"
    )

    private val missedTodayPhrases = listOf(
        "what did i miss", "did i miss", "missed today", "missed medicine", "missed dose",
        "missed doses", "anything missed", "any missed", "what is missed",
        "pending today", "what is left today", "left for today", "what's left today",
        "क्या छूट गया", "क्या छूटा", "कौन सी दवाई छूटी", "आज क्या छूटा",
        "छूटी हुई दवाई", "आज की बाकी दवाई", "कौन सी दवा बाकी",
        "kya chhoot gaya", "aaj kya chhoota", "missed dawai", "chhooti dawai"
    )

    private val checkInSafePhrases = listOf(
        "i am okay", "i'm okay", "im okay", "i am ok", "i'm ok", "im ok",
        "i am safe", "i'm safe", "im safe", "i am fine", "i'm fine", "im fine",
        "doing okay", "doing ok", "doing fine", "all good", "check in",
        "मैं ठीक हूँ", "मैं ठीक हूं", "मैं ठीक", "मैं सुरक्षित हूँ", "मैं सुरक्षित हूं", "सब ठीक है",
        "main theek hoon", "main theek hu", "main surakshit hoon", "sab theek hai"
    )

    private val addMedicinePhrases = listOf(
        "add medicine", "add a medicine", "add new medicine", "add med", "add a med", "new medicine",
        "create medicine", "add medication", "add a medication", "add new medication", "new medication",
        "add pill", "add tablet", "add a tablet", "add new tablet",
        "दवाई जोड़ो", "दवाई जोड़ें", "दवा जोड़ो", "दवा जोड़ें", "नई दवाई", "नई दवा", "dawai jodo", "nayi dawai"
    )

    private val addPatientPhrases = listOf(
        "add new patient", "add a new patient", "add patient", "add a patient", "new patient", "create patient",
        "नया मरीज जोड़ें", "नया मरीज जोड़ो", "नया मरीज़ जोड़ें", "नया मरीज़ जोड़ो",
        "मरीज जोड़ें", "मरीज जोड़ो", "मरीज़ जोड़ें", "मरीज़ जोड़ो", "नया मरीज", "naya mareez jodo", "add mareez"
    )

    private val addGuardianPhrases = listOf(
        "add new guardian", "add a guardian", "add guardian", "new guardian", "add caregiver",
        "अभिभावक जोड़ें", "अभिभावक जोड़ो", "गार्जियन जोड़ें", "गार्जियन जोड़ो", "नया अभिभावक",
        "guardian jodo", "abhivavak jodo"
    )

    private val timedReminderTriggers = listOf(
        "remind me", "set a reminder", "set reminder", "reminder to take", "remind to take",
        "याद दिलाना", "याद दिलाओ", "याद दिला दें", "याद दिलाएं", "रिमाइंडर सेट", "रिमाइंडर लगाओ", "yaad dilana"
    )

    fun effectiveName(caregiverName: String?): String {
        val trimmed = caregiverName?.trim().orEmpty()
        return trimmed.ifBlank { "CareDose" }
    }

    fun normalize(raw: String): String {
        return raw
            .lowercase(Locale.ROOT)
            .replace(Regex("[,!?.।;:'\"()]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun parseUtterance(
        rawText: String,
        caregiverName: String?,
        hasPendingDisambiguation: Boolean = false,
        hasPendingAddMedicine: Boolean = false,
        requireWakeWord: Boolean = true
    ): ParsedAssistantUtterance {
        val normalized = normalize(rawText)
        if (normalized.isBlank()) {
            return ParsedAssistantUtterance(AssistantIntent.IGNORED, "", "", "")
        }

        val wakeMatch = matchWakePrefix(normalized, caregiverName)
        if (wakeMatch == null) {
            if (hasPendingAddMedicine) {
                return ParsedAssistantUtterance(
                    intent = AssistantIntent.ADD_MEDICINE_STEP,
                    matchedWakeWord = "",
                    commandText = rawText.trim(),
                    normalized = normalized
                )
            }
            if (hasPendingDisambiguation) {
                return ParsedAssistantUtterance(
                    intent = AssistantIntent.DISAMBIGUATION_CHOICE,
                    matchedWakeWord = "",
                    commandText = normalized,
                    normalized = normalized
                )
            }
            if (addPatientPhrases.any { normalized == it || normalized.startsWith("$it ") || normalized.contains(it) }) {
                return ParsedAssistantUtterance(
                    intent = AssistantIntent.ADD_PATIENT,
                    matchedWakeWord = effectiveName(caregiverName),
                    commandText = rawText.trim(),
                    normalized = normalized
                )
            }
            if (addGuardianPhrases.any { normalized == it || normalized.startsWith("$it ") || normalized.contains(it) }) {
                return ParsedAssistantUtterance(
                    intent = AssistantIntent.ADD_GUARDIAN,
                    matchedWakeWord = effectiveName(caregiverName),
                    commandText = rawText.trim(),
                    normalized = normalized
                )
            }
            if (isTimedReminderPhrase(rawText)) {
                return ParsedAssistantUtterance(
                    intent = AssistantIntent.TIMED_REMINDER,
                    matchedWakeWord = effectiveName(caregiverName),
                    commandText = rawText.trim(),
                    normalized = normalized
                )
            }
            if (isAddMedicineCommand(rawText)) {
                return ParsedAssistantUtterance(
                    intent = AssistantIntent.ADD_MEDICINE,
                    matchedWakeWord = effectiveName(caregiverName),
                    commandText = rawText.trim(),
                    normalized = normalized
                )
            }
            if (!requireWakeWord) {
                val directIntent = classifyCommandText(normalized, hasPendingDisambiguation = false, hasPendingAddMedicine = false, rawText = rawText)
                return ParsedAssistantUtterance(
                    intent = directIntent,
                    matchedWakeWord = effectiveName(caregiverName),
                    commandText = rawText.trim(),
                    normalized = normalized
                )
            }
            return ParsedAssistantUtterance(AssistantIntent.IGNORED, "", normalized, normalized)
        }

        val (matchedWake, remainder) = wakeMatch
        if (remainder.isBlank()) {
            return ParsedAssistantUtterance(
                intent = AssistantIntent.UNCLEAR,
                matchedWakeWord = matchedWake,
                commandText = "",
                normalized = normalized
            )
        }

        val intent = classifyCommandText(remainder, hasPendingDisambiguation, hasPendingAddMedicine, rawText)
        return ParsedAssistantUtterance(
            intent = intent,
            matchedWakeWord = matchedWake,
            commandText = if (
                intent == AssistantIntent.ADD_MEDICINE_STEP ||
                intent == AssistantIntent.ADD_MEDICINE ||
                intent == AssistantIntent.ADD_PATIENT ||
                intent == AssistantIntent.ADD_GUARDIAN ||
                intent == AssistantIntent.TIMED_REMINDER
            ) rawText.trim() else remainder,
            normalized = normalized
        )
    }

    fun pickBestParsedUtterance(
        candidates: List<String>,
        caregiverName: String?,
        hasPendingDisambiguation: Boolean = false,
        hasPendingAddMedicine: Boolean = false,
        requireWakeWord: Boolean = true
    ): Pair<String, ParsedAssistantUtterance>? {
        val nonBlank = candidates.map { it.trim() }.filter { it.isNotBlank() }
        if (nonBlank.isEmpty()) return null
        val parsedList = nonBlank.map { candidate ->
            candidate to parseUtterance(
                rawText = candidate,
                caregiverName = caregiverName,
                hasPendingDisambiguation = hasPendingDisambiguation,
                hasPendingAddMedicine = hasPendingAddMedicine,
                requireWakeWord = requireWakeWord
            )
        }
        return parsedList.firstOrNull { (_, p) ->
            p.intent != AssistantIntent.IGNORED && p.intent != AssistantIntent.UNCLEAR
        } ?: parsedList.firstOrNull { (_, p) ->
            p.intent != AssistantIntent.IGNORED
        } ?: parsedList.first()
    }

    private fun isAddMedicineCommand(rawText: String): Boolean {
        val n = normalize(rawText)
        if (addMedicinePhrases.any { n.contains(it) }) return true
        if (Regex("^(add|schedule|create)\\s+.+", RegexOption.IGNORE_CASE).containsMatchIn(n) &&
            !addPatientPhrases.any { n.contains(it) } &&
            !addGuardianPhrases.any { n.contains(it) } &&
            !isTimedReminderPhrase(rawText)
        ) {
            if (Regex("\\b(medicine|medication|med|pill|tablet|capsule|syrup|दवाई|दवा|गोली)\\b", RegexOption.IGNORE_CASE).containsMatchIn(n)) {
                return true
            }
            val fields = extractMedicineFieldsFromSentence(rawText)
            if (!fields.name.isNullOrBlank()) {
                return true
            }
        }
        // Hindi single-shot: "मेटफॉर्मिन 500 मिलीग्राम रात 8 बजे जोड़ें"
        if ((n.contains("जोड़ें") || n.contains("जोड़ो") || n.contains("jodo")) &&
            !addPatientPhrases.any { n.contains(it) } &&
            !addGuardianPhrases.any { n.contains(it) }
        ) {
            return true
        }
        return false
    }

    private fun isTimedReminderPhrase(rawText: String): Boolean {
        val n = normalize(rawText)
        return timedReminderTriggers.any { n.contains(it) }
    }

    private fun classifyCommandText(
        commandText: String,
        hasPendingDisambiguation: Boolean,
        hasPendingAddMedicine: Boolean = false,
        rawText: String = commandText
    ): AssistantIntent {
        if (hasPendingAddMedicine) {
            return AssistantIntent.ADD_MEDICINE_STEP
        }
        // Always check negation first so "did not take my medicine" never confirms YES
        if (negativeDosePhrases.any { commandText.contains(it) }) {
            return AssistantIntent.DECLINE_NOT_TAKEN
        }
        if (addPatientPhrases.any { commandText.contains(it) }) {
            return AssistantIntent.ADD_PATIENT
        }
        if (addGuardianPhrases.any { commandText.contains(it) }) {
            return AssistantIntent.ADD_GUARDIAN
        }
        if (isTimedReminderPhrase(rawText)) {
            return AssistantIntent.TIMED_REMINDER
        }
        if (isAddMedicineCommand(rawText)) {
            return AssistantIntent.ADD_MEDICINE
        }
        if (nextMedicinePhrases.any { commandText.contains(it) }) {
            return AssistantIntent.QUERY_NEXT_MEDICINE
        }
        if (missedTodayPhrases.any { commandText.contains(it) }) {
            return AssistantIntent.QUERY_MISSED_TODAY
        }
        if (checkInSafePhrases.any { commandText.contains(it) }) {
            return AssistantIntent.CHECK_IN_SAFE
        }
        if (positiveDosePhrases.any { commandText.contains(it) }) {
            return AssistantIntent.CONFIRM_TAKEN
        }
        if (hasPendingDisambiguation) {
            return AssistantIntent.DISAMBIGUATION_CHOICE
        }
        return AssistantIntent.UNCLEAR
    }

    /**
     * Checks if the beginning of [normalized] starts with an optional greeting + wake name
     * (either the custom [caregiverName] matched loosely OR CareDose legacy wake words).
     * Returns Pair(matchedWakeWord, remainderCommandText), or null if no wake name matched.
     */
    fun matchWakePrefix(normalized: String, caregiverName: String?): Pair<String, String>? {
        val tokens = normalized.split(" ").filter { it.isNotBlank() }
        if (tokens.isEmpty()) return null

        var startIdx = 0
        if (tokens.size >= 2 && tokens[0] in greetingPrefixes) {
            startIdx = 1
        } else if (tokens.size >= 3 && "${tokens[0]} ${tokens[1]}" in greetingPrefixes) {
            startIdx = 2
        }

        val slice = tokens.drop(startIdx)
        if (slice.isEmpty()) return null

        // Check multi-word CareDose wake variants first ("care dose", "care doze")
        if (slice.size >= 2) {
            val twoWord = "${slice[0]} ${slice[1]}"
            if (twoWord in careDoseWakeVariants) {
                return twoWord to slice.drop(2).joinToString(" ")
            }
        }
        if (slice[0] in careDoseWakeVariants) {
            return slice[0] to slice.drop(1).joinToString(" ")
        }

        // Check custom caregiverName (supports multi-word or single-word names)
        val cleanTarget = normalize(caregiverName.orEmpty())
        if (cleanTarget.isNotBlank()) {
            val targetWords = cleanTarget.split(" ").filter { it.isNotBlank() }
            if (targetWords.size >= 2 && slice.size >= targetWords.size) {
                val candidatePhrase = slice.take(targetWords.size).joinToString(" ")
                if (candidatePhrase == cleanTarget || levenshtein(candidatePhrase, cleanTarget) <= 1) {
                    return candidatePhrase to slice.drop(targetWords.size).joinToString(" ")
                }
            }
            if (targetWords.size == 1 && isLooseNameMatch(slice[0], targetWords[0])) {
                return slice[0] to slice.drop(1).joinToString(" ")
            }
        }

        return null
    }

    fun isLooseNameMatch(spokenToken: String, targetName: String): Boolean {
        val token = normalize(spokenToken)
        val target = normalize(targetName)
        if (token.isBlank() || target.isBlank()) return false
        if (token == target) return true

        // Check known common STT / Hindi mis-hearings
        val variants = commonMishearings[target].orEmpty()
        if (token in variants) return true

        // Allow 1-letter spelling differences (insertions, deletions, or substitutions) for words >= 3 chars
        if (target.length >= 3 && levenshtein(token, target) <= 1) {
            return true
        }

        // Cross-script Devanagari -> Latin phonetic transliteration match
        val latinToken = transliterateDevanagariToLatin(token)
        val latinTarget = transliterateDevanagariToLatin(target)
        if (latinToken != token || latinTarget != target) {
            if (latinToken == latinTarget) return true
            if (latinTarget.length >= 3 && levenshtein(latinToken, latinTarget) <= 1) return true
            if (consonantSkeleton(latinToken) == consonantSkeleton(latinTarget) &&
                consonantSkeleton(latinTarget).length >= 2
            ) {
                return true
            }
        }

        return false
    }

    fun resolveDueDoseSelection(
        candidates: List<Pair<DoseEvent, Medicine>>,
        spokenText: String
    ): Pair<DoseEvent, Medicine>? {
        if (candidates.isEmpty()) return null
        val norm = normalize(spokenText)
        if (norm.isBlank()) return null

        // 1. Ordinal choice ("first", "1st", "one", "second", "2nd", "पहला", "दूसरा")
        if (norm.contains("first") || norm.contains("1st") || norm.contains("पहला") || norm.contains("पहली")) {
            return candidates.firstOrNull()
        }
        if ((norm.contains("second") || norm.contains("2nd") || norm.contains("दूसरा") || norm.contains("दूसरी")) &&
            candidates.size >= 2
        ) {
            return candidates[1]
        }

        // 2. Medicine name match
        val nameMatched = candidates.filter { (_, med) ->
            val medNorm = normalize(med.name)
            val medTokens = medNorm.split(" ").filter { it.length >= 3 }
            norm.contains(medNorm) || medTokens.any { tok ->
                norm.contains(tok) || norm.split(" ").any { spokenTok ->
                    spokenTok.length >= 4 && levenshtein(spokenTok, tok) <= 1
                }
            }
        }
        if (nameMatched.size == 1) return nameMatched.first()

        // 3. Time match (e.g. "at 8", "8:00", "1 pm", "13")
        val timeMatched = candidates.filter { (dose, _) ->
            val hour12 = IndiaTime.format("h", dose.scheduledTime)
            val hm = IndiaTime.format("H:mm", dose.scheduledTime)
            val spokenTokens = norm.split(" ")
            norm.contains(hm) || spokenTokens.any { it == hour12 || it == "${hour12}am" || it == "${hour12}pm" }
        }
        if (timeMatched.size == 1) return timeMatched.first()

        return null
    }

    fun formatShortTime(timestampMs: Long): String {
        return IndiaTime.format12Hour(timestampMs)
    }

    fun buildDueAnnouncement(
        assistantName: String,
        med: Medicine,
        language: SupportedLanguage
    ): String {
        val name = effectiveName(assistantName)
        return when (language) {
            SupportedLanguage.HI -> "$name बोल रहा हूँ। आपकी दवाई ${med.name} लेने का समय हो गया है।"
            SupportedLanguage.MR -> "$name बोलतोय. तुमचे ${med.name} औषध घेण्याची वेळ झाली आहे."
            SupportedLanguage.BN -> "$name বলছি। আপনার ${med.name} ওষুধ খাওয়ার সময় হয়েছে।"
            else -> "$name here. It is time for your ${med.name}."
        }
    }

    fun buildConfirmedYesReply(
        assistantName: String,
        med: Medicine,
        language: SupportedLanguage,
        remainingCount: Int? = null
    ): String {
        val name = effectiveName(assistantName)
        val count = remainingCount ?: med.totalStock
        val unit = med.unitType.ifBlank { "tablets" }
        return when (language) {
            SupportedLanguage.HI -> "$name: ठीक है, मैंने दर्ज कर लिया है कि आपने ${med.name} ले ली है। अब $count $unit शेष हैं। शाबाश।"
            SupportedLanguage.MR -> "$name: ठीक आहे, तुम्ही ${med.name} घेतल्याची नोंद केली आहे. आता $count $unit शिल्लक आहेत. शाब्बास."
            SupportedLanguage.BN -> "$name: ঠিক আছে, আপনি ${med.name} খেয়েছেন তা নোট করেছি। আর $count $unit বাকি আছে। সাবাশ।"
            else -> "$name: Okay, I have noted that you took ${med.name}. $count $unit left. Well done."
        }
    }

    fun buildDeclinedNoReply(
        assistantName: String,
        med: Medicine,
        language: SupportedLanguage
    ): String {
        val name = effectiveName(assistantName)
        return when (language) {
            SupportedLanguage.HI -> "$name: ठीक है, मैंने दर्ज किया कि आपने अभी ${med.name} नहीं ली है और अभिभावक को सूचित कर दिया है। कृपया जल्द ले लें।"
            SupportedLanguage.MR -> "$name: ठीक आहे, तुम्ही अजून ${med.name} घेतले नाही अशी नोंद केली आहे आणि पालकांना कळवले आहे. कृपया लवकर घ्या."
            SupportedLanguage.BN -> "$name: ঠিক আছে, আপনি এখনো ${med.name} খাননি বলে নোট করেছি এবং অভিভাবককে জানিয়েছি। অনুগ্রহ করে তাড়াতাড়ি খেয়ে নিন।"
            else -> "$name: Okay, I noted that you have not taken ${med.name} yet and let your guardian know. Please take it when you can."
        }
    }

    fun buildNextMedicineAnswer(
        assistantName: String,
        todayDoses: List<DoseEvent>,
        medicines: List<Medicine>,
        nowMs: Long,
        language: SupportedLanguage
    ): String {
        val name = effectiveName(assistantName)
        val medMap = medicines.associateBy { it.id }
        val nextPending = todayDoses
            .filter { it.status == DoseStatus.PENDING && medMap.containsKey(it.medicineId) }
            .sortedBy { it.scheduledTime }
            .firstOrNull { it.scheduledTime >= nowMs - 30L * 60_000L }
            ?: todayDoses
                .filter { it.status == DoseStatus.PENDING && medMap.containsKey(it.medicineId) }
                .minByOrNull { it.scheduledTime }

        if (nextPending != null) {
            val med = medMap[nextPending.medicineId]!!
            val timeStr = formatShortTime(nextPending.scheduledTime)
            val inst = med.instructions.trim()
            return when (language) {
                SupportedLanguage.HI -> {
                    val instPart = if (inst.isNotBlank()) " निर्देश: $inst।" else ""
                    "$name: आपकी अगली दवाई $timeStr बजे ${med.name}, ${med.dosage} है।$instPart"
                }
                else -> {
                    val instPart = if (inst.isNotBlank()) " $inst." else ""
                    "$name: Your next medicine is ${med.name}, ${med.dosage}, at $timeStr.$instPart"
                }
            }
        }

        // Fall back to earliest active medicine tomorrow if all today's doses are done
        val upcomingMed = medicines.filter { it.isActive }.minByOrNull { it.scheduledTimes.firstOrNull() ?: "99:99" }
        return if (upcomingMed != null) {
            val slot = upcomingMed.scheduledTimes.firstOrNull() ?: "08:00"
            when (language) {
                SupportedLanguage.HI -> "$name: आज की सभी दवाइयाँ पूरी हो चुकी हैं। अगली दवाई कल $slot बजे ${upcomingMed.name} है।"
                else -> "$name: All doses for today are finished. Your next medicine is ${upcomingMed.name} tomorrow at $slot."
            }
        } else {
            when (language) {
                SupportedLanguage.HI -> "$name: अभी कोई अगली दवाई निर्धारित नहीं है।"
                else -> "$name: You have no upcoming medicines scheduled."
            }
        }
    }

    fun buildMissedTodayAnswer(
        assistantName: String,
        todayDoses: List<DoseEvent>,
        medicines: List<Medicine>,
        nowMs: Long,
        language: SupportedLanguage
    ): String {
        val name = effectiveName(assistantName)
        val medMap = medicines.associateBy { it.id }
        val missedOrPending = todayDoses.filter { dose ->
            dose.status == DoseStatus.MISSED ||
                dose.status == DoseStatus.CONFIRMED_NO ||
                (dose.status == DoseStatus.PENDING && dose.scheduledTime <= nowMs)
        }.sortedBy { it.scheduledTime }

        if (missedOrPending.isEmpty()) {
            return when (language) {
                SupportedLanguage.HI -> "$name: आज आपकी कोई भी दवाई नहीं छूटी है।"
                else -> "$name: You have not missed any doses today."
            }
        }

        val items = missedOrPending.mapNotNull { dose ->
            val med = medMap[dose.medicineId] ?: return@mapNotNull null
            val timeStr = formatShortTime(dose.scheduledTime)
            "${med.name} ($timeStr)"
        }
        val listText = items.joinToString(", ")
        return when (language) {
            SupportedLanguage.HI -> "$name: आज ये दवाइयाँ छूटी या बाकी हैं: $listText।"
            else -> "$name: Today's missed or overdue doses are: $listText."
        }
    }

    fun buildSafeCheckInAnswer(assistantName: String, language: SupportedLanguage): String {
        val name = effectiveName(assistantName)
        return when (language) {
            SupportedLanguage.HI -> "$name: सुनकर अच्छा लगा। मैंने आपका सुरक्षा चेक-इन दर्ज कर लिया है और 48 घंटे की घड़ी रीसेट कर दी है।"
            else -> "$name: Glad to hear that. I have saved your safe check-in and reset the 48-hour safety clock."
        }
    }

    fun buildDisambiguationQuestion(
        assistantName: String,
        candidates: List<Pair<DoseEvent, Medicine>>,
        language: SupportedLanguage
    ): String {
        val name = effectiveName(assistantName)
        val options = candidates.take(3).joinToString(
            separator = if (language == SupportedLanguage.HI) " या " else " or "
        ) { (dose, med) ->
            val t = formatShortTime(dose.scheduledTime)
            if (language == SupportedLanguage.HI) "$t बजे ${med.name}" else "${med.name} at $t"
        }
        return when (language) {
            SupportedLanguage.HI -> "$name: कौन सी दवाई: $options?"
            else -> "$name: Which one: $options?"
        }
    }

    fun buildNoDoseDueReply(assistantName: String, language: SupportedLanguage): String {
        val name = effectiveName(assistantName)
        return when (language) {
            SupportedLanguage.HI -> "$name: अभी कोई दवाई लेने का समय नहीं है, इसलिए मैंने कुछ नहीं बदला।"
            else -> "$name: No dose is due right now, so I did not change anything."
        }
    }

    fun buildUnclearReply(assistantName: String, language: SupportedLanguage): String {
        val name = effectiveName(assistantName)
        return when (language) {
            SupportedLanguage.HI -> "$name: माफ़ कीजिए, मैं समझ नहीं पाया। कृपया फिर से बोलें, जैसे '$name, मैंने दवाई ले ली' या '$name, अगली दवाई कब है?'"
            else -> "$name: Sorry, I did not catch that clearly. Please say again, like '$name, I took my medicine' or '$name, what is my next medicine?'"
        }
    }

    // --- Guided Voice Add-Medicine Validators & Parsers ---

    fun isCancelCommand(raw: String): Boolean {
        val n = normalize(raw)
        return n in setOf("cancel", "stop", "exit", "quit", "never mind", "nevermind", "abort", "रद्द", "बंद करो", "छोड़ो")
    }

    fun parseSpokenMedicineName(raw: String): String? {
        val trimmed = raw.replace(Regex("[,!?.।]+"), " ").replace(Regex("\\s+"), " ").trim()
        if (trimmed.length < 2 || isCancelCommand(trimmed)) return null
        val cleaned = trimmed
            .replace(Regex("^(the medicine name is|medicine name is|it is|its|name is|call it)\\s+", RegexOption.IGNORE_CASE), "")
            .trim()
        if (cleaned.length < 2 || isCancelCommand(cleaned)) return null
        if (cleaned.all { it.isDigit() }) return null
        return cleaned.split(" ").joinToString(" ") { w ->
            w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
        }
    }

    fun parseSpokenTimeToHHmm(raw: String): String? {
        val lower = raw.lowercase(Locale.ROOT)
            .replace("p.m.", "pm")
            .replace("a.m.", "am")
            .replace("p.m", "pm")
            .replace("a.m", "am")
            .replace("o'clock", "")
            .replace("oclock", "")
            .trim()
        if (lower.isBlank() || isCancelCommand(lower)) return null
        if (lower.contains("noon")) return "12:00"
        if (lower.contains("midnight")) return "00:00"

        val hasPm = Regex("\\b(pm|p m|evening|night|afternoon)\\b").containsMatchIn(lower) ||
            lower.contains("शाम") || lower.contains("रात") || lower.contains("दोपहर")
        val hasAm = Regex("\\b(am|a m|morning)\\b").containsMatchIn(lower) ||
            lower.contains("सुबह")

        // e.g. "6:35", "18:35", "6.35", "6 35"
        val hmColonOrSpace = Regex("(\\d{1,2})[:.\\s](\\d{2})").find(lower)
        var hour: Int
        var minute: Int
        if (hmColonOrSpace != null) {
            hour = hmColonOrSpace.groupValues[1].toIntOrNull() ?: return null
            minute = hmColonOrSpace.groupValues[2].toIntOrNull() ?: return null
        } else {
            val singleHour = Regex("\\b(\\d{1,2})\\b").find(lower)?.groupValues?.get(1)?.toIntOrNull()
                ?: parseSpokenWordNumber(lower)
                ?: return null
            hour = singleHour
            minute = if (lower.contains("half past")) 30 else 0
        }

        if (minute !in 0..59) return null
        if (hasPm && hour in 1..11) {
            hour += 12
        } else if (hasAm && hour == 12) {
            hour = 0
        }
        if (hour !in 0..23) return null
        return String.format(Locale.US, "%02d:%02d", hour, minute)
    }

    private fun parseSpokenWordNumber(lower: String): Int? {
        val map = mapOf(
            "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
            "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
            "eleven" to 11, "twelve" to 12
        )
        return map.entries.firstOrNull { Regex("\\b${it.key}\\b").containsMatchIn(lower) }?.value
    }

    fun parseSpokenDosage(raw: String): String? {
        val trimmed = raw.replace(Regex("[!?.।]+"), " ").replace(Regex("\\s+"), " ").trim()
        if (trimmed.isBlank() || isCancelCommand(trimmed)) return null
        val cleaned = trimmed
            .replace(Regex("^(the dosage is|dosage is|dose is|it is|take)\\s+", RegexOption.IGNORE_CASE), "")
            .trim()
        if (cleaned.isBlank() || isCancelCommand(cleaned)) return null
        val hasDigit = cleaned.any { it.isDigit() }
        val hasUnitWord = Regex(
            "\\b(tablet|tablets|pill|pills|capsule|capsules|drop|drops|spoon|ml|mg|mcg|gram|grams|half|one|two|three|गोली)\\b",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(cleaned)
        return if (hasDigit || hasUnitWord) cleaned else null
    }

    fun parseSpokenYesNo(raw: String): Boolean? {
        val n = normalize(raw)
        if (n.isBlank()) return null
        val noWords = setOf("no", "nope", "cancel", "stop", "don't", "dont", "not", "नहीं", "रद्द", "nahi", "ना")
        if (noWords.any { Regex("\\b$it\\b").containsMatchIn(n) } || n == "नहीं") return false
        val yesWords = setOf("yes", "yeah", "yep", "yup", "save", "confirm", "sure", "ok", "okay", "haan", "ha", "हाँ", "हा", "सेव", "ठीक")
        if (yesWords.any { Regex("\\b$it\\b").containsMatchIn(n) } || n.contains("हाँ") || n.contains("सेव")) return true
        return null
    }

    fun formatTime12Hour(hhmm: String): String {
        val parts = hhmm.split(":")
        val h24 = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: return hhmm
        val m = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val period = if (h24 >= 12) "PM" else "AM"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        return String.format(Locale.US, "%d:%02d %s", h12, m, period)
    }

    // --- Single-Shot & Multi-Turn Voice Add Extractors (Never Guess) ---

    fun extractMedicineFieldsFromSentence(raw: String): ParsedMedicineFields {
        var working = raw
            .replace(Regex("(?!\\d)\\.(?!\\d)|[,!?।]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (working.isBlank()) return ParsedMedicineFields()

        // Normalize bare intent phrases first so bare "add medication" produces all nulls
        val norm = normalize(working)
        if (addMedicinePhrases.any { norm == it }) {
            return ParsedMedicineFields()
        }

        // 1. Extract explicit time portion e.g. "at 8 PM", "8:30 AM", "9.14 PM", "9 30 PM", "सुबह 8 बजे", "रात 8 बजे", "at 18:35"
        var extractedTime: String? = null
        val timePatterns = listOf(
            Regex("\\b(?:at\\s+)?((?:su?bah|shaam|raat|dopahar|morning|evening|night|afternoon)?\\s*\\d{1,2}(?:[:.\\s]\\d{2})?\\s*(?:a\\.?m\\.?|p\\.?m\\.?|am|pm))", RegexOption.IGNORE_CASE),
            Regex("\\b(?:at\\s+)?((?:morning|evening|night|afternoon|su?bah|shaam|raat|dopahar)\\s+\\d{1,2}(?:[:.]\\d{2})?)\\b", RegexOption.IGNORE_CASE),
            Regex("\\b(?:at\\s+)(noon|midnight|\\d{1,2}(?:[:.]\\d{2})?)\\b", RegexOption.IGNORE_CASE),
            Regex("(?:सुबह|शाम|रात|दोपहर)\\s*\\d{1,2}(?:[:.]\\d{2})?\\s*(?:बजे)?"),
            Regex("\\d{1,2}(?:[:.]\\d{2})?\\s*बजे")
        )
        for (pat in timePatterns) {
            val match = pat.find(working)
            if (match != null) {
                val parsed = parseSpokenTimeToHHmm(match.value.replace("at ", "", ignoreCase = true).replace("बजे", "").trim())
                if (parsed != null) {
                    extractedTime = parsed
                    working = working.removeRange(match.range).replace(Regex("\\s+"), " ").trim()
                    break
                }
            }
        }

        // 2. Extract explicit dosage portion e.g. "500 mg", "500mg", "1 tablet", "500 मिलीग्राम", "1 गोली"
        var extractedDosage: String? = null
        val dosagePattern = Regex(
            "\\b(\\d+(?:\\.\\d+)?\\s*(?:mg|mcg|g|gram|grams|ml|tablet|tablets|tab|tabs|pill|pills|capsule|capsules|drop|drops|iu)|(?:one|two|three|half|ek|do)\\s+(?:tablet|tablets|pill|pills|capsule|capsules|spoon))\\b|\\d+(?:\\.\\d+)?\\s*(?:मिलीग्राम|एमजी|गोली|चम्मच)",
            RegexOption.IGNORE_CASE
        )
        val doseMatch = dosagePattern.find(working)
        if (doseMatch != null) {
            extractedDosage = doseMatch.value.replace(Regex("\\s+"), " ").trim()
            working = working.removeRange(doseMatch.range).replace(Regex("\\s+"), " ").trim()
        }

        // 2b. Extract optional explicit pill color ONLY if stated (e.g., "custom color pink", "color #FF5722", "pink pill")
        var extractedColor: String? = null
        val colorNames = "red|white|blue|yellow|green|pink|purple|violet|orange|teal|brown|black|navy|maroon|peach|lavender|grey|gray|amber|cyan"
        val explicitColorPatterns = listOf(
            Regex("\\b(?:custom\\s+)?color\\s+(#[0-9a-fA-F]{6}|[a-zA-Z]{3,16})\\b", RegexOption.IGNORE_CASE),
            Regex("\\b($colorNames)\\s+(?:color|colour|pill|tablet)\\b", RegexOption.IGNORE_CASE)
        )
        for (pat in explicitColorPatterns) {
            val cm = pat.find(working)
            if (cm != null) {
                extractedColor = normalizeColorLabel(cm.groupValues[1])
                working = working.removeRange(cm.range).replace(Regex("\\s+"), " ").trim()
                break
            }
        }

        // 3. Strip known command boilerplate from remaining text to get medicine name (only if meaningful text remains)
        val cleanedName = working
            .replace(Regex("^(hey|hi|ok|okay|please)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\b(add a new medication|add new medication|add a medication|add medication|add a new medicine|add new medicine|add a medicine|add medicine|add new med|add med|add pill|add tablet|schedule|create medicine|add)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\b(a new|new|my)\\s+(medicine|medication|med|pill|tablet)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\b(medicine|medication|tablet|pill)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("(नई दवाई|नई दवा|दवाई जोड़ें|दवाई जोड़ो|दवा जोड़ें|दवा जोड़ो|जोड़ें|जोड़ो|dawai jodo)"), "")
            .replace(Regex("^(for|to|of)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\b(at|for|with|take|everyday|daily|every day|को|के लिए)\\b\\s*$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        val finalName = if (cleanedName.length >= 2 && !cleanedName.all { it.isDigit() } && !isCancelCommand(cleanedName)) {
            cleanedName.split(" ").joinToString(" ") { w ->
                if (w.length in 2..3 && w == w.uppercase(Locale.ROOT)) w
                else w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
            }
        } else null

        return ParsedMedicineFields(
            name = finalName,
            dosage = extractedDosage,
            timeHHmm = extractedTime,
            pillColor = extractedColor
        )
    }

    private fun normalizeColorLabel(rawColor: String): String {
        val trimmed = rawColor.trim()
        if (trimmed.startsWith("#")) return trimmed.uppercase(Locale.ROOT)
        return trimmed.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
    }

    fun extractPatientFieldsFromSentence(raw: String): ParsedPatientFields {
        var working = raw.replace(Regex("[,!?.।]+"), " ").replace(Regex("\\s+"), " ").trim()
        if (working.isBlank()) return ParsedPatientFields()
        val norm = normalize(working)
        if (addPatientPhrases.any { norm == it }) return ParsedPatientFields()

        var phone: String? = null
        val phoneMatch = Regex("(?:\\+?\\d[\\d\\s-]{7,14}\\d)").find(working)
        if (phoneMatch != null) {
            phone = phoneMatch.value.replace(Regex("\\s+"), " ").trim()
            working = working.removeRange(phoneMatch.range).replace(Regex("\\s+"), " ").trim()
        }

        var ageText: String? = null
        val ageMatch = Regex("\\b(?:age|aged|उम्र)\\s*(?:is\\s*)?(\\d{1,3})\\b|\\b(\\d{1,3})\\s*(?:years old|yrs old|yrs|साल)\\b", RegexOption.IGNORE_CASE).find(working)
        if (ageMatch != null) {
            val digits = ageMatch.groupValues.drop(1).firstOrNull { it.isNotBlank() }
            val ageInt = digits?.toIntOrNull()
            if (ageInt != null && ageInt in 1..120) {
                ageText = ageInt.toString()
                working = working.removeRange(ageMatch.range).replace(Regex("\\s+"), " ").trim()
            }
        }

        val cleaned = working
            .replace(Regex("\\b(add a new patient|add new patient|add a patient|add patient|new patient|create patient|named|called)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("(नया मरीज जोड़ें|नया मरीज जोड़ो|नया मरीज़ जोड़ें|नया मरीज़ जोड़ो|मरीज जोड़ें|मरीज जोड़ो|मरीज़ जोड़ें|मरीज़ जोड़ो|नया मरीज)"), "")
            .replace(Regex("\\b(phone|number|with|and|की|का)\\b\\s*$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        val name = parseSpokenPersonName(cleaned)
        return ParsedPatientFields(name = name, ageText = ageText, phone = phone)
    }

    fun extractGuardianFieldsFromSentence(raw: String): ParsedGuardianFields {
        var working = raw.replace(Regex("[,!?.।]+"), " ").replace(Regex("\\s+"), " ").trim()
        if (working.isBlank()) return ParsedGuardianFields()
        val norm = normalize(working)
        if (addGuardianPhrases.any { norm == it }) return ParsedGuardianFields()

        var phone: String? = null
        val phoneMatch = Regex("(?:\\+?\\d[\\d\\s-]{7,14}\\d)").find(working)
        if (phoneMatch != null) {
            phone = phoneMatch.value.replace(Regex("\\s+"), " ").trim()
            working = working.removeRange(phoneMatch.range).replace(Regex("\\s+"), " ").trim()
        }

        var relationship: String? = null
        val relKeywords = listOf(
            "daughter" to "Daughter", "son" to "Son", "wife" to "Wife", "husband" to "Husband",
            "spouse" to "Spouse", "mother" to "Mother", "father" to "Father",
            "sister" to "Sister", "brother" to "Brother", "nurse" to "Nurse",
            "doctor" to "Doctor", "caregiver" to "Caregiver", "friend" to "Friend",
            "बेटी" to "Daughter", "बेटा" to "Son", "पत्नी" to "Wife", "पति" to "Husband",
            "माँ" to "Mother", "पिता" to "Father", "बहन" to "Sister", "भाई" to "Brother"
        )
        for ((kw, canonical) in relKeywords) {
            val regex = Regex("\\b$kw\\b|$kw", RegexOption.IGNORE_CASE)
            val m = regex.find(working)
            if (m != null) {
                relationship = canonical
                working = working.removeRange(m.range).replace(Regex("\\s+"), " ").trim()
                break
            }
        }

        val cleaned = working
            .replace(Regex("\\b(add a new guardian|add new guardian|add a guardian|add guardian|new guardian|add caregiver|named|called|phone|number|as|my)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("(नया अभिभावक जोड़ें|नया अभिभावक जोड़ो|अभिभावक जोड़ें|अभिभावक जोड़ो|गार्जियन जोड़ें|गार्जियन जोड़ो|नया अभिभावक)"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        val name = parseSpokenPersonName(cleaned)
        return ParsedGuardianFields(name = name, relationship = relationship, phone = phone)
    }

    fun parseTimedReminderCommand(raw: String, nowMs: Long = System.currentTimeMillis()): ParsedTimedReminder {
        var working = raw.replace(Regex("[,!?.।]+"), " ").replace(Regex("\\s+"), " ").trim()
        if (working.isBlank()) return ParsedTimedReminder()

        var triggerAtMs: Long? = null
        var delayLabel = ""

        // 1. Relative minutes: "in 5 minutes", "5 mins", "5 मिनट में"
        val enMinMatch = Regex("\\b(?:in|after)\\s+(\\d+|one|two|three|four|five|ten|fifteen|twenty|thirty|forty|fifty)\\s*(?:minutes?|mins?)\\b", RegexOption.IGNORE_CASE).find(working)
        val hiMinMatch = Regex("(\\d+)\\s*(?:मिनट)\\s*(?:में|बाद)?").find(working)
        // 2. Relative hours: "in 2 hours", "2 hrs", "2 घंटे में"
        val enHrMatch = Regex("\\b(?:in|after)\\s+(\\d+|one|two|three|four|five|six|eight|twelve)\\s*(?:hours?|hrs?)\\b", RegexOption.IGNORE_CASE).find(working)
        val hiHrMatch = Regex("(\\d+)\\s*(?:घंटे|घंटा)\\s*(?:में|बाद)?").find(working)

        if (enMinMatch != null) {
            val valStr = enMinMatch.groupValues[1]
            val mins = valStr.toIntOrNull() ?: parseSpokenWordNumber(valStr.lowercase(Locale.ROOT)) ?: 0
            if (mins in 1..720) {
                triggerAtMs = nowMs + mins.toLong() * 60_000L
                delayLabel = "in $mins minute${if (mins == 1) "" else "s"}"
                working = working.removeRange(enMinMatch.range).replace(Regex("\\s+"), " ").trim()
            }
        } else if (hiMinMatch != null) {
            val mins = hiMinMatch.groupValues[1].toIntOrNull() ?: 0
            if (mins in 1..720) {
                triggerAtMs = nowMs + mins.toLong() * 60_000L
                delayLabel = "in $mins minute${if (mins == 1) "" else "s"}"
                working = working.removeRange(hiMinMatch.range).replace(Regex("\\s+"), " ").trim()
            }
        } else if (enHrMatch != null) {
            val valStr = enHrMatch.groupValues[1]
            val hrs = valStr.toIntOrNull() ?: parseSpokenWordNumber(valStr.lowercase(Locale.ROOT)) ?: 0
            if (hrs in 1..24) {
                triggerAtMs = nowMs + hrs.toLong() * 3_600_000L
                delayLabel = "in $hrs hour${if (hrs == 1) "" else "s"}"
                working = working.removeRange(enHrMatch.range).replace(Regex("\\s+"), " ").trim()
            }
        } else if (hiHrMatch != null) {
            val hrs = hiHrMatch.groupValues[1].toIntOrNull() ?: 0
            if (hrs in 1..24) {
                triggerAtMs = nowMs + hrs.toLong() * 3_600_000L
                delayLabel = "in $hrs hour${if (hrs == 1) "" else "s"}"
                working = working.removeRange(hiHrMatch.range).replace(Regex("\\s+"), " ").trim()
            }
        } else {
            // 3. Explicit clock time: "at 6:30 PM", "शाम 6:30 बजे"
            val clockMatch = Regex("(?:at\\s+)?((?:su?bah|shaam|raat|dopahar|morning|evening|night|afternoon|सुबह|शाम|रात|दोपहर)?\\s*\\d{1,2}(?::\\d{2})?\\s*(?:a\\.?m\\.?|p\\.?m\\.?|am|pm|बजे))|\\b(noon|midnight)\\b", RegexOption.IGNORE_CASE)
                .find(working)
            if (clockMatch != null) {
                val hhmm = parseSpokenTimeToHHmm(clockMatch.value.replace("at ", "", ignoreCase = true).replace("बजे", "").trim())
                if (hhmm != null) {
                    val computed = EarlyReminderScheduler.computeScheduledTimeMs(
                        hhmm = hhmm,
                        nowMs = nowMs,
                        scheduleNextIfPastToday = true
                    )
                    triggerAtMs = computed
                    delayLabel = "at ${formatTime12Hour(hhmm)}"
                    working = working.removeRange(clockMatch.range).replace(Regex("\\s+"), " ").trim()
                }
            }
        }

        // Optional dosage in reminder phrase e.g. "Metformin 500 mg"
        var dosage = ""
        val doseMatch = Regex("\\b\\d+(?:\\.\\d+)?\\s*(?:mg|mcg|ml|tablet|tablets|pill|pills|capsule|capsules)\\b", RegexOption.IGNORE_CASE).find(working)
        if (doseMatch != null) {
            dosage = doseMatch.value.trim()
            working = working.removeRange(doseMatch.range).replace(Regex("\\s+"), " ").trim()
        }

        val cleanedMed = working
            .replace(Regex("^(hey|ok|okay|please)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\b(remind me to take|remind me to|remind me|set a reminder to take|set a reminder for|set reminder for|set reminder|to take|for taking|for)\\b", RegexOption.IGNORE_CASE), "")
            .replace(Regex("(लेने की याद दिलाना|लेने की याद दिलाओ|याद दिलाना|याद दिलाओ|याद दिला दें|याद दिलाएं|रिमाइंडर सेट करें|रिमाइंडर लगाओ|दवा|दवाई)"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        val medName = if (cleanedMed.length >= 2 && !cleanedMed.all { it.isDigit() } && !isCancelCommand(cleanedMed)) {
            cleanedMed.split(" ").joinToString(" ") { w ->
                w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
            }
        } else null

        return ParsedTimedReminder(
            medicineName = medName,
            dosage = dosage,
            triggerAtMs = triggerAtMs,
            delayLabel = delayLabel
        )
    }

    fun parseSpokenPersonName(raw: String): String? {
        val cleaned = raw
            .replace(Regex("[,!?.।]+"), " ")
            .replace(Regex("^(name is|the name is|my name is|patient name is|guardian name is|call him|call her|नाम है|नाम)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.length < 2 || isCancelCommand(cleaned)) return null
        if (cleaned.all { it.isDigit() }) return null
        return cleaned.split(" ").joinToString(" ") { w ->
            w.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
        }
    }

    fun parseFieldCorrection(raw: String): ParsedCorrection? {
        val lower = raw.trim().lowercase(Locale.ROOT)
        if (!lower.contains("change") && !lower.contains("make it") && !lower.contains("update") && !lower.contains("बदल")) {
            return null
        }
        return when {
            lower.contains("time") || lower.contains("समय") || lower.contains("बजे") -> {
                val t = parseSpokenTimeToHHmm(raw) ?: return null
                ParsedCorrection("time", t)
            }
            lower.contains("dose") || lower.contains("dosage") || lower.contains("खुराक") -> {
                val d = parseSpokenDosage(raw.replace(Regex("^.*?(to|कर दो)\\s+", RegexOption.IGNORE_CASE), "")) ?: return null
                ParsedCorrection("dosage", d)
            }
            lower.contains("name") || lower.contains("नाम") -> {
                val afterTo = raw.replace(Regex("^.*?(to|नाम)\\s+", RegexOption.IGNORE_CASE), "").trim()
                val n = parseSpokenMedicineName(afterTo) ?: return null
                ParsedCorrection("name", n)
            }
            lower.contains("color") || lower.contains("colour") || lower.contains("रंग") -> {
                val afterTo = raw
                    .replace(Regex("^.*?(?:(?:color|colour|रंग)(?:\\s+(?:to|is))?|\\bto)\\s+", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("[,!?.।]+$"), "")
                    .trim()
                if (afterTo.length < 2) return null
                ParsedCorrection("color", normalizeColorLabel(afterTo))
            }
            lower.contains("phone") || lower.contains("number") || lower.contains("फोन") -> {
                val p = Regex("[+\\d][\\d\\s-]{6,14}").find(raw)?.value?.trim() ?: return null
                ParsedCorrection("phone", p)
            }
            else -> null
        }
    }

    private fun consonantSkeleton(s: String): String {
        return s.lowercase(Locale.ROOT)
            .replace("ph", "f")
            .replace("ck", "k")
            .replace("c", "k")
            .replace("q", "k")
            .replace(Regex("[aeiouywh\\s]+"), "")
    }

    private fun transliterateDevanagariToLatin(input: String): String {
        if (input.none { it in '\u0900'..'\u097F' }) return input
        val sb = StringBuilder()
        for (ch in input) {
            when (ch) {
                'अ' -> sb.append('a')
                'आ', 'ा' -> sb.append('a')
                'इ', 'ई', 'ि', 'ी' -> sb.append('i')
                'उ', 'ऊ', 'ु', 'ू' -> sb.append('u')
                'ए', 'ऐ', 'े', 'ै' -> sb.append('e')
                'ओ', 'औ', 'ो', 'ौ' -> sb.append('o')
                'क', 'ख' -> sb.append('k')
                'ग', 'घ' -> sb.append('g')
                'च', 'छ' -> sb.append("ch")
                'ज', 'झ', '\u095B' -> sb.append('j')
                'ट', 'ठ', 'त', 'थ' -> sb.append('t')
                'ड', 'ढ', 'द', 'ध' -> sb.append('d')
                'ण', 'न' -> sb.append('n')
                'प' -> sb.append('p')
                'फ', '\u095E' -> sb.append('f')
                'ब', 'भ' -> sb.append('b')
                'म' -> sb.append('m')
                'य' -> sb.append('y')
                'र' -> sb.append('r')
                'ल' -> sb.append('l')
                'व' -> sb.append('v')
                'श', 'ष', 'स' -> sb.append('s')
                'ह' -> sb.append('h')
                'ं' -> sb.append('n')
                '्', '़' -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(
                    curr[j - 1] + 1,
                    prev[j] + 1,
                    prev[j - 1] + cost
                )
            }
            System.arraycopy(curr, 0, prev, 0, prev.size)
        }
        return prev[b.length]
    }
}

package com.example.services

import com.example.data.model.AccessibilitySettings
import com.example.data.model.FontSizeOption

object DisabilityCatalog {
    const val OTHER_OPTION = "Other (type it yourself)"
    const val NONE_OPTION = "None"
    const val PREFER_NOT_TO_SAY = "Prefer not to say"

    val quickConditionChips: List<String> = listOf(
        "Diabetes",
        "High blood pressure",
        "Heart disease",
        "Asthma",
        "Thyroid",
        "Arthritis"
    )

    val allDisabilityOptions: List<String> = listOf(
        "Blindness / Low vision",
        "Deaf / Hard of hearing",
        "Speech and language disability",
        "Locomotor disability (limited movement / walking)",
        "Cerebral palsy",
        "Muscular dystrophy",
        "Parkinson's disease / Multiple sclerosis / other chronic neurological condition",
        "Intellectual disability",
        "Specific learning disability (for example dyslexia)",
        "Autism spectrum disorder",
        "Mental illness",
        "Haemophilia / Thalassemia / Sickle cell disease",
        "Dwarfism",
        "Acid attack survivor",
        "Multiple disabilities",
        OTHER_OPTION,
        NONE_OPTION,
        PREFER_NOT_TO_SAY
    )

    fun toggleDisabilitySelection(current: List<String>, option: String): List<String> {
        return when (option) {
            NONE_OPTION, PREFER_NOT_TO_SAY -> {
                if (option in current) emptyList() else listOf(option)
            }
            else -> {
                val cleaned = current.filter { it != NONE_OPTION && it != PREFER_NOT_TO_SAY }
                if (option in cleaned) cleaned - option else cleaned + option
            }
        }
    }

    /**
     * Generates non-forced suggested AccessibilitySettings from government-form disability items.
     */
    fun suggestAccessibility(
        base: AccessibilitySettings,
        disabilities: List<String>
    ): AccessibilitySettings {
        if (disabilities.isEmpty() || NONE_OPTION in disabilities || PREFER_NOT_TO_SAY in disabilities) {
            return base
        }

        var suggested = base
        val hasVision = disabilities.any {
            it.contains("Blindness", ignoreCase = true) ||
                it.contains("Low vision", ignoreCase = true) ||
                it.contains("Acid attack", ignoreCase = true) ||
                it.contains("Multiple disabilities", ignoreCase = true)
        }
        val hasHearing = disabilities.any {
            it.contains("Deaf", ignoreCase = true) ||
                it.contains("Hard of hearing", ignoreCase = true)
        }
        val hasMotor = disabilities.any {
            it.contains("Locomotor", ignoreCase = true) ||
                it.contains("Cerebral palsy", ignoreCase = true) ||
                it.contains("Muscular dystrophy", ignoreCase = true) ||
                it.contains("Parkinson", ignoreCase = true) ||
                it.contains("Dwarfism", ignoreCase = true) ||
                it.contains("Multiple disabilities", ignoreCase = true)
        }
        val hasCognitiveOrLearning = disabilities.any {
            it.contains("Intellectual", ignoreCase = true) ||
                it.contains("Specific learning", ignoreCase = true) ||
                it.contains("Autism", ignoreCase = true) ||
                it.contains("Multiple disabilities", ignoreCase = true)
        }

        if (hasVision) {
            suggested = suggested.copy(
                ttsEnabled = true,
                fontSize = FontSizeOption.EXTRA_LARGE,
                largeButtonMode = true
            )
        }
        if (hasHearing) {
            suggested = suggested.copy(
                visualFlashingAlert = true,
                vibrationEnabled = true
            )
        }
        if (hasMotor) {
            suggested = suggested.copy(
                largeButtonMode = true,
                confirmationSafeguard = true
            )
        }
        if (hasCognitiveOrLearning) {
            suggested = suggested.copy(
                simplifiedMode = true,
                ttsEnabled = true,
                fontSize = if (suggested.fontSize == FontSizeOption.EXTRA_LARGE) FontSizeOption.EXTRA_LARGE else FontSizeOption.LARGE
            )
        }
        return suggested
    }
}

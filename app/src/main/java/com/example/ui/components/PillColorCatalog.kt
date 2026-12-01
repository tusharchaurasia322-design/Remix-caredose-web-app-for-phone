package com.example.ui.components

import androidx.compose.ui.graphics.Color

data class PillColorSwatch(
    val name: String,
    val color: Color
)

object PillColorCatalog {
    val presetColors: List<PillColorSwatch> = listOf(
        PillColorSwatch("Red", Color(0xFFDC2626)),
        PillColorSwatch("White", Color(0xFFF8FAFC)),
        PillColorSwatch("Blue", Color(0xFF2563EB)),
        PillColorSwatch("Yellow", Color(0xFFEAB308)),
        PillColorSwatch("Green", Color(0xFF16A34A))
    )

    val customQuickSwatches: List<PillColorSwatch> = listOf(
        PillColorSwatch("Pink", Color(0xFFEC4899)),
        PillColorSwatch("Purple", Color(0xFF9333EA)),
        PillColorSwatch("Teal", Color(0xFF0D9488)),
        PillColorSwatch("Orange", Color(0xFFEA580C)),
        PillColorSwatch("Brown", Color(0xFF92400E)),
        PillColorSwatch("Navy", Color(0xFF1E3A8A))
    )

    private val namedColorMap: Map<String, Color> = (presetColors + customQuickSwatches).associate {
        it.name.lowercase() to it.color
    } + mapOf(
        "maroon" to Color(0xFF881337),
        "peach" to Color(0xFFFB923C),
        "violet" to Color(0xFF7C3AED),
        "lavender" to Color(0xFFA78BFA),
        "cyan" to Color(0xFF06B6D4),
        "amber" to Color(0xFFD97706),
        "black" to Color(0xFF1E293B),
        "grey" to Color(0xFF64748B),
        "gray" to Color(0xFF64748B),
        "gold" to Color(0xFFCA8A04),
        "beige" to Color(0xFFD6D3D1)
    )

    fun isPresetColor(pillColor: String?): Boolean {
        val clean = pillColor?.trim().orEmpty()
        return presetColors.any { it.name.equals(clean, ignoreCase = true) }
    }

    fun resolveColorOrNull(pillColor: String?): Color? {
        val raw = pillColor?.trim().orEmpty()
        if (raw.isBlank()) return null
        namedColorMap[raw.lowercase()]?.let { return it }

        val hexCandidate = if (raw.startsWith("#")) raw.substring(1) else raw
        if (hexCandidate.length == 6 || hexCandidate.length == 8) {
            val parsedLong = hexCandidate.toLongOrNull(16) ?: return null
            val argb = if (hexCandidate.length == 6) {
                (0xFF000000L or parsedLong).toInt()
            } else {
                parsedLong.toInt()
            }
            return Color(argb)
        }
        return null
    }
}

package org.chethan.torrentx

import android.content.Context
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * Palette derived from the wallpaper-seeded Material You tonal resources
 * (`android.R.color.system_accent1/2/3` and `system_neutral1/2`), available
 * since Android 12 (API 31). Tone mapping follows Material 3 dynamic schemes:
 * light theme uses accent tone 40 / neutral tone 10, dark theme accent tone 80
 * / neutral tone 90.
 */
data class DynPalette(
    val accent: Color,
    val accent2: Color,
    val teal: Color,
    val ink: Color,
    val sub: Color,
    val bgTop: Color,
    val bgBottom: Color,
    val plainBg: Color,
    val glassTint: Color,
    val cardTint: Color,
)

/** Null on API < 31 or when the system overlay has no dynamic palette. */
fun loadDynamicPalette(context: Context, light: Boolean): DynPalette? {
    if (Build.VERSION.SDK_INT < 31) return null
    fun c(id: Int): Color? = runCatching { Color(context.getColor(id)) }.getOrNull()
    return if (light) {
        val accent = c(android.R.color.system_accent1_600) ?: return null
        val accent2 = c(android.R.color.system_accent3_600) ?: accent
        val teal = c(android.R.color.system_accent2_600) ?: accent
        val ink = c(android.R.color.system_neutral1_900) ?: Color(0xFF121A2B)
        val sub = c(android.R.color.system_neutral2_700) ?: Color(0xFF4A5672)
        val bgTop = c(android.R.color.system_neutral1_10) ?: Color(0xFFF6F8FF)
        val bgBottom = c(android.R.color.system_neutral1_50) ?: Color(0xFFE8EDFA)
        DynPalette(
            accent = accent,
            accent2 = accent2,
            teal = teal,
            ink = ink,
            sub = sub,
            bgTop = bgTop,
            bgBottom = bgBottom,
            plainBg = bgTop,
            glassTint = Color(0x33FFFFFF),
            cardTint = Color(0x2EFFFFFF),
        )
    } else {
        val accent = c(android.R.color.system_accent1_200) ?: return null
        val accent2 = c(android.R.color.system_accent3_200) ?: accent
        val teal = c(android.R.color.system_accent2_200) ?: accent
        val ink = c(android.R.color.system_neutral1_100) ?: Color(0xFFE9EEFA)
        val sub = c(android.R.color.system_neutral2_300) ?: Color(0xFFA8B5D1)
        val bgTop = c(android.R.color.system_neutral1_900) ?: Color(0xFF0B1226)
        DynPalette(
            accent = accent,
            accent2 = accent2,
            teal = teal,
            ink = ink,
            sub = sub,
            bgTop = bgTop,
            bgBottom = lerp(bgTop, Color.Black, 0.55f),
            plainBg = lerp(bgTop, Color.Black, 0.30f),
            // ponytail: neutral glass tint, not derived from wallpaper; tint from accent if surfaces should pick up the seed hue
            glassTint = Color(0x33101830),
            cardTint = Color(0x2E101830),
        )
    }
}

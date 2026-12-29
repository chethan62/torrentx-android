package org.chethan.torrentx

import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb

/**
 * Palette seeded from the current wallpaper's [WallpaperManager.WallpaperColors]
 * (primary / secondary / tertiary), which every wallpaper source populates on
 * Android 8.1+ — including ColorOS/OxygenOS, where the AOSP dynamic-colour RROs
 * (`system_accent1_*`) are not wallpaper-driven. Tones are derived by mixing the
 * seed towards white/black so light and dark themes keep readable contrast.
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

/** Null when no wallpaper colours are available and no RRO palette exists. */
fun loadDynamicPalette(context: Context, light: Boolean): DynPalette? {
    if (Build.VERSION.SDK_INT < 27) return null
    val colors = runCatching {
        val wm = WallpaperManager.getInstance(context)
        wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
            ?: wm.getWallpaperColors(WallpaperManager.FLAG_LOCK)
    }.getOrNull()
    if (colors != null) {
        val seed = Color(colors.primaryColor.toArgb())
        val secondary = if (Build.VERSION.SDK_INT >= 31) {
            colors.secondaryColor?.let { runCatching { Color(it.toArgb()) }.getOrNull() }
        } else null
        val tertiary = if (Build.VERSION.SDK_INT >= 31) {
            colors.tertiaryColor?.let { runCatching { Color(it.toArgb()) }.getOrNull() }
        } else null
        return paletteFromSeed(seed, secondary, tertiary, light)
    }
    return if (Build.VERSION.SDK_INT >= 31) legacyRroPalette(context, light) else null
}

internal fun paletteFromSeed(seed: Color, secondary0: Color?, tertiary0: Color?, light: Boolean): DynPalette {
    val secondary = secondary0 ?: hueShift(seed, 42f)
    val tertiary = tertiary0 ?: hueShift(seed, -48f)
    return if (light) {
        val accent = ensureDarkContrast(seed)
        DynPalette(
            accent = accent,
            accent2 = ensureDarkContrast(tertiary),
            teal = ensureDarkContrast(secondary),
            ink = lerp(seed, Color.Black, 0.82f),
            sub = lerp(seed, Color(0xFF4A5672), 0.72f),
            bgTop = lerp(Color(0xFFFEFDFF), seed, 0.06f),
            bgBottom = lerp(Color(0xFFF1F1F7), seed, 0.13f),
            plainBg = lerp(Color(0xFFF8F8FC), seed, 0.07f),
            glassTint = Color(0x33FFFFFF),
            cardTint = Color(0x2EFFFFFF),
        )
    } else {
        DynPalette(
            accent = lerp(seed, Color.White, 0.58f),
            accent2 = lerp(tertiary, Color.White, 0.58f),
            teal = lerp(secondary, Color.White, 0.48f),
            ink = lerp(seed, Color(0xFFF2F4FA), 0.92f),
            sub = lerp(seed, Color(0xFFB6BECE), 0.82f),
            bgTop = lerp(Color(0xFF14151A), seed, 0.13f),
            bgBottom = lerp(Color(0xFF06070A), seed, 0.05f),
            plainBg = lerp(Color(0xFF0B0C10), seed, 0.09f),
            // ponytail: neutral glass tint, not derived from wallpaper; tint from accent if surfaces should pick up the seed hue
            glassTint = Color(0x33101830),
            cardTint = Color(0x2E101830),
        )
    }
}

/** Keep a light-theme accent dark enough to read on pale surfaces. */
private fun ensureDarkContrast(c: Color): Color =
    if (c.luminance() > 0.40f) lerp(c, Color.Black, 0.45f) else c

/** Pure-Kotlin hue rotation (no android.graphics.Color, so it runs in JVM tests). */
private fun hueShift(c: Color, deg: Float): Color {
    val r = c.red
    val g = c.green
    val b = c.blue
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val d = max - min
    val h0 = when {
        d == 0f -> 0f
        max == r -> ((g - b) / d) % 6f
        max == g -> (b - r) / d + 2f
        else -> (r - g) / d + 4f
    } * 60f
    val h = (h0 + deg + 360f) % 360f
    val sat = if (max == 0f) 0f else (d / max).coerceAtLeast(0.25f)
    val v = max.coerceIn(0.35f, 0.85f)
    return Color.hsv(h, sat, v)
}

/** Fallback: platform Material You tonal resources (Android 12+ dynamic colour RROs). */
private fun legacyRroPalette(context: Context, light: Boolean): DynPalette? {
    fun c(id: Int): Color? = runCatching { Color(context.getColor(id)) }.getOrNull()
    return if (light) {
        val accent = c(android.R.color.system_accent1_600) ?: return null
        DynPalette(
            accent = accent,
            accent2 = c(android.R.color.system_accent3_600) ?: accent,
            teal = c(android.R.color.system_accent2_600) ?: accent,
            ink = c(android.R.color.system_neutral1_900) ?: Color(0xFF121A2B),
            sub = c(android.R.color.system_neutral2_700) ?: Color(0xFF4A5672),
            bgTop = c(android.R.color.system_neutral1_10) ?: Color(0xFFF6F8FF),
            bgBottom = c(android.R.color.system_neutral1_50) ?: Color(0xFFE8EDFA),
            plainBg = c(android.R.color.system_neutral1_10) ?: Color(0xFFF6F8FF),
            glassTint = Color(0x33FFFFFF),
            cardTint = Color(0x2EFFFFFF),
        )
    } else {
        val accent = c(android.R.color.system_accent1_200) ?: return null
        val bgTop = c(android.R.color.system_neutral1_900) ?: Color(0xFF0B1226)
        DynPalette(
            accent = accent,
            accent2 = c(android.R.color.system_accent3_200) ?: accent,
            teal = c(android.R.color.system_accent2_200) ?: accent,
            ink = c(android.R.color.system_neutral1_100) ?: Color(0xFFE9EEFA),
            sub = c(android.R.color.system_neutral2_300) ?: Color(0xFFA8B5D1),
            bgTop = bgTop,
            bgBottom = lerp(bgTop, Color.Black, 0.55f),
            plainBg = lerp(bgTop, Color.Black, 0.30f),
            glassTint = Color(0x33101830),
            cardTint = Color(0x2E101830),
        )
    }
}

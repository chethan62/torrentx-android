package org.chethan.torrentx

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DynamicPaletteTest {
    private val purple = Color(0xFF715CAA)
    private val deepBlue = Color(0xFF244A83)
    private val orange = Color(0xFFE35C3D)

    @Test
    fun darkPaletteLightensAccentAndKeepsSurfaceDark() {
        val p = paletteFromSeed(purple, orange, null, light = false)
        assertTrue(p.accent.luminance() > purple.luminance() + 0.2f)
        assertTrue(p.bgTop.luminance() < 0.10f)
        assertTrue(p.ink.luminance() > 0.75f)
        assertNotEquals(p.accent, p.accent2)
    }

    @Test
    fun lightPaletteDarkensBrightSeedsAndKeepsSurfaceLight() {
        val bright = paletteFromSeed(Color(0xFFFFE066), null, null, light = true)
        assertTrue(bright.accent.luminance() < 0.35f)
        assertTrue(bright.bgTop.luminance() > 0.85f)
        assertTrue(bright.sub.luminance() < 0.55f)
        val dark = paletteFromSeed(deepBlue, null, null, light = true)
        assertEquals(deepBlue, dark.accent)
        assertTrue(dark.ink.luminance() < 0.08f)
    }

    @Test
    fun differentWallpaperSeedsGiveDifferentPalettes() {
        val a = paletteFromSeed(purple, null, null, light = false)
        val b = paletteFromSeed(deepBlue, null, null, light = false)
        assertNotEquals(a.accent, b.accent)
        assertNotEquals(a.bgTop, b.bgTop)
    }
}

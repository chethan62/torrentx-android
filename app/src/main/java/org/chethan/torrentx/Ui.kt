package org.chethan.torrentx

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.shapes.RoundedRectangle

/** Theme state: the liquid-glass setting and the dark/light choice drive every colour. */
internal object AppTheme {
    var light by mutableStateOf(false)
}

internal val BgTop get() = if (AppTheme.light) Color(0xFFF6F8FF) else Color(0xFF0B1226)
internal val BgBottom get() = if (AppTheme.light) Color(0xFFE8EDFA) else Color(0xFF070B16)
internal val PlainBg get() = if (AppTheme.light) Color(0xFFF1F4FB) else Color(0xFF0B1020)
internal val Accent get() = if (AppTheme.light) Color(0xFF2F6BFF) else Color(0xFF7AA2FF)
internal val Accent2 get() = if (AppTheme.light) Color(0xFF7C5CFF) else Color(0xFF9C7CFF)
internal val Teal get() = if (AppTheme.light) Color(0xFF0E9F6E) else Color(0xFF3FD6A8)
internal val Ink get() = if (AppTheme.light) Color(0xFF121A2B) else Color(0xFFE9EEFA)
internal val Sub get() = if (AppTheme.light) Color(0xFF55617F) else Color(0xFF9AA7C4)
internal val GlassTint get() = if (AppTheme.light) Color(0x33FFFFFF) else Color(0x33101830)
internal val CardTint get() = if (AppTheme.light) Color(0x2EFFFFFF) else Color(0x2E101830)

/** User-tunable liquid-glass parameters (Settings → Appearance). */
data class GlassCfg(
    val enabled: Boolean = true,
    val blur: Float = 16f,
    val lensHeight: Float = 12f,
    val lensAmount: Float = 26f,
    val chroma: Boolean = true,
)

/** Liquid glass surface, or a plain translucent card when glass is disabled. */
internal fun Modifier.glass(backdrop: LayerBackdrop, radius: Dp, tint: Color, cfg: GlassCfg): Modifier =
    if (!cfg.enabled) {
        // Plain theme: flat opaque surfaces (accent chips keep a tinted fill).
        val plain = if (AppTheme.light) Color(0xFFE6EBF7) else Color(0xFF151D31)
        val c = if (tint.alpha >= 0.30f) {
            tint.copy(alpha = if (AppTheme.light) 0.55f else 0.80f)
        } else {
            plain
        }
        background(color = c, shape = RoundedCornerShape(radius))
    } else {
        drawBackdrop(
            backdrop = backdrop,
            shape = { RoundedRectangle(radius) },
            effects = {
                vibrancy()
                if (cfg.blur > 0f) blur(cfg.blur.dp.toPx())
                if (cfg.lensHeight > 0f && cfg.lensAmount > 0f) {
                    lens(
                        refractionHeight = cfg.lensHeight.dp.toPx(),
                        refractionAmount = cfg.lensAmount.dp.toPx(),
                        depthEffect = true,
                        chromaticAberration = cfg.chroma,
                    )
                }
            },
            highlight = { Highlight.Plain },
            onDrawSurface = { drawRect(tint) },
        )
    }

@Composable
internal fun Label(
    text: String,
    color: Color = Ink,
    size: Int = 14,
    weight: FontWeight = FontWeight.Normal,
    maxLines: Int = Int.MAX_VALUE,
    modifier: Modifier = Modifier,
) = BasicText(
    text = text,
    modifier = modifier,
    style = TextStyle(color = color, fontSize = size.sp, lineHeight = (size * 1.25f).sp, fontWeight = weight),
    maxLines = maxLines,
    overflow = TextOverflow.Ellipsis,
)

/** Small glass pill used for tabs, chips and buttons. */
@Composable
internal fun GlassChip(
    text: String,
    backdrop: LayerBackdrop,
    glass: GlassCfg,
    selected: Boolean = false,
    accent: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val tint = when {
        selected -> Accent.copy(alpha = 0.42f)
        accent -> Accent.copy(alpha = 0.26f)
        else -> GlassTint
    }
    Label(
        text = text,
        color = if (selected) Ink else Ink.copy(alpha = 0.92f),
        size = 13,
        weight = if (selected || accent) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1,
        modifier = modifier
            .widthIn(max = 340.dp)
            .glass(backdrop, 16.dp, tint, glass)
            .clickable { onClick() }
            .padding(horizontal = 13.dp, vertical = 8.dp),
    )
}

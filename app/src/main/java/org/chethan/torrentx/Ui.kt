package org.chethan.torrentx

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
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

internal val BgTop = Color(0xFF0B1226)
internal val BgBottom = Color(0xFF070B16)
internal val Accent = Color(0xFF7AA2FF)
internal val Accent2 = Color(0xFF9C7CFF)
internal val Teal = Color(0xFF3FD6A8)
internal val Ink = Color(0xFFE9EEFA)
internal val Sub = Color(0xFF9AA7C4)
internal val GlassTint = Color(0x33101830)
internal val CardTint = Color(0x2E101830)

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
        background(
            color = tint.copy(alpha = maxOf(tint.alpha * 2.2f, 0.42f)),
            shape = RoundedCornerShape(radius),
        )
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

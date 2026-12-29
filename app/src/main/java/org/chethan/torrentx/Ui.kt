package org.chethan.torrentx

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

/** Theme state: the liquid-glass setting, dark/light choice and wallpaper-derived palette drive every colour. */
internal object AppTheme {
    var light by mutableStateOf(false)
    var dynamic by mutableStateOf(false)
    var palette by mutableStateOf<DynPalette?>(null)

    /** Refresh the tonal palette for the chosen mode (reads wallpaper RRO colours). */
    fun update(context: android.content.Context, light: Boolean, dynamic: Boolean) {
        this.light = light
        this.dynamic = dynamic
        palette = if (dynamic) loadDynamicPalette(context, light) else null
    }
}

internal val BgTop get() = AppTheme.palette?.bgTop ?: if (AppTheme.light) Color(0xFFF6F8FF) else Color(0xFF0B1226)
internal val BgBottom get() = AppTheme.palette?.bgBottom ?: if (AppTheme.light) Color(0xFFE8EDFA) else Color(0xFF070B16)
internal val PlainBg get() = AppTheme.palette?.plainBg ?: if (AppTheme.light) Color(0xFFF1F4FB) else Color(0xFF0B1020)
internal val Accent get() = AppTheme.palette?.accent ?: if (AppTheme.light) Color(0xFF2F6BFF) else Color(0xFF7AA2FF)
internal val Accent2 get() = AppTheme.palette?.accent2 ?: if (AppTheme.light) Color(0xFF7C5CFF) else Color(0xFF9C7CFF)
internal val Teal get() = AppTheme.palette?.teal ?: if (AppTheme.light) Color(0xFF0E9F6E) else Color(0xFF3FD6A8)
internal val Ink get() = AppTheme.palette?.ink ?: if (AppTheme.light) Color(0xFF121A2B) else Color(0xFFE9EEFA)
internal val Sub get() = AppTheme.palette?.sub ?: if (AppTheme.light) Color(0xFF4A5672) else Color(0xFFA8B5D1)
internal val GlassTint get() = AppTheme.palette?.glassTint ?: if (AppTheme.light) Color(0x33FFFFFF) else Color(0x33101830)
internal val CardTint get() = AppTheme.palette?.cardTint ?: if (AppTheme.light) Color(0x2EFFFFFF) else Color(0x2E101830)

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

/** Vector icons (Material paths) so no UI glyph can fall back to tofu boxes. */
private fun vectorIcon(name: String, path: String, evenOdd: Boolean = false): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        pathData = addPathNodes(path),
        fill = SolidColor(Color.White),
        pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
    ).build()

internal val IcPlay: ImageVector by lazy { vectorIcon("Play", "M8 5v14l11-7z") }
internal val IcStar: ImageVector by lazy {
    vectorIcon("Star", "M12 17.27L18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21z")
}
internal val IcStarOutline: ImageVector by lazy {
    vectorIcon(
        "StarOutline",
        "M22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21 12 17.27 18.18 21l-1.64-7.03L22 9.24z" +
            "M12 15.4l-3.76 2.27 1-4.28-3.32-2.88 4.38-.38L12 6.1l1.71 4.04 4.38.38-3.32 2.88 1 4.28L12 15.4z",
        evenOdd = true,
    )
}
internal val IcHistory: ImageVector by lazy {
    vectorIcon(
        "History",
        "M13 3c-4.97 0-9 4.03-9 9H1l3.89 3.89.07.14L9 12H6c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7" +
            "c-1.93 0-3.68-.79-4.94-2.06l-1.42 1.42C8.27 19.99 10.51 21 13 21c4.97 0 9-4.03 9-9s-4.03-9-9-9z" +
            "M12 8v5l4.28 2.54.72-1.21-3.5-2.08V8H12z",
    )
}
internal val IcClose: ImageVector by lazy {
    vectorIcon("Close", "M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z")
}
internal val IcSearch: ImageVector by lazy {
    vectorIcon(
        "Search",
        "M15.5 14h-.79l-.28-.27C15.41 12.59 16 11.11 16 9.5 16 5.91 13.09 3 9.5 3S3 5.91 3 9.5 5.91 16 9.5 16" +
            "c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z",
    )
}
internal val IcArrowUp: ImageVector by lazy { vectorIcon("Seeds", "M12 7l7 10H5z") }
internal val IcArrowDown: ImageVector by lazy { vectorIcon("Peers", "M12 17L5 7h14z") }

@Composable
internal fun IconImage(icon: ImageVector, tint: Color, size: Int, desc: String? = null, modifier: Modifier = Modifier) =
    Image(
        imageVector = icon,
        contentDescription = desc,
        colorFilter = ColorFilter.tint(tint),
        modifier = modifier.size(size.dp),
    )

/** Fixed 44 dp hit target around a vector action (play / favourite). */
@Composable
internal fun IconAction(
    icon: ImageVector,
    tint: Color,
    desc: String,
    modifier: Modifier = Modifier,
    size: Int = 22,
    onClick: () -> Unit,
) = Box(
    modifier = modifier
        .size(44.dp)
        .clip(CircleShape)
        .clickable(onClickLabel = desc) { onClick() },
    contentAlignment = Alignment.Center,
) {
    IconImage(icon, tint, size, desc)
}

/** Sliding accent bar shown while a search is streaming in. */
@Composable
internal fun SearchProgress(busy: Boolean, modifier: Modifier = Modifier) {
    if (!busy) return
    val t by rememberInfiniteTransition(label = "progress").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "progressT",
    )
    Canvas(modifier.fillMaxWidth().height(3.dp)) {
        val barW = size.width * 0.32f
        val x = (size.width + barW) * t - barW
        drawRoundRect(
            color = Accent,
            topLeft = Offset(x, 0f),
            size = Size(barW, size.height),
            cornerRadius = CornerRadius(size.height / 2f),
        )
    }
}

/** Centered placeholder shown instead of an empty list. */
@Composable
internal fun EmptyState(
    backdrop: LayerBackdrop,
    glass: GlassCfg,
    busy: Boolean,
    favOnly: Boolean,
    query: String = "",
    modifier: Modifier = Modifier,
) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 28.dp),
        ) {
            Box(
                modifier = Modifier.size(72.dp).glass(backdrop, 36.dp, GlassTint, glass),
                contentAlignment = Alignment.Center,
            ) {
                IconImage(IcSearch, Accent, 30)
            }
            Spacer(Modifier.height(14.dp))
            Label(
                when {
                    busy -> "Searching definitions…"
                    favOnly -> "No favourites yet"
                    query.isNotBlank() -> "Ready to search"
                    else -> "Search torrents"
                },
                Ink,
                16,
                FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Label(
                when {
                    busy -> "Results stream in as each tracker answers"
                    favOnly -> "Tap the star on any result to keep it here"
                    query.isNotBlank() -> "“$query” is in the box — press Search to stream results"
                    else -> "Type a title or release name above, pick a category, then Search"
                },
                Sub,
                12,
                maxLines = 3,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
internal fun Label(
    text: String,
    color: Color = Ink,
    size: Int = 14,
    weight: FontWeight = FontWeight.Normal,
    maxLines: Int = Int.MAX_VALUE,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
) = BasicText(
    text = text,
    modifier = modifier,
    style = TextStyle(
        color = color,
        fontSize = size.sp,
        lineHeight = (size * 1.25f).sp,
        fontWeight = weight,
        textAlign = textAlign ?: TextAlign.Start,
    ),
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
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val tint = when {
        selected -> Accent.copy(alpha = 0.42f)
        accent -> Accent.copy(alpha = 0.26f)
        else -> GlassTint
    }
    val fg = if (selected) Ink else Ink.copy(alpha = 0.92f)
    Row(
        modifier = modifier
            .widthIn(max = 340.dp)
            .glass(backdrop, 16.dp, tint, glass)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            IconImage(icon, if (selected || accent) Accent else fg, 16)
            Spacer(Modifier.width(5.dp))
        }
        Label(
            text = text,
            color = fg,
            size = 13,
            weight = if (selected || accent) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
        )
    }
}

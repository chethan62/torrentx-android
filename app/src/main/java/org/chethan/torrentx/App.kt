package org.chethan.torrentx

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.chethan.cardigann.Cardigann
import org.chethan.cardigann.CardigannEvent
import org.chethan.cardigann.searchStreamFlow
import org.json.JSONArray
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val BgTop = Color(0xFF0B1226)
private val BgBottom = Color(0xFF070B16)
private val Accent = Color(0xFF7AA2FF)
private val Accent2 = Color(0xFF9C7CFF)
private val Teal = Color(0xFF3FD6A8)
private val Ink = Color(0xFFE9EEFA)
private val Sub = Color(0xFF9AA7C4)
private val GlassTint = Color(0x33101830)
private val CardTint = Color(0x2E101830)
private const val KEY_EXTRA_LINK = "extra_link"

private data class Row(
    val title: String,
    val tracker: String,
    val size: String,
    val seeds: Int,
    val leech: Int,
    val date: String,
    val magnet: String,
)

private fun humanSize(bytes: Long?): String {
    if (bytes == null || bytes <= 0L) return "—"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var v = bytes.toDouble()
    var i = 0
    while (v >= 1024 && i < units.lastIndex) {
        v /= 1024; i++
    }
    return if (i == 0) "${bytes} B" else String.format("%.1f %s", v, units[i])
}

private fun parseRows(json: String): List<Row> {
    val out = ArrayList<Row>()
    try {
        val arr = JSONArray(json)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val title = o.optString("title").trim()
            if (title.isEmpty()) continue
            out += Row(
                title = title,
                tracker = o.optString("tracker").ifBlank { "—" },
                size = humanSize(if (o.isNull("size")) null else o.optLong("size")),
                seeds = if (o.isNull("seeders")) -1 else o.optInt("seeders"),
                leech = if (o.isNull("peers")) -1 else o.optInt("peers"),
                date = o.optString("publish_date").take(10).ifBlank { "" },
                magnet = o.optString("magnet_uri"),
            )
        }
    } catch (_: Exception) {
    }
    return out
}

/** Liquid-glass surface: vibrancy + blur + lens refraction over the app backdrop. */
private fun Modifier.glass(
    backdrop: LayerBackdrop,
    radius: Dp,
    tint: Color,
    blurDp: Dp = 16.dp,
    lensHeightDp: Dp = 12.dp,
    lensAmountDp: Dp = 26.dp,
): Modifier = drawBackdrop(
    backdrop = backdrop,
    shape = { RoundedRectangle(radius) },
    effects = {
        vibrancy()
        blur(blurDp.toPx())
        lens(
            refractionHeight = lensHeightDp.toPx(),
            refractionAmount = lensAmountDp.toPx(),
            depthEffect = true,
            chromaticAberration = true,
        )
    },
    highlight = { Highlight.Plain },
    onDrawSurface = { drawRect(tint) },
)

@Composable
private fun AmbientBackground(modifier: Modifier) {
    val t by rememberInfiniteTransition(label = "bg").animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "t",
    )
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(BgTop, BgBottom)))
        fun glow(center: Offset, r: Float, color: Color) {
            drawCircle(
                brush = Brush.radialGradient(listOf(color, Color.Transparent), center, r),
                radius = r,
                center = center,
            )
        }
        val w = size.width
        val h = size.height
        glow(
            Offset(w * (0.18f + 0.06f * sin(t).toFloat()), h * 0.12f),
            w * 0.78f,
            Accent.copy(alpha = 0.55f),
        )
        glow(
            Offset(w * (0.95f + 0.05f * cos(t).toFloat()), h * (0.78f + 0.04f * sin(t).toFloat())),
            w * 0.72f,
            Accent2.copy(alpha = 0.42f),
        )
        glow(
            Offset(w * 0.55f, h * (0.42f + 0.05f * cos(t).toFloat())),
            w * 0.55f,
            Teal.copy(alpha = 0.20f),
        )
    }
}

/** Apply a saved `defId=url` extra link to the engine; returns an error message or null. */
private fun applyExtraLink(engine: Cardigann, raw: String): String? {
    val idx = raw.indexOf('=')
    if (idx <= 0 || idx >= raw.length - 1) return "Use defId=https://…"
    return try {
        engine.addLink(raw.substring(0, idx).trim(), raw.substring(idx + 1).trim())
        null
    } catch (e: Exception) {
        "Extra link failed: ${e.message ?: "error"}"
    }
}

@Composable
private fun Label(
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

@Composable
fun TorrentXApp() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val backdrop = rememberLayerBackdrop()
    val listState = rememberLazyListState()

    val defsDir = remember { File(context.filesDir, "cardigann/definitions").absolutePath }
    val prefs = remember { context.getSharedPreferences("torrentx", android.content.Context.MODE_PRIVATE) }
    val engine = remember {
        Cardigann(defsDir = defsDir).also { e ->
            prefs.getString(KEY_EXTRA_LINK, "")?.takeIf { it.isNotBlank() }
                ?.let { applyExtraLink(e, it) }
        }
    }
    DisposableEffect(Unit) { onDispose { engine.close() } }

    var query by rememberSaveable { mutableStateOf("ubuntu") }
    var rows by remember { mutableStateOf(listOf<Row>()) }
    var status by remember { mutableStateOf("Ready — type a query and press Search") }
    var busy by remember { mutableStateOf(false) }
    var failedDefs by remember { mutableIntStateOf(0) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var extraLink by rememberSaveable {
        mutableStateOf(prefs.getString(KEY_EXTRA_LINK, "") ?: "")
    }
    var syncMsg by remember {
        mutableStateOf(
            if (!prefs.getString(KEY_EXTRA_LINK, "").isNullOrBlank()) "Extra link restored" else ""
        )
    }
    var syncing by remember { mutableStateOf(false) }

    fun runSearch() {
        val q = query.trim()
        if (q.isEmpty()) return
        searchJob?.cancel()
        rows = emptyList()
        failedDefs = 0
        busy = true
        status = "Searching…"
        searchJob = scope.launch {
            try {
                engine.searchStreamFlow(query = q).collect { ev ->
                    when (ev) {
                        is CardigannEvent.Rows -> {
                            val batch = parseRows(ev.rowsJson)
                            if (batch.isNotEmpty()) {
                                val merged = (rows + batch).distinctBy { it.magnet.ifBlank { it.title } }
                                    .sortedWith(compareByDescending<Row> { it.seeds }.thenBy { it.title })
                                rows = merged
                                status = "${merged.size} results · ${failedDefs} failed · ${ev.defId}"
                                if (merged.size <= batch.size) listState.scrollToItem(0)
                            }
                        }
                        is CardigannEvent.Failed -> {
                            failedDefs++
                            status = "${rows.size} results · $failedDefs failed (${ev.defId})"
                        }
                        CardigannEvent.Done -> {
                            busy = false
                            status = when {
                                rows.isEmpty() -> "No results for \"$q\""
                                else -> "${rows.size} results · $failedDefs failed"
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                busy = false
                status = "Search failed: ${e.message ?: "error"}"
            }
        }
    }

    fun syncDefinitions() {
        if (syncing) return
        syncing = true
        syncMsg = "Syncing definitions…"
        scope.launch {
            try {
                val n = withContext(Dispatchers.IO) { engine.sync(true) }
                syncMsg = "Synced $n definitions"
            } catch (e: Exception) {
                syncMsg = "Sync failed: ${e.message ?: "error"}"
            } finally {
                syncing = false
            }
        }
    }

    fun saveExtraLink() {
        val raw = extraLink.trim()
        if (raw.isEmpty()) {
            prefs.edit().remove(KEY_EXTRA_LINK).apply()
            syncMsg = ""
            return
        }
        syncMsg = applyExtraLink(engine, raw) ?: run {
            prefs.edit().putString(KEY_EXTRA_LINK, raw).apply()
            extraLink = raw
            "Extra link added"
        }
    }

    Box(Modifier.fillMaxSize().background(BgBottom)) {
        AmbientBackground(Modifier.fillMaxSize().layerBackdrop(backdrop))

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            // Header
            Row(
                Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Label("TorrentX", Ink, 26, FontWeight.Bold)
                    Label("Cardigann · liquid glass", Sub, 12)
                }
                Box(
                    Modifier
                        .glass(backdrop, 18.dp, GlassTint, blurDp = 12.dp, lensHeightDp = 8.dp, lensAmountDp = 18.dp)
                        .clickable { showSettings = true }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Label("Settings", Ink, 14, FontWeight.Medium)
                }
            }

            // Search bar (glass)
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .weight(1f)
                        .glass(backdrop, 22.dp, GlassTint)
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                ) {
                    if (query.isEmpty()) Label("Search torrents…", Sub, 16)
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Ink, fontSize = 16.sp),
                        cursorBrush = SolidColor(Accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .glass(backdrop, 22.dp, Accent.copy(alpha = 0.30f), blurDp = 12.dp, lensHeightDp = 8.dp, lensAmountDp = 18.dp)
                        .clickable(enabled = !busy) { runSearch() }
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                ) {
                    Label(if (busy) "…" else "Search", Ink, 15, FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(10.dp))
            Label(status, Sub, 12, modifier = Modifier.padding(horizontal = 4.dp))
            Spacer(Modifier.height(8.dp))

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                itemsIndexed(rows) { _, row ->
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .glass(backdrop, 18.dp, CardTint, blurDp = 14.dp, lensHeightDp = 10.dp, lensAmountDp = 20.dp)
                            .clickable {
                                if (row.magnet.isNotBlank()) {
                                    clipboard.setText(AnnotatedString(row.magnet))
                                    status = "Magnet copied — ${row.title.take(40)}"
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Label(row.title, Ink, 15, FontWeight.Medium, maxLines = 2)
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Label(row.tracker, Accent, 12)
                            Label(" · ${row.size}", Sub, 12)
                            if (row.date.isNotEmpty()) Label(" · ${row.date}", Sub, 12)
                            Spacer(Modifier.weight(1f))
                            if (row.seeds >= 0) Label("▲ ${row.seeds}", Teal, 12, FontWeight.Medium)
                            if (row.leech >= 0) Label(" ▼ ${row.leech}", Sub, 12)
                        }
                    }
                }
            }
        }

        // Settings overlay (glass sheet)
        if (showSettings) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.38f))
                    .clickable(enabled = false) {},
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    Modifier
                        .padding(20.dp)
                        .fillMaxWidth()
                        .glass(backdrop, 26.dp, GlassTint, blurDp = 20.dp, lensHeightDp = 16.dp, lensAmountDp = 34.dp)
                        .padding(18.dp),
                ) {
                    Label("Settings", Ink, 22, FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Label("Cardigann definitions", Sub, 12)
                    Spacer(Modifier.height(10.dp))
                    Label("Definitions: $defsDir", Sub, 11, maxLines = 2)
                    Spacer(Modifier.height(10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .glass(backdrop, 16.dp, Accent.copy(alpha = 0.28f), blurDp = 10.dp, lensHeightDp = 6.dp, lensAmountDp = 14.dp)
                                .clickable(enabled = !syncing) { syncDefinitions() }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        ) {
                            Label(if (syncing) "Syncing…" else "Sync definitions", Ink, 13, FontWeight.Medium)
                        }
                        Spacer(Modifier.width(10.dp))
                        Label("Cardigann ${Cardigann.version()}", Sub, 11)
                    }
                    Spacer(Modifier.height(14.dp))

                    Label("Extra link (defId=url)", Sub, 12)
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .glass(backdrop, 16.dp, CardTint, blurDp = 10.dp, lensHeightDp = 6.dp, lensAmountDp = 14.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        if (extraLink.isEmpty()) Label("magnetissimo=http://127.0.0.1:3333/torznab", Sub, 13)
                        BasicTextField(
                            value = extraLink,
                            onValueChange = { extraLink = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Ink, fontSize = 13.sp),
                            cursorBrush = SolidColor(Accent),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Spacer(Modifier.height(8.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .glass(backdrop, 16.dp, GlassTint, blurDp = 10.dp, lensHeightDp = 6.dp, lensAmountDp = 14.dp)
                                .clickable { saveExtraLink() }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        ) {
                            Label("Add link", Ink, 13, FontWeight.Medium)
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(
                            Modifier
                                .glass(backdrop, 16.dp, GlassTint, blurDp = 10.dp, lensHeightDp = 6.dp, lensAmountDp = 14.dp)
                                .clickable { showSettings = false }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                        ) {
                            Label("Close", Ink, 13, FontWeight.Medium)
                        }
                    }
                    if (syncMsg.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Label(syncMsg, Sub, 12)
                    }
                }
            }
        }
    }
}

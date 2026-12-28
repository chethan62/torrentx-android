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
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.chethan.cardigann.CardigannEvent
import org.chethan.cardigann.searchStreamFlow
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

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

private fun sortRows(list: List<Row>, mode: String): List<Row> = when (mode) {
    "Size" -> list.sortedWith(compareByDescending<Row> { it.sizeBytes }.thenByDescending { it.seeds })
    "Date" -> list.sortedByDescending { it.date }
    "Seeds" -> list.sortedWith(compareByDescending<Row> { it.seeds }.thenBy { it.title })
    else -> list
}

@Composable
fun TorrentXApp() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val backdrop = rememberLayerBackdrop()
    val listState = rememberLazyListState()

    val store = remember { EngineStore(context) }
    var engineEpoch by remember { mutableIntStateOf(0) }
    val engine = remember(engineEpoch) { store.buildEngine() }
    DisposableEffect(engine) { onDispose { engine.close() } }

    var glass by remember {
        mutableStateOf(
            GlassCfg(
                enabled = store.glassEnabled,
                blur = store.glassBlur,
                lensHeight = store.glassLensH,
                lensAmount = store.glassLensA,
                chroma = store.glassChroma,
            )
        )
    }
    fun changeGlass(c: GlassCfg) {
        glass = c
        store.glassEnabled = c.enabled
        store.glassBlur = c.blur
        store.glassLensH = c.lensHeight
        store.glassLensA = c.lensAmount
        store.glassChroma = c.chroma
    }

    var query by remember { mutableStateOf(store.lastQuery) }
    var rows by remember { mutableStateOf(listOf<Row>()) }
    var status by remember { mutableStateOf("Ready — type a query and press Search") }
    var busy by remember { mutableStateOf(false) }
    var failedDefs by remember { mutableIntStateOf(0) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var jackettJob by remember { mutableStateOf<Job?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf(store.category) }
    var sortMode by remember { mutableStateOf(store.sortMode) }
    var history by remember { mutableStateOf(store.history) }

    fun runSearch(qOverride: String? = null) {
        val q = (qOverride ?: query).trim()
        if (q.isEmpty() || busy) return
        query = q
        searchJob?.cancel()
        rows = emptyList()
        failedDefs = 0
        busy = true
        status = "Searching…"
        history = (listOf(q) + history).distinct().take(10)
        store.history = history
        store.lastQuery = q
        val cat = category
        val sort = sortMode
        // Local Jackett server (Torznab all-indexers), merged when configured.
        jackettJob?.cancel()
        val jUrl = store.jackettUrl
        val jKey = store.jackettKey
        if (jUrl.isNotBlank() && jKey.isNotBlank()) {
            jackettJob = scope.launch {
                try {
                    val jr = withContext(Dispatchers.IO) { fetchJackett(jUrl, jKey, q, cat) }
                    if (jr.isNotEmpty()) {
                        rows = sortRows((rows + jr).distinctBy { it.key }, sort)
                        status = "${rows.size} results · $failedDefs failed · Jackett ${jr.size}"
                    } else if (!busy) {
                        status = "${rows.size} results · Jackett 0"
                    }
                } catch (e: Exception) {
                    status = "${rows.size} results · Jackett: ${e.message ?: "error"}"
                }
            }
        }
        searchJob = scope.launch {
            try {
                engine.searchStreamFlow(query = q, cat = cat).collect { ev ->
                    when (ev) {
                        is CardigannEvent.Rows -> {
                            val batch = parseRows(ev.rowsJson)
                            if (batch.isNotEmpty()) {
                                val merged = (rows + batch).distinctBy { it.key }
                                rows = sortRows(merged, sort)
                                status = "${rows.size} results · $failedDefs failed · ${ev.defId}"
                                if (rows.size <= batch.size) listState.scrollToItem(0)
                            }
                        }
                        is CardigannEvent.Failed -> {
                            failedDefs++
                            status = "${rows.size} results · $failedDefs failed (${ev.defId})"
                        }
                        CardigannEvent.Done -> {
                            busy = false
                            status = when {
                                rows.isEmpty() -> "No results for \"$q\"${if (cat != "All") " in $cat" else ""}"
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
                Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Label("TorrentX", Ink, 26, FontWeight.Bold)
                    Label("Cardigann · liquid glass", Sub, 12)
                }
                GlassChip("Settings", backdrop, glass) { showSettings = true }
            }

            // Search bar
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .weight(1f)
                        .glass(backdrop, 22.dp, GlassTint, glass)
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
                GlassChip(if (busy) "…" else "Search", backdrop, glass, accent = true) {
                    if (!busy) runSearch()
                }
            }

            // Categories
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (c in CATEGORIES) {
                    GlassChip(c, backdrop, glass, selected = category == c) {
                        category = c
                        store.category = c
                    }
                }
            }

            // Recent searches
            if (history.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (h in history.take(8)) {
                        GlassChip("↻ $h", backdrop, glass) { runSearch(h) }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Label(status, Sub, 12, modifier = Modifier.weight(1f))
                if (rows.isNotEmpty()) {
                    val nextSort = SORTS[(SORTS.indexOf(sortMode) + 1) % SORTS.size]
                    GlassChip("Sort: $sortMode", backdrop, glass) {
                        sortMode = nextSort
                        store.sortMode = nextSort
                        rows = sortRows(rows, nextSort)
                    }
                }
            }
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
                            .glass(backdrop, 18.dp, CardTint, glass)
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
                            Label(row.tracker, Accent, 12, maxLines = 1)
                            Label(" · ${row.size}", Sub, 12)
                            if (row.date.isNotEmpty()) Label(" · ${row.date.take(10)}", Sub, 12)
                            Spacer(Modifier.weight(1f))
                            if (row.seeds >= 0) Label("▲ ${row.seeds}", Teal, 12, FontWeight.Medium)
                            if (row.leech >= 0) Label(" ▼ ${row.leech}", Sub, 12)
                        }
                    }
                }
            }
        }

        if (showSettings) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(enabled = false) {},
            ) {
                SettingsSheet(
                    store = store,
                    engine = engine,
                    backdrop = backdrop,
                    glass = glass,
                    onGlassChange = { changeGlass(it) },
                    engineEpoch = engineEpoch,
                    onEngineRestart = {
                        searchJob?.cancel()
                        jackettJob?.cancel()
                        rows = emptyList()
                        busy = false
                        failedDefs = 0
                        status = "Engine options applied"
                        engineEpoch++
                    },
                    onCategory = {
                        category = it
                        store.category = it
                    },
                    onSort = {
                        sortMode = it
                        store.sortMode = it
                        rows = sortRows(rows, it)
                    },
                    onClose = { showSettings = false },
                )
            }
        }
    }
}

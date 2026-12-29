package org.chethan.torrentx

import android.app.Activity
import android.app.WallpaperManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
        val g = if (AppTheme.light) 0.55f else 1f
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
            Accent.copy(alpha = 0.55f * g),
        )
        glow(
            Offset(w * (0.95f + 0.05f * cos(t).toFloat()), h * (0.78f + 0.04f * sin(t).toFloat())),
            w * 0.72f,
            Accent2.copy(alpha = 0.42f * g),
        )
        glow(
            Offset(w * 0.55f, h * (0.42f + 0.05f * cos(t).toFloat())),
            w * 0.55f,
            Teal.copy(alpha = 0.20f * g),
        )
    }
}

private fun sortRows(list: List<Row>, mode: String): List<Row> = when (mode) {
    "Size" -> list.sortedWith(compareByDescending<Row> { it.sizeBytes }.thenByDescending { it.seeds })
    "Date" -> list.sortedByDescending { it.date }
    "Seeds" -> list.sortedWith(compareByDescending<Row> { it.seeds }.thenBy { it.title })
    else -> list
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TorrentXApp() {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val backdrop = rememberLayerBackdrop()
    val listState = rememberLazyListState()

    val store = remember { EngineStore(context) }
    remember {
        AppTheme.update(context, store.themeLight, store.dynamicColor)
        applyLauncherIcon(context, store.launcherIcon == "mono")
    }
    // Live wallpaper refresh: re-read the dynamic palette on configuration changes
    // (RRO colour overlays bump assetsPaths) and when the wallpaper colours change.
    val configuration = LocalConfiguration.current
    LaunchedEffect(configuration) {
        if (store.dynamicColor) AppTheme.update(context, store.themeLight, true)
    }
    DisposableEffect(context) {
        if (Build.VERSION.SDK_INT < 27) return@DisposableEffect onDispose {}
        val wm = WallpaperManager.getInstance(context)
        val handler = Handler(Looper.getMainLooper())
        val listener = WallpaperManager.OnColorsChangedListener { _, _ ->
            if (store.dynamicColor) {
                AppTheme.update(context, store.themeLight, true)
                // the system colour overlay may land just after this callback
                handler.postDelayed(
                    { if (store.dynamicColor) AppTheme.update(context, store.themeLight, true) },
                    700L,
                )
            }
        }
        wm.addOnColorsChangedListener(listener, handler)
        onDispose {
            wm.removeOnColorsChangedListener(listener)
            handler.removeCallbacksAndMessages(null)
        }
    }
    val view = LocalView.current
    SideEffect {
        // Dark icons on the light theme's status/navigation bars.
        val w = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(w, view).isAppearanceLightStatusBars = AppTheme.light
        WindowCompat.getInsetsController(w, view).isAppearanceLightNavigationBars = AppTheme.light
    }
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
    var status by remember { mutableStateOf("") }
    var jackettNote by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var failedDefs by remember { mutableIntStateOf(0) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    var jackettJob by remember { mutableStateOf<Job?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf(store.category) }
    var sortMode by remember { mutableStateOf(store.sortMode) }
    var history by remember { mutableStateOf(store.history) }
    var favorites by remember { mutableStateOf(store.favorites()) }
    var favOnly by remember { mutableStateOf(false) }

    fun playMagnet(magnet: String) {
        if (magnet.isBlank()) return
        val uri = Uri.parse(magnet)
        // Prefer the configured player package (mpvRx by default) and skip the chooser.
        val pkg = store.playerPackage.trim()
        if (pkg.isNotEmpty()) {
            try {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, uri)
                        .setPackage(pkg)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
                return
            } catch (_: Exception) {
                // player missing or doesn't handle magnets → fall through to the chooser
            }
        }
        try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            clipboard.setText(AnnotatedString(magnet))
            status = "No app can open magnets — magnet copied"
        }
    }

    fun runSearch(qOverride: String? = null) {
        val q = (qOverride ?: query).trim()
        if (q.isEmpty() || busy) return
        query = q
        searchJob?.cancel()
        rows = emptyList()
        failedDefs = 0
        busy = true
        status = "Searching…"
        jackettNote = ""
        history = (listOf(q) + history).distinct().take(10)
        store.history = history
        store.lastQuery = q
        val cat = category
        val sort = sortMode
        // Local Jackett server (Torznab all-indexers), merged when configured.
        jackettJob?.cancel()
        val jUrl = store.jackettUrl
        val jKey = store.jackettKey
        if (jUrl.isNotBlank() && jKey.isNotBlank() && !hasLocalNetworkAccess(context)) {
            jackettNote = "Jackett: grant Local network permission (Settings → Save Jackett)"
        } else if (jUrl.isNotBlank() && jKey.isNotBlank()) {
            jackettJob = scope.launch {
                try {
                    val jr = withContext(Dispatchers.IO) { fetchJackett(jUrl, jKey, q, cat) }
                    if (jr.isNotEmpty()) rows = sortRows((rows + jr).distinctBy { it.key }, sort)
                    jackettNote = "Jackett: ${jr.size}"
                } catch (e: Exception) {
                    jackettNote = "Jackett: ${e.message ?: "error"}"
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

    BackHandler(enabled = showSettings) { showSettings = false }

    Box(Modifier.fillMaxSize().background(PlainBg)) {
        if (glass.enabled) {
            AmbientBackground(Modifier.fillMaxSize().layerBackdrop(backdrop))
        } else {
            // Plain theme: flat background, no animated glows
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop).background(PlainBg))
        }

        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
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
                        .padding(start = 16.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                ) {
                    if (query.isEmpty()) {
                        Label("Search torrents…", Sub, 16, modifier = Modifier.padding(vertical = 8.dp))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(color = Ink, fontSize = 16.sp),
                            cursorBrush = SolidColor(Accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { runSearch() }),
                            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                        )
                        if (query.isNotEmpty()) {
                            IconAction(IcClose, Sub, "Clear search", size = 18) { query = "" }
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Row(
                    Modifier
                        .glass(backdrop, 22.dp, Accent.copy(alpha = 0.30f), glass)
                        .clickable(enabled = !busy) { if (!busy) runSearch() }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconImage(IcSearch, Ink, 20)
                    Spacer(Modifier.width(6.dp))
                    Label("Search", Ink, 16, FontWeight.SemiBold)
                }
            }
            if (busy) Spacer(Modifier.height(6.dp))
            SearchProgress(busy = busy)

            // Categories (wrap instead of clipping at the right edge)
            Spacer(Modifier.height(10.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (c in CATEGORIES) {
                    GlassChip(c, backdrop, glass, selected = category == c) {
                        category = c
                        store.category = c
                    }
                }
                GlassChip("Favs", backdrop, glass, selected = favOnly, icon = IcStar) { favOnly = !favOnly }
            }

            // Recent searches
            if (history.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (h in history.take(6)) {
                        GlassChip(h, backdrop, glass, icon = IcHistory) { runSearch(h) }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            val shown = listOf(status, jackettNote).filter { it.isNotBlank() }.joinToString(" · ")
            if (shown.isNotEmpty() || rows.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Label(shown, Sub, 12, maxLines = 1, modifier = Modifier.weight(1f))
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
            }

            val shownRows = if (favOnly) rows.filter { it.key in favorites } else rows
            if (shownRows.isEmpty()) {
                EmptyState(
                    backdrop = backdrop,
                    glass = glass,
                    busy = busy,
                    favOnly = favOnly,
                    query = query,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            } else LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                itemsIndexed(shownRows) { _, row ->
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
                        Row(verticalAlignment = Alignment.Top) {
                            // zero-width break opportunities after dots so dotted release
                            // names wrap between tokens instead of splitting 2160p mid-word
                            Label(
                                row.title.replace(".", ".\u200B"),
                                Ink,
                                15,
                                FontWeight.Medium,
                                maxLines = 2,
                                modifier = Modifier.weight(1f),
                            )
                            IconAction(IcPlay, Accent, "Open in player", modifier = Modifier.padding(start = 2.dp)) {
                                playMagnet(row.magnet)
                            }
                            val isFav = row.key in favorites
                            IconAction(
                                if (isFav) IcStar else IcStarOutline,
                                if (isFav) Accent else Sub,
                                if (isFav) "Remove favourite" else "Add favourite",
                            ) {
                                val next = !isFav
                                store.setFavorite(row.key, next)
                                favorites = store.favorites()
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Label(row.tracker, Accent, 12, FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f))
                            Label(row.size, Sub, 12, maxLines = 1)
                            if (row.date.isNotEmpty()) Label(" · ${row.date}", Sub, 12, maxLines = 1)
                            if (row.seeds >= 0) {
                                Spacer(Modifier.width(6.dp))
                                IconImage(IcArrowUp, Teal, 11)
                                Spacer(Modifier.width(2.dp))
                                Label("${row.seeds}", Teal, 12, FontWeight.Medium, maxLines = 1)
                            }
                            if (row.leech >= 0) {
                                Spacer(Modifier.width(6.dp))
                                IconImage(IcArrowDown, Sub, 11)
                                Spacer(Modifier.width(2.dp))
                                Label("${row.leech}", Sub, 12, maxLines = 1)
                            }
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
                        // import/restore can change any persisted option; resync UI state
                        query = store.lastQuery
                        category = store.category
                        sortMode = store.sortMode
                        history = store.history
                        favorites = store.favorites()
                        jackettNote = ""
                        AppTheme.update(context, store.themeLight, store.dynamicColor)
                        applyLauncherIcon(context, store.launcherIcon == "mono")
                        glass = GlassCfg(
                            enabled = store.glassEnabled,
                            blur = store.glassBlur,
                            lensHeight = store.glassLensH,
                            lensAmount = store.glassLensA,
                            chroma = store.glassChroma,
                        )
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
                    onThemeChange = { on ->
                        store.themeLight = on
                        AppTheme.update(context, on, store.dynamicColor)
                    },
                    onDynamicChange = { on ->
                        store.dynamicColor = on
                        AppTheme.update(context, AppTheme.light, on)
                    },
                    onClose = { showSettings = false },
                )
            }
        }
    }
}

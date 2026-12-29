package org.chethan.torrentx

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.LayerBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.chethan.cardigann.Cardigann

internal val CATEGORIES = listOf("All", "Movies", "TV", "Music", "Games", "Software", "Anime", "Books")
internal val SORTS = listOf("Seeds", "Size", "Date", "Relevance")

@Composable
private fun GlassField(
    value: String,
    onValue: (String) -> Unit,
    backdrop: LayerBackdrop,
    glass: GlassCfg,
    hint: String,
    singleLine: Boolean = true,
    minHeight: Int = 0,
    masked: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .glass(backdrop, 14.dp, CardTint, glass)
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        if (value.isEmpty()) Label(hint, Sub, 13)
        BasicTextField(
            value = value,
            onValueChange = onValue,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 12,
            textStyle = TextStyle(color = Ink, fontSize = 13.sp, lineHeight = 18.sp),
            visualTransformation = if (masked) PasswordVisualTransformation() else VisualTransformation.None,
            cursorBrush = SolidColor(Accent),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (minHeight > 0) Modifier.height(minHeight.dp) else Modifier),
        )
    }
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(16.dp))
    Label(title.uppercase(), Sub, 11, FontWeight.Bold)
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun FieldLabel(text: String) {
    Label(text, Sub, 12)
    Spacer(Modifier.height(4.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    store: EngineStore,
    engine: Cardigann,
    backdrop: LayerBackdrop,
    glass: GlassCfg,
    onGlassChange: (GlassCfg) -> Unit,
    engineEpoch: Int,
    onEngineRestart: () -> Unit,
    onCategory: (String) -> Unit,
    onSort: (String) -> Unit,
    onThemeChange: (Boolean) -> Unit,
    onDynamicChange: (Boolean) -> Unit,
    onClose: () -> Unit,
) {
    // Engine options (take effect on Apply / engine restart)
    var flare by remember { mutableStateOf(store.flaresolverr) }
    var timeout by remember { mutableStateOf(store.timeoutSecs.toString()) }
    var playerPkg by remember { mutableStateOf(store.playerPackage) }
    var dynamicOn by remember { mutableStateOf(store.dynamicColor) }
    var jackettUrl by remember { mutableStateOf(store.jackettUrl) }
    var jackettKey by remember { mutableStateOf(store.jackettKey) }
    var msg by remember { mutableStateOf("") }
    var syncing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val localNetPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) msg = "Local network access granted — Jackett results will merge into search"
    }

    // Definitions catalogue + editor
    var reload by remember { mutableIntStateOf(0) }
    val defs = remember(engineEpoch, reload) {
        runCatching { parseDefinitions(engine.definitions()) }.getOrDefault(emptyList())
    }
    var filter by remember { mutableStateOf("") }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var customIds by remember(engineEpoch, reload) { mutableStateOf(store.customIds()) }
    var customId by remember { mutableStateOf("") }
    var customYaml by remember { mutableStateOf("") }
    var disabledIds by remember(engineEpoch) {
        mutableStateOf(store.disabled())
    }

    val shownDefs = remember(defs, filter) {
        val f = filter.trim().lowercase()
        defs.filter {
            f.isEmpty() || it.id.lowercase().contains(f) || it.name.lowercase().contains(f)
        }
    }
    val selectedDef = defs.firstOrNull { it.id == selectedId }

    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .glass(backdrop, 24.dp, GlassTint, glass)
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label("Settings", Ink, 22, FontWeight.Bold)
                    Spacer(Modifier.height(2.dp))
                    Label("TorrentX · Cardigann ${Cardigann.version()}", Sub, 12)
                }
                GlassChip("Done", backdrop, glass, accent = true) { onClose() }
            }
            if (msg.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Label(msg, Accent, 12, FontWeight.Medium, maxLines = 2)
            }

            // ── Engine ─────────────────────────────────────────────────────
            Section("Engine")
            FieldLabel("FlareSolverr URL (optional)")
            GlassField(flare, { flare = it }, backdrop, glass, "http://127.0.0.1:8191")
            Spacer(Modifier.height(8.dp))
            FieldLabel("Per-definition timeout (seconds, 3–60)")
            GlassField(timeout, { timeout = it.filter { c -> c.isDigit() } }, backdrop, glass, "15")
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassChip("Apply engine options", backdrop, glass, accent = true) {
                    val t = timeout.toIntOrNull()?.coerceIn(3, 60) ?: 15
                    timeout = t.toString()
                    store.flaresolverr = flare.trim()
                    store.timeoutSecs = t
                    msg = "Engine restarted"
                    onEngineRestart()
                }
                Spacer(Modifier.width(10.dp))
                Label("${defs.size} definitions on disk", Sub, 11)
            }

            // ── Playback ───────────────────────────────────────────────────
            Section("Playback")
            FieldLabel("Direct-play app package (blank = system chooser)")
            GlassField(
                playerPkg,
                {
                    playerPkg = it.trim()
                    store.playerPackage = it.trim()
                    msg = if (it.trim().isEmpty()) "Chooser enabled" else "Direct play → ${it.trim()}"
                },
                backdrop,
                glass,
                "app.gyrolet.mpvrx",
            )

            // ── Jackett ────────────────────────────────────────────────────
            Section("Jackett (local server)")
            FieldLabel("Jackett root URL (http://<pc>:9117) or a full Torznab endpoint (Prowlarr /1/api?apikey=…)")
            GlassField(jackettUrl, { jackettUrl = it }, backdrop, glass, "http://192.168.1.10:9117")
            Spacer(Modifier.height(8.dp))
            FieldLabel("Jackett API key")
            GlassField(jackettKey, { jackettKey = it }, backdrop, glass, "32-character API key", masked = true)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassChip("Save Jackett", backdrop, glass, accent = true) {
                    store.jackettUrl = jackettUrl.trim()
                    store.jackettKey = jackettKey.trim()
                    val saved = store.jackettUrl.isNotBlank() && store.jackettKey.isNotBlank()
                    if (saved && !hasLocalNetworkAccess(context)) {
                        // ponytail: ask once per Save tap; on API 37+ LAN sockets time out without it
                        localNetPermission.launch(LOCAL_NETWORK_PERMISSION)
                    }
                    msg = if (saved) {
                        "Jackett saved — results are merged into search"
                    } else {
                        "Jackett cleared"
                    }
                }
                Spacer(Modifier.width(10.dp))
                Label(
                    if (store.jackettUrl.isBlank()) "Off" else "On · ${store.jackettUrl}",
                    Sub,
                    11,
                    maxLines = 1,
                )
            }

            // ── Search ─────────────────────────────────────────────────────
            Section("Search")
            FieldLabel("Category")
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (c in CATEGORIES) {
                    GlassChip(c, backdrop, glass, selected = store.category == c) { onCategory(c) }
                }
            }
            Spacer(Modifier.height(10.dp))
            FieldLabel("Sort results")
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (s in SORTS) {
                    GlassChip(s, backdrop, glass, selected = store.sortMode == s) { onSort(s) }
                }
            }

            // ── Appearance ─────────────────────────────────────────────────
            Section("Launcher icon")
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassChip("Glass", backdrop, glass, selected = store.launcherIcon != "mono") {
                    store.launcherIcon = "glass"
                    applyLauncherIcon(context, mono = false)
                    msg = "Launcher icon: Glass"
                }
                GlassChip("Mono", backdrop, glass, selected = store.launcherIcon == "mono") {
                    store.launcherIcon = "mono"
                    applyLauncherIcon(context, mono = true)
                    msg = "Launcher icon: Mono — launcher updates in a moment"
                }
            }

            Section("Theme")
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassChip("Dark", backdrop, glass, selected = !AppTheme.light) { onThemeChange(false) }
                GlassChip("Light", backdrop, glass, selected = AppTheme.light) { onThemeChange(true) }
                GlassChip("Wallpaper colours", backdrop, glass, selected = dynamicOn) {
                    val next = !dynamicOn
                    dynamicOn = next
                    onDynamicChange(next)
                    msg = when {
                        !next -> "Wallpaper colours off — using the built-in palette"
                        Build.VERSION.SDK_INT < 31 -> "Wallpaper colours need Android 12+ — built-in palette stays"
                        else -> "Dynamic colour: seeded from the wallpaper"
                    }
                }
            }

            Section("Liquid glass")
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassChip("Glass on", backdrop, glass, selected = glass.enabled) {
                    onGlassChange(glass.copy(enabled = true))
                }
                GlassChip("Plain", backdrop, glass, selected = !glass.enabled) {
                    onGlassChange(glass.copy(enabled = false))
                }
            }
            Spacer(Modifier.height(10.dp))
            FieldLabel("Backdrop blur")
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (b in listOf(0f, 8f, 16f, 24f, 32f)) {
                    GlassChip(if (b == 0f) "Off" else b.toInt().toString(), backdrop, glass, selected = glass.blur == b) {
                        onGlassChange(glass.copy(blur = b))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            FieldLabel("Refraction height")
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (h in listOf(0f, 8f, 12f, 16f, 24f)) {
                    GlassChip(h.toInt().toString(), backdrop, glass, selected = glass.lensHeight == h) {
                        onGlassChange(glass.copy(lensHeight = h))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            FieldLabel("Refraction amount")
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (a in listOf(0f, 16f, 26f, 32f, 48f)) {
                    GlassChip(a.toInt().toString(), backdrop, glass, selected = glass.lensAmount == a) {
                        onGlassChange(glass.copy(lensAmount = a))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassChip("Chromatic fringe", backdrop, glass, selected = glass.chroma) {
                    onGlassChange(glass.copy(chroma = true))
                }
                GlassChip("No fringe", backdrop, glass, selected = !glass.chroma) {
                    onGlassChange(glass.copy(chroma = false))
                }
            }

            // ── Definitions ────────────────────────────────────────────────
            Section("Cardigann definitions")
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassChip(if (syncing) "Syncing…" else "Sync definitions", backdrop, glass, accent = true) {
                    if (!syncing) {
                        syncing = true
                        msg = "Syncing…"
                        scope.launch {
                            try {
                                val n = withContext(Dispatchers.IO) { engine.sync(true) }
                                reload++
                                customIds = store.customIds()
                                msg = if (n >= 0) "Synced $n definitions" else "Sync failed"
                            } catch (e: Exception) {
                                msg = "Sync failed: ${e.message ?: "error"}"
                            } finally {
                                syncing = false
                            }
                        }
                    }
                }
                Spacer(Modifier.width(10.dp))
                Label("Stored in app files/cardigann/definitions", Sub, 10, maxLines = 1)
            }
            Spacer(Modifier.height(10.dp))
            FieldLabel("Find a definition")
            GlassField(filter, { filter = it }, backdrop, glass, "id or name")

            Spacer(Modifier.height(8.dp))
            LazyColumn(
                Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .glass(backdrop, 14.dp, CardTint, glass)
                    .padding(4.dp),
            ) {
                items(shownDefs, key = { it.id }) { d ->
                    val disabled = d.id in disabledIds
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedId = if (selectedId == d.id) null else d.id
                                customId = d.id
                                customYaml = ""
                            }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Label(
                            d.id + if (disabled) " (disabled)" else "",
                            if (d.id == selectedId) Accent else Ink,
                            13,
                            FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                        GlassChip(if (disabled) "Enable" else "Disable", backdrop, glass) {
                            disabledIds = disabledIds.toMutableSet().also {
                                if (disabled) it.remove(d.id) else it.add(d.id)
                            }
                            store.setDisabled(d.id, !disabled)
                            runCatching { engine.setDisabled(d.id, !disabled) }
                            msg = if (disabled) "Enabled ${d.id}" else "Disabled ${d.id}"
                        }
                    }
                }
                if (shownDefs.isEmpty()) {
                    item {
                        Label(
                            if (defs.isEmpty()) "No definitions on disk — tap Sync definitions"
                            else "No definition matches.",
                            Sub,
                            12,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
            }

            // Selected definition editor
            if (selectedDef != null) {
                val d = selectedDef
                Spacer(Modifier.height(10.dp))
                Label("${d.id} (${d.name})", Ink, 15, FontWeight.SemiBold)
                if (d.description.isNotBlank()) Label(d.description, Sub, 11, maxLines = 3)
                Spacer(Modifier.height(6.dp))
                if (d.settings.isEmpty()) {
                    Label("This definition has no settings.", Sub, 12)
                }
                for (s in d.settings) {
                    if (s.type == "info") {
                        Label(s.label, Sub, 11, modifier = Modifier.padding(bottom = 4.dp))
                        continue
                    }
                    val saved = store.override(d.id, s.name)
                    FieldLabel("${s.label} (${s.name})")
                    when (s.type) {
                        "checkbox" -> {
                            val cur = (saved ?: s.default ?: "false").equals("true", true)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                GlassChip("On", backdrop, glass, selected = cur) {
                                    store.setOverride(d.id, s.name, "true")
                                    runCatching { engine.setConfig(d.id, s.name, "true") }
                                }
                                GlassChip("Off", backdrop, glass, selected = !cur) {
                                    store.setOverride(d.id, s.name, "false")
                                    runCatching { engine.setConfig(d.id, s.name, "false") }
                                }
                                GlassChip("Reset", backdrop, glass) {
                                    store.setOverride(d.id, s.name, null)
                                    runCatching { engine.setConfig(d.id, s.name, null) }
                                }
                            }
                        }
                        "select" -> {
                            val cur = saved ?: s.default ?: s.options.firstOrNull()?.first ?: ""
                            Column {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for ((k, lbl) in s.options) {
                                        GlassChip(lbl.ifBlank { k }, backdrop, glass, selected = cur == k) {
                                            store.setOverride(d.id, s.name, k)
                                            runCatching { engine.setConfig(d.id, s.name, k) }
                                        }
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                GlassChip("Reset", backdrop, glass) {
                                    store.setOverride(d.id, s.name, null)
                                    runCatching { engine.setConfig(d.id, s.name, null) }
                                }
                            }
                        }
                        "password" -> {
                            var text by remember(d.id, s.name) {
                                mutableStateOf(saved ?: s.default ?: "")
                            }
                            GlassField(
                                text,
                                {
                                    text = it
                                    applySetting(store, engine, d.id, s, it)
                                },
                                backdrop,
                                glass,
                                "default: ${s.default ?: "—"} (empty = default)",
                            )
                        }
                        else -> {
                            var text by remember(d.id, s.name) {
                                mutableStateOf(saved ?: s.default ?: "")
                            }
                            GlassField(
                                text,
                                {
                                    text = it
                                    applySetting(store, engine, d.id, s, it)
                                },
                                backdrop,
                                glass,
                                "default: ${s.default ?: "—"} (empty = default)",
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
                if (d.settings.isNotEmpty()) {
                    GlassChip("Reset all overrides for ${d.id}", backdrop, glass) {
                        for (k in store.overridesFor(d.id).keys.toList()) {
                            runCatching { engine.setConfig(d.id, k, null) }
                        }
                        store.clearOverrides(d.id)
                        msg = "Overrides reset for ${d.id}"
                    }
                    Spacer(Modifier.height(8.dp))
                }
                // Per-definition extra links (tried before the def's own links)
                val links = store.linksFor(d.id)
                FieldLabel("Extra links for ${d.id}")
                if (links.isEmpty()) {
                    Label("None", Sub, 11)
                }
                for (u in links) {
                    GlassChip("✕ $u", backdrop, glass) {
                        runCatching { engine.removeLink(d.id, u) }
                        store.removeLink(d.id, u)
                        msg = "Removed link for ${d.id}"
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Spacer(Modifier.height(4.dp))
                var linkInput by remember(d.id) { mutableStateOf("") }
                GlassField(linkInput, { linkInput = it }, backdrop, glass, "http://mirror.example/torznab")
                Spacer(Modifier.height(6.dp))
                GlassChip("Add link for ${d.id}", backdrop, glass, accent = true) {
                    val u = linkInput.trim()
                    if (u.isEmpty()) {
                        msg = "Enter a URL"
                    } else {
                        try {
                            engine.addLink(d.id, u)
                            store.addLink(d.id, u)
                            linkInput = ""
                            msg = "Extra link added for ${d.id}"
                        } catch (e: Exception) {
                            msg = "Extra link failed: ${e.message ?: "error"}"
                        }
                    }
                }
            }

            // ── Custom YAML ────────────────────────────────────────────────
            Section("Custom definition YAML")
            Label(
                "id + YAML (${store.customDir.absolutePath}/<id>.yml, copied into the definitions dir; id: must match, type: public)",
                Sub,
                11,
                maxLines = 4,
            )
            if (customIds.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (cid in customIds.take(6)) {
                        GlassChip(cid, backdrop, glass) {
                            customId = cid
                            customYaml = store.customYaml(cid)
                            msg = "Loaded $cid"
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            FieldLabel("Custom id")
            GlassField(customId, { customId = it.trim() }, backdrop, glass, "myindexer")
            Spacer(Modifier.height(8.dp))
            FieldLabel("Definition YAML")
            GlassField(customYaml, { customYaml = it }, backdrop, glass, "id: myindexer\ntype: public\n…", singleLine = false, minHeight = 120)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip("Save YAML", backdrop, glass, accent = true) {
                    val id = customId.trim()
                    val err = when {
                        id.isEmpty() -> "Custom id is empty"
                        else -> validateCustomYaml(id, customYaml)
                    }
                    if (err != null) {
                        msg = err
                    } else {
                        store.saveCustom(id, customYaml)
                        customIds = store.customIds()
                        reload++
                        msg = "Saved custom definition $id"
                    }
                }
                GlassChip("Delete YAML", backdrop, glass) {
                    val id = customId.trim()
                    if (id.isNotEmpty()) {
                        store.deleteCustom(id)
                        customIds = store.customIds()
                        reload++
                        msg = "Deleted custom definition $id"
                    }
                }
            }

            // ── Backup / migration ────────────────────────────────────────
            Section("Backup & migration")
            Label(
                "Schema-versioned JSON of every setting (unknown future fields are ignored on import; engine state is rebuilt after restore).",
                Sub,
                11,
                maxLines = 3,
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlassChip("Export (copy JSON)", backdrop, glass, accent = true) {
                    clipboard.setText(AnnotatedString(store.exportJson()))
                    msg = "Settings JSON copied — schema ${store.schema}"
                }
                GlassChip("Import (paste JSON)", backdrop, glass) {
                    val txt = clipboard.getText()?.text ?: ""
                    val err = if (txt.isBlank()) "Clipboard is empty" else store.importJson(txt)
                    if (err != null) {
                        msg = err
                    } else {
                        flare = store.flaresolverr
                        timeout = store.timeoutSecs.toString()
                        jackettUrl = store.jackettUrl
                        jackettKey = store.jackettKey
                        reload++
                        customIds = store.customIds()
                        disabledIds = store.disabled()
                        msg = "Settings restored — engine restarted"
                        onEngineRestart()
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassChip("Close", backdrop, glass) { onClose() }
                Spacer(Modifier.width(10.dp))
                Label("${defs.size} definitions · ${store.customIds().size} custom", Sub, 11)
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

private fun applySetting(store: EngineStore, engine: Cardigann, defId: String, s: DefSetting, text: String) {
    // Empty / back-to-default clears the override; anything else is stored over the default.
    if (text == (s.default ?: "")) {
        store.setOverride(defId, s.name, null)
        runCatching { engine.setConfig(defId, s.name, null) }
    } else {
        store.setOverride(defId, s.name, text)
        runCatching { engine.setConfig(defId, s.name, text) }
    }
}

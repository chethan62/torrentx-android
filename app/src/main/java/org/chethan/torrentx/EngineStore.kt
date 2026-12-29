package org.chethan.torrentx

import android.content.Context
import android.content.SharedPreferences
import org.chethan.cardigann.Cardigann
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Persistent settings + the Cardigann engine lifecycle. SharedPreferences holds
 * everything that must survive a restart (the client itself keeps links,
 * overrides and disabled ids in memory only).
 */
class EngineStore(context: Context) {
    val prefs: SharedPreferences =
        context.getSharedPreferences("torrentx", Context.MODE_PRIVATE)
    val defsDir: File = File(context.filesDir, "cardigann/definitions")
    val customDir: File = File(context.filesDir, "custom-definitions").apply { mkdirs() }

    var flaresolverr: String
        get() = prefs.getString("flaresolverr", "") ?: ""
        set(v) = prefs.edit().putString("flaresolverr", v).apply()

    var timeoutSecs: Int
        get() = prefs.getInt("timeout", 15)
        set(v) = prefs.edit().putInt("timeout", v).apply()

    // Per-definition extra links: defId -> mirror URLs tried before the def's own links
    fun allLinks(): MutableMap<String, MutableList<String>> {
        val out = HashMap<String, MutableList<String>>()
        try {
            val raw = prefs.getString("links", "") ?: ""
            if (raw.isNotBlank()) {
                val o = JSONObject(raw)
                val it = o.keys()
                while (it.hasNext()) {
                    val id = it.next()
                    val arr = o.optJSONArray(id) ?: continue
                    val l = ArrayList<String>()
                    for (i in 0 until arr.length()) {
                        arr.optString(i).takeIf { it.isNotBlank() }?.let { l.add(it) }
                    }
                    if (l.isNotEmpty()) out[id] = l
                }
            }
        } catch (_: Exception) {
        }
        // one-time migration of the old single "defId=url" value
        val legacy = (prefs.getString("extra_link", "") ?: "").trim()
        if (legacy.isNotEmpty()) {
            val idx = legacy.indexOf('=')
            if (idx > 0 && idx < legacy.length - 1) {
                val id = legacy.substring(0, idx).trim()
                val url = legacy.substring(idx + 1).trim()
                val l = out.getOrPut(id) { ArrayList() }
                if (url !in l) l.add(url)
            }
            prefs.edit().remove("extra_link").apply()
        }
        return out
    }

    private fun saveLinks(map: Map<String, List<String>>) {
        val o = JSONObject()
        for ((id, urls) in map) if (urls.isNotEmpty()) {
            val arr = JSONArray()
            for (u in urls) arr.put(u)
            o.put(id, arr)
        }
        prefs.edit().putString("links", o.toString()).apply()
    }

    fun linksFor(defId: String): List<String> = allLinks()[defId] ?: emptyList()

    fun addLink(defId: String, url: String) {
        val m = allLinks()
        val l = m.getOrPut(defId) { ArrayList() }
        if (url !in l) l.add(url)
        saveLinks(m)
    }

    fun removeLink(defId: String, url: String) {
        val m = allLinks()
        m[defId]?.remove(url)
        if (m[defId].isNullOrEmpty()) m.remove(defId)
        saveLinks(m)
    }

    /** Package that receives ▶ directly; blank = system chooser. */
    var playerPackage: String
        get() = prefs.getString("player_package", "app.gyrolet.mpvrx") ?: "app.gyrolet.mpvrx"
        set(v) = prefs.edit().putString("player_package", v).apply()

    var jackettUrl: String
        get() = prefs.getString("jackett_url", "") ?: ""
        set(v) = prefs.edit().putString("jackett_url", v).apply()

    var jackettKey: String
        get() = prefs.getString("jackett_key", "") ?: ""
        set(v) = prefs.edit().putString("jackett_key", v).apply()

    /** Launcher entry: "glass" (default) or "mono". */
    var launcherIcon: String
        get() = prefs.getString("launcher_icon", "glass") ?: "glass"
        set(v) = prefs.edit().putString("launcher_icon", v).apply()

    var themeLight: Boolean
        get() = prefs.getBoolean("theme_light", false)
        set(v) = prefs.edit().putBoolean("theme_light", v).apply()

    /** Material You palette seeded from the wallpaper (Android 12+); on by default. */
    var dynamicColor: Boolean
        get() = prefs.getBoolean("dynamic_color", true)
        set(v) = prefs.edit().putBoolean("dynamic_color", v).apply()

    var category: String
        get() = prefs.getString("category", "All") ?: "All"
        set(v) = prefs.edit().putString("category", v).apply()

    var sortMode: String
        get() = prefs.getString("sort", "Seeds") ?: "Seeds"
        set(v) = prefs.edit().putString("sort", v).apply()

    var lastQuery: String
        get() = prefs.getString("last_query", "ubuntu") ?: "ubuntu"
        set(v) = prefs.edit().putString("last_query", v).apply()

    var history: List<String>
        get() = (prefs.getString("history", "") ?: "").split('\u001e').filter { it.isNotBlank() }
        set(v) = prefs.edit().putString("history", v.take(10).joinToString("\u001e")).apply()

    // Liquid-glass appearance
    var glassEnabled: Boolean
        get() = prefs.getBoolean("glass_enabled", true)
        set(v) = prefs.edit().putBoolean("glass_enabled", v).apply()
    var glassBlur: Float
        get() = prefs.getFloat("glass_blur", 16f)
        set(v) = prefs.edit().putFloat("glass_blur", v).apply()
    var glassLensH: Float
        get() = prefs.getFloat("glass_lens_h", 12f)
        set(v) = prefs.edit().putFloat("glass_lens_h", v).apply()
    var glassLensA: Float
        get() = prefs.getFloat("glass_lens_a", 26f)
        set(v) = prefs.edit().putFloat("glass_lens_a", v).apply()
    var glassChroma: Boolean
        get() = prefs.getBoolean("glass_chroma", true)
        set(v) = prefs.edit().putBoolean("glass_chroma", v).apply()

    // Disabled definition ids
    fun disabled(): MutableSet<String> =
        (prefs.getStringSet("disabled", emptySet()) ?: emptySet()).toMutableSet().also {
            disabledCache = it
        }

    private var disabledCache: MutableSet<String>? = null
    private fun disabledSet(): MutableSet<String> = disabledCache ?: disabled()
    fun setDisabled(id: String, disabled: Boolean) {
        val s = disabledSet()
        if (disabled) s.add(id) else s.remove(id)
        prefs.edit().putStringSet("disabled", s.toSet()).apply()
    }

    // Per-definition settings overrides: defId -> key -> value
    private fun overridesStore(): MutableMap<String, MutableMap<String, String>> {
        val out = HashMap<String, MutableMap<String, String>>()
        try {
            val raw = prefs.getString("overrides", "") ?: ""
            if (raw.isBlank()) return out
            val o = JSONObject(raw)
            val it = o.keys()
            while (it.hasNext()) {
                val id = it.next()
                val inner = o.optJSONObject(id) ?: continue
                val m = HashMap<String, String>()
                val kit = inner.keys()
                while (kit.hasNext()) {
                    val k = kit.next()
                    m[k] = inner.optString(k)
                }
                out[id] = m
            }
        } catch (_: Exception) {
        }
        return out
    }

    fun override(defId: String, key: String): String? = overridesStore()[defId]?.get(key)

    fun overridesFor(defId: String): Map<String, String> = overridesStore()[defId] ?: emptyMap()

    fun setOverride(defId: String, key: String, value: String?) {
        val store = overridesStore()
        val m = store.getOrPut(defId) { HashMap() }
        if (value == null) m.remove(key) else m[key] = value
        if (m.isEmpty()) store.remove(defId)
        val o = JSONObject()
        for ((id, inner) in store) {
            val io = JSONObject()
            for ((k, v) in inner) io.put(k, v)
            o.put(id, io)
        }
        prefs.edit().putString("overrides", o.toString()).apply()
    }

    fun clearOverrides(defId: String) {
        val store = overridesStore()
        store.remove(defId)
        val o = JSONObject()
        for ((id, inner) in store) {
            val io = JSONObject()
            for ((k, v) in inner) io.put(k, v)
            o.put(id, io)
        }
        prefs.edit().putString("overrides", o.toString()).apply()
    }

    // Custom YAML definitions (files/custom-definitions/<id>.yml, copied into defsDir)
    fun customIds(): List<String> =
        customDir.listFiles { f -> f.isFile && f.name.endsWith(".yml") }
            ?.map { it.name.removeSuffix(".yml") }?.sorted() ?: emptyList()

    fun customYaml(id: String): String =
        File(customDir, "$id.yml").takeIf { it.isFile }?.readText() ?: ""

    fun saveCustom(id: String, yaml: String) {
        customDir.mkdirs()
        File(customDir, "$id.yml").writeText(yaml)
        defsDir.mkdirs()
        File(defsDir, "$id.yml").writeText(yaml)
    }

    fun deleteCustom(id: String) {
        File(customDir, "$id.yml").delete()
        File(defsDir, "$id.yml").delete()
    }

    private fun materializeCustom() {
        val files = customDir.listFiles { f -> f.isFile && f.name.endsWith(".yml") } ?: return
        defsDir.mkdirs()
        for (f in files) {
            val dst = File(defsDir, f.name)
            try {
                f.copyTo(dst, overwrite = true)
            } catch (_: Exception) {
            }
        }
    }

    /** Preference schema version; future migrations branch on this instead of guessing. */
    val schema: Int get() = prefs.getInt("schema", 1)

    // Favourites (row keys: magnet URI, or title+tracker when no magnet)
    fun favorites(): MutableSet<String> =
        (prefs.getStringSet("favorites", emptySet()) ?: emptySet()).toMutableSet()

    fun setFavorite(key: String, on: Boolean) {
        val s = favorites()
        if (on) s.add(key) else s.remove(key)
        prefs.edit().putStringSet("favorites", s).apply()
    }

    /** Snapshot every user setting (not raw engine state) as schema-versioned JSON. */
    fun exportJson(): String {
        val o = JSONObject()
        o.put("schema", 2)
        o.put("flaresolverr", flaresolverr)
        o.put("timeout", timeoutSecs)
        o.put("jackett_url", jackettUrl)
        o.put("jackett_key", jackettKey)
        o.put("category", category)
        o.put("sort", sortMode)
        o.put("last_query", lastQuery)
        o.put("glass_enabled", glassEnabled)
        o.put("glass_blur", glassBlur.toDouble())
        o.put("glass_lens_h", glassLensH.toDouble())
        o.put("glass_lens_a", glassLensA.toDouble())
        o.put("glass_chroma", glassChroma)
        o.put("theme_light", themeLight)
        o.put("dynamic_color", dynamicColor)
        o.put("launcher_icon", launcherIcon)
        o.put("history", JSONArray(history))
        o.put("disabled", JSONArray(disabled().toList()))
        o.put("favorites", JSONArray(favorites().toList()))
        val lo = JSONObject()
        for ((id, urls) in allLinks()) lo.put(id, JSONArray(urls))
        o.put("links", lo)
        val oo = JSONObject()
        for ((id, inner) in overridesStore()) {
            val io = JSONObject()
            for ((k, v) in inner) io.put(k, v)
            oo.put(id, io)
        }
        o.put("overrides", oo)
        return o.toString()
    }

    /** Restore a backup produced by [exportJson]; unknown keys are ignored. Returns error text or null. */
    fun importJson(raw: String): String? {
        val o = try {
            JSONObject(raw)
        } catch (_: Exception) {
            return "Invalid JSON"
        }
        if (o.optInt("schema", 0) < 2) return "Unsupported backup schema (need 2+)"
        val ed = prefs.edit()
        if (o.has("flaresolverr")) ed.putString("flaresolverr", o.optString("flaresolverr"))
        if (o.has("timeout")) ed.putInt("timeout", o.optInt("timeout", 15).coerceIn(3, 60))
        if (o.has("jackett_url")) ed.putString("jackett_url", o.optString("jackett_url"))
        if (o.has("jackett_key")) ed.putString("jackett_key", o.optString("jackett_key"))
        if (o.has("category")) ed.putString("category", o.optString("category", "All"))
        if (o.has("sort")) ed.putString("sort", o.optString("sort", "Seeds"))
        if (o.has("last_query")) ed.putString("last_query", o.optString("last_query", "ubuntu"))
        if (o.has("glass_enabled")) ed.putBoolean("glass_enabled", o.optBoolean("glass_enabled", true))
        if (o.has("glass_blur")) ed.putFloat("glass_blur", o.optDouble("glass_blur", 16.0).toFloat())
        if (o.has("glass_lens_h")) ed.putFloat("glass_lens_h", o.optDouble("glass_lens_h", 12.0).toFloat())
        if (o.has("glass_lens_a")) ed.putFloat("glass_lens_a", o.optDouble("glass_lens_a", 26.0).toFloat())
        if (o.has("glass_chroma")) ed.putBoolean("glass_chroma", o.optBoolean("glass_chroma", true))
        if (o.has("theme_light")) ed.putBoolean("theme_light", o.optBoolean("theme_light", false))
        if (o.has("dynamic_color")) ed.putBoolean("dynamic_color", o.optBoolean("dynamic_color", true))
        if (o.has("launcher_icon")) ed.putString("launcher_icon", o.optString("launcher_icon", "glass"))
        o.optJSONArray("history")?.let { a ->
            val l = ArrayList<String>()
            for (i in 0 until a.length()) l.add(a.optString(i))
            ed.putString("history", l.filter { it.isNotBlank() }.take(10).joinToString("\u001e"))
        }
        o.optJSONArray("disabled")?.let { a ->
            val st = HashSet<String>()
            for (i in 0 until a.length()) a.optString(i).takeIf { it.isNotBlank() }?.let { st.add(it) }
            ed.putStringSet("disabled", st)
            disabledCache = st
        }
        o.optJSONArray("favorites")?.let { a ->
            val st = HashSet<String>()
            for (i in 0 until a.length()) a.optString(i).takeIf { it.isNotBlank() }?.let { st.add(it) }
            ed.putStringSet("favorites", st)
        }
        o.optJSONObject("links")?.let { lo ->
            val m = HashMap<String, MutableList<String>>()
            val it = lo.keys()
            while (it.hasNext()) {
                val id = it.next()
                val arr = lo.optJSONArray(id) ?: continue
                val l = ArrayList<String>()
                for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let { l.add(it) }
                if (l.isNotEmpty()) m[id] = l
            }
            saveLinks(m)
        }
        o.optJSONObject("overrides")?.let { ed.putString("overrides", it.toString()) }
        ed.putInt("schema", 2)
        ed.apply()
        return null
    }

    /** Build a fresh client and replay every persisted customisation into it. */
    fun buildEngine(): Cardigann {
        materializeCustom()
        val e = Cardigann(
            defsDir = defsDir.absolutePath,
            flaresolverrUrl = flaresolverr.trim().ifBlank { null },
            timeoutSecs = timeoutSecs.toLong(),
        )
        for (id in disabledSet().toList()) {
            try {
                e.setDisabled(id, true)
            } catch (_: Exception) {
            }
        }
        for ((id, inner) in overridesStore()) {
            for ((k, v) in inner) {
                try {
                    e.setConfig(id, k, v)
                } catch (_: Exception) {
                }
            }
        }
        for ((id, urls) in allLinks()) {
            for (u in urls) {
                try {
                    e.addLink(id, u)
                } catch (_: Exception) {
                }
            }
        }
        return e
    }
}

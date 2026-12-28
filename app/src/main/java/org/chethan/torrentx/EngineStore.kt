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

    var jackettUrl: String
        get() = prefs.getString("jackett_url", "") ?: ""
        set(v) = prefs.edit().putString("jackett_url", v).apply()

    var jackettKey: String
        get() = prefs.getString("jackett_key", "") ?: ""
        set(v) = prefs.edit().putString("jackett_key", v).apply()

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

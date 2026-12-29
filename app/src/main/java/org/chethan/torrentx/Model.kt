package org.chethan.torrentx

import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Locale

data class Row(
    val title: String,
    val tracker: String,
    val category: String,
    val sizeBytes: Long,
    val size: String,
    val seeds: Int,
    val leech: Int,
    val date: String,
    val magnet: String,
) {
    val key: String get() = magnet.ifBlank { title + tracker }
}

data class DefSetting(
    val name: String,
    val type: String,
    val label: String,
    val default: String?,
    val options: List<Pair<String, String>>,
)

data class DefInfo(
    val id: String,
    val name: String,
    val description: String,
    val language: String,
    val categories: List<String>,
    val settings: List<DefSetting>,
)

fun humanSize(bytes: Long?): String {
    if (bytes == null || bytes <= 0L) return "—"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var v = bytes.toDouble()
    var i = 0
    while (v >= 1024 && i < units.lastIndex) {
        v /= 1024
        i++
    }
    return if (i == 0) "$bytes B" else String.format(Locale.US, "%.1f %s", v, units[i])
}

private val DATE_FORMATS = listOf(
    "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm", "yyyy-MM-dd",
    "EEE, dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm:ss z", "EEE, dd MMM yyyy HH:mm:ss",
    "EEE, dd MMM yyyy HH:mm", "dd MMM yyyy HH:mm:ss", "dd-MM-yyyy HH:mm:ss",
    "EEE, dd MMM yyyy", "dd MMM yyyy", "MMM d, yyyy",
    "yyyy/MM/dd HH:mm:ss", "yyyy/MM/dd",
    "yyyy-MM-dd'T'HH:mm:ssXXX", "yyyy-MM-dd'T'HH:mm:ss.SSSXXX", "yyyy-MM-dd'T'HH:mm:ss", "yyyy-MM-dd'T'HH:mm",
)

/** Normalise the various tracker date formats (RFC 822, ISO, ...) to yyyy-MM-dd. */
fun normalizeDate(raw: String): String {
    val s = raw.trim()
    if (s.isEmpty()) return ""
    for (p in DATE_FORMATS) {
        try {
            val d = SimpleDateFormat(p, Locale.US).parse(s)
            if (d != null) return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d)
        } catch (_: Exception) {
        }
    }
    // last resort: a leading yyyy-MM-dd is already fine, otherwise keep a short token
    return Regex("^\\d{4}-\\d{2}-\\d{2}").find(s)?.value ?: s.take(10)
}

fun parseRows(json: String): List<Row> {
    val out = ArrayList<Row>()
    try {
        val arr = JSONArray(json)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val title = o.optString("title").trim()
            if (title.isEmpty()) continue
            val sizeBytes = if (o.isNull("size")) 0L else o.optLong("size")
            out += Row(
                title = title,
                tracker = o.optString("tracker").ifBlank { "—" },
                category = o.optString("category_desc"),
                sizeBytes = sizeBytes,
                size = humanSize(sizeBytes),
                seeds = if (o.isNull("seeders")) -1 else o.optInt("seeders"),
                leech = if (o.isNull("peers")) -1 else o.optInt("peers"),
                date = normalizeDate(o.optString("publish_date")),
                magnet = o.optString("magnet_uri"),
            )
        }
    } catch (_: Exception) {
    }
    return out
}

fun parseDefinitions(json: String): List<DefInfo> {
    val out = ArrayList<DefInfo>()
    try {
        val arr = JSONArray(json)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            if (id.isEmpty()) continue
            val cats = ArrayList<String>()
            val catsArr = o.optJSONArray("categories")
            if (catsArr != null) for (j in 0 until catsArr.length()) cats.add(catsArr.optString(j))
            val settings = ArrayList<DefSetting>()
            val sArr = o.optJSONArray("settings")
            if (sArr != null) for (j in 0 until sArr.length()) {
                val s = sArr.optJSONObject(j) ?: continue
                val options = ArrayList<Pair<String, String>>()
                val opts = s.optJSONObject("options")
                if (opts != null) {
                    val it = opts.keys()
                    while (it.hasNext()) {
                        val k = it.next()
                        options += k to opts.optString(k, k)
                    }
                }
                settings += DefSetting(
                    name = s.optString("name"),
                    type = s.optString("type").ifBlank { "text" },
                    label = s.optString("label").ifBlank { s.optString("name") },
                    default = if (s.isNull("default")) null else s.optString("default"),
                    options = options,
                )
            }
            out += DefInfo(
                id = id,
                name = o.optString("name").ifBlank { id },
                description = o.optString("description"),
                language = o.optString("language"),
                categories = cats,
                settings = settings,
            )
        }
    } catch (_: Exception) {
    }
    return out
}

/** True when the YAML has `id: <expected>` and `type: public` at column 0. */
fun validateCustomYaml(expectedId: String, yaml: String): String? {
    val idRe = Regex("(?m)^id:\\s*['\"]?([^'\"\\s#]+)")
    val gotId = idRe.find(yaml)?.groupValues?.get(1)
        ?: return "YAML needs an `id:` line at the start"
    if (gotId != expectedId) return "`id:` in the YAML ($gotId) must match the id field ($expectedId)"
    if (!Regex("(?m)^type:\\s*['\"]?public['\"]?\\s*$").containsMatchIn(yaml)) {
        return "YAML needs `type: public`"
    }
    return null
}

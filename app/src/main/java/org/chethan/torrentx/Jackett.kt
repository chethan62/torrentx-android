package org.chethan.torrentx

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale

/** Android 17 (API 37) runtime permission needed to talk to LAN hosts such as a local Jackett. */
internal const val LOCAL_NETWORK_PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"

internal fun hasLocalNetworkAccess(context: Context): Boolean =
    Build.VERSION.SDK_INT < 37 ||
        context.checkSelfPermission(LOCAL_NETWORK_PERMISSION) == PackageManager.PERMISSION_GRANTED

/** Torznab category ids for the app's category names (Jackett `cat=` filter). */
private val JACKETT_CATS = mapOf(
    "Movies" to "2000",
    "TV" to "5000",
    "Music" to "3000",
    "Games" to "1000",
    "Software" to "4000",
    "Anime" to "5070",
    "Books" to "7000",
)

/**
 * Query a local Jackett server's Torznab all-indexers endpoint and map the items
 * to app rows (`tracker` = "Jackett · <indexer>"). Throws on network/HTTP errors.
 */
/**
 * Search URL for a Jackett root (`http://pc:9117`) or a full Torznab endpoint
 * (Prowlarr `/{id}/api?apikey=…`). Null when the config is unusable.
 */
internal fun buildJackettUrl(baseUrl: String, key: String, query: String, cat: String): String? {
    val base = baseUrl.trim().trimEnd('/')
    if (base.isEmpty()) return null
    val isFullEndpoint = base.contains("/torznab", true) ||
        base.endsWith("/api", true) || base.contains("/api?", true)
    if (!isFullEndpoint && key.isBlank()) return null
    val q = URLEncoder.encode(query, "UTF-8")
    val catParam = JACKETT_CATS[cat]?.let { "&cat=$it" } ?: ""
    return if (isFullEndpoint) {
        val sep = if (base.contains('?')) "&" else "?"
        val keyPart = if (base.contains("apikey=", true)) "" else "apikey=${URLEncoder.encode(key.trim(), "UTF-8")}&"
        "$base$sep${keyPart}t=search&q=$q$catParam"
    } else {
        "$base/api/v2.0/indexers/all/results/torznab/api?apikey=${URLEncoder.encode(key.trim(), "UTF-8")}&t=search&q=$q$catParam"
    }
}

fun fetchJackett(baseUrl: String, key: String, query: String, cat: String): List<Row> {
    val url = buildJackettUrl(baseUrl, key, query, cat) ?: return emptyList()
    val conn = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 5000
        readTimeout = 25000
        setRequestProperty("User-Agent", "TorrentX-Android")
    }
    try {
        val code = conn.responseCode
        if (code !in 200..299) throw IllegalStateException("HTTP $code")
        val body = conn.inputStream.bufferedReader().use { it.readText() }
        return parseTorznab(body)
    } finally {
        conn.disconnect()
    }
}

private fun rfc822ToDate(raw: String): String {
    if (raw.isBlank()) return ""
    return try {
        val f = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US)
        f.parse(raw)?.let { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(it) } ?: raw.take(10)
    } catch (_: Exception) {
        raw.take(16)
    }
}

fun parseTorznab(xml: String): List<Row> {
    val out = ArrayList<Row>()
    val p = Xml.newPullParser()
    p.setInput(StringReader(xml))
    var inItem = false
    var title = ""
    var sizeBytes = 0L
    var seeds = -1
    var peers = -1
    var date = ""
    var indexer = ""
    var magnet = ""
    var link = ""
    var desc = ""
    var ev = p.eventType
    while (ev != XmlPullParser.END_DOCUMENT) {
        if (ev == XmlPullParser.START_TAG) {
            val name = p.name ?: ""
            if (name == "item") {
                inItem = true
                title = ""
                sizeBytes = 0L
                seeds = -1
                peers = -1
                date = ""
                indexer = ""
                magnet = ""
                link = ""
                desc = ""
            } else if (inItem) {
                when {
                    name == "jackettindexer" -> indexer = p.nextText().trim()
                    name == "title" -> title = p.nextText().trim()
                    name == "size" -> sizeBytes = p.nextText().trim().toLongOrNull() ?: 0L
                    name == "pubDate" -> date = rfc822ToDate(p.nextText().trim())
                    name == "link" -> link = p.nextText().trim()
                    name == "description" -> desc = p.nextText().trim()
                    name == "enclosure" -> {
                        val e = p.getAttributeValue(null, "url")
                        if (!e.isNullOrBlank()) link = e
                    }
                    name.endsWith("attr") -> {
                        val n = p.getAttributeValue(null, "name")
                        val v = p.getAttributeValue(null, "value") ?: ""
                        when (n) {
                            "seeders" -> seeds = v.toIntOrNull() ?: -1
                            "peers" -> peers = v.toIntOrNull() ?: -1
                            "magneturl" -> magnet = v
                        }
                    }
                }
            }
        } else if (ev == XmlPullParser.END_TAG && p.name == "item") {
            inItem = false
            if (title.isNotEmpty()) {
                out += Row(
                    title = title,
                    tracker = if (indexer.isBlank()) "Jackett" else "Jackett · $indexer",
                    category = desc,
                    sizeBytes = sizeBytes,
                    size = humanSize(sizeBytes),
                    seeds = seeds,
                    leech = peers,
                    date = date,
                    magnet = magnet.ifBlank { link },
                )
            }
        }
        ev = p.next()
    }
    return out
}

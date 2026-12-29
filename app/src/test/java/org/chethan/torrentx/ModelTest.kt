package org.chethan.torrentx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelTest {
    @Test
    fun humanSizeHandlesNullZeroAndUnits() {
        assertEquals("—", humanSize(null))
        assertEquals("—", humanSize(0))
        assertEquals("—", humanSize(-5))
        assertEquals("1.0 KB", humanSize(1024))
        assertEquals("1.0 KB", humanSize(1025))
        assertEquals("1023 B", humanSize(1023))
        assertEquals("6.1 GB", humanSize(6_517_612_871))
        assertEquals("1.0 TB", humanSize(1L shl 40))
    }

    @Test
    fun normalizeDateHandlesCommonTrackerFormats() {
        assertEquals("2026-04-25", normalizeDate("Sat, 25 Apr 2026 21:05:00 +0530"))
        assertEquals("2024-10-27", normalizeDate("2024-10-27 12:30:00"))
        assertEquals("2024-10-27", normalizeDate("2024-10-27"))
        assertEquals("2024-10-27", normalizeDate("Sat, 27 Oct 2024"))
        assertEquals("2024-10-27", normalizeDate("2024-10-27T12:30:00Z"))
        assertEquals("", normalizeDate(""))
        assertEquals("garbage", normalizeDate("garbage"))
    }

    @Test
    fun parseRowsMapsFieldsNormalisesDatesAndSkipsBlankTitles() {
        val json = """
            [
              {"title":"ubuntu-26.04-desktop-amd64.iso","tracker":"Knaben","size":6517612871,
               "seeders":104,"peers":164,"publish_date":"Sat, 25 Apr 2026 21:05:00 +0530",
               "magnet_uri":"magnet:?xt=urn:btih:AAA"},
              {"title":"  ","tracker":"x"},
              {"title":"no-magnet","tracker":"","size":null,"seeders":null,"peers":null,
               "publish_date":"","magnet_uri":""}
            ]
        """.trimIndent()
        val rows = parseRows(json)
        assertEquals(2, rows.size)
        val a = rows[0]
        assertEquals("ubuntu-26.04-desktop-amd64.iso", a.title)
        assertEquals("Knaben", a.tracker)
        assertEquals("6.1 GB", a.size)
        assertEquals(104, a.seeds)
        assertEquals(164, a.leech)
        assertEquals("2026-04-25", a.date)
        assertEquals("magnet:?xt=urn:btih:AAA", a.magnet)
        val b = rows[1]
        assertEquals("—", b.tracker)
        assertEquals("—", b.size)
        assertEquals(-1, b.seeds)
        assertEquals(-1, b.leech)
        assertEquals("", b.date)
        assertEquals("", b.magnet)
    }

    @Test
    fun validateCustomYamlRequiresMatchingIdAndPublicType() {
        val ok = "id: myidx\ntype: public\nlinks:\n  - https://x/\n"
        assertNull(validateCustomYaml("myidx", ok))
        assertNull(validateCustomYaml("myidx", "id: \"myidx\"\ntype: 'public'\n"))
        assertTrue(validateCustomYaml("myidx", "").toString().contains("id:"))
        assertTrue(validateCustomYaml("myidx", "type: public\n").toString().contains("id:"))
        assertTrue(validateCustomYaml("myidx", "id: other\ntype: public\n").toString().contains("must match"))
        assertTrue(validateCustomYaml("myidx", "id: myidx\ntype: private\n").toString().contains("type: public"))
    }

    @Test
    fun jackettUrlBuildsRootAllIndexersEndpointWithCategory() {
        assertEquals(
            "http://host:9117/api/v2.0/indexers/all/results/torznab/api?apikey=KEY&t=search&q=ubuntu&cat=2000",
            buildJackettUrl("http://host:9117/", "KEY", "ubuntu", "Movies"),
        )
        assertEquals(
            "http://host:9117/api/v2.0/indexers/all/results/torznab/api?apikey=KEY&t=search&q=matrix",
            buildJackettUrl("http://host:9117", "KEY", "matrix", "All"),
        )
        assertEquals(
            "http://host:9117/api/v2.0/indexers/all/results/torznab/api?apikey=KEY&t=search&q=a+b&cat=5070",
            buildJackettUrl("http://host:9117", "KEY", "a b", "Anime"),
        )
    }

    @Test
    fun jackettUrlAcceptsFullTorznabAndProwlarrEndpoints() {
        assertEquals(
            "http://pc:9696/1/api?apikey=K&t=search&q=ubuntu",
            buildJackettUrl("http://pc:9696/1/api?apikey=K", "", "ubuntu", "All"),
        )
        assertEquals(
            "http://pc:9696/1/api?apikey=K&t=search&q=ubuntu&cat=5000",
            buildJackettUrl("http://pc:9696/1/api", "K", "ubuntu", "TV"),
        )
        assertEquals(
            "http://x/torznab?apikey=K&t=search&q=q",
            buildJackettUrl("http://x/torznab", "K", "q", "All"),
        )
    }

    @Test
    fun jackettUrlRejectsMissingConfig() {
        assertNull(buildJackettUrl("", "KEY", "q", "All"))
        assertNull(buildJackettUrl("http://host:9117", "", "q", "All"))
        assertNull(buildJackettUrl("http://host:9117", "   ", "q", "All"))
    }
}

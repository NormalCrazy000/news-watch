package com.newswatch.check

import com.newswatch.data.WatchConfig
import com.newswatch.data.WatchImport
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckerTest {
    @Test
    fun jsonPath() {
        val root = JSONArray("""[{"id": 7, "title": {"rendered": "Ciao"}, "x": null}]""")
        assertEquals(7, Checker.path(root, "0.id"))
        assertEquals("Ciao", Checker.path(root, "0.title.rendered"))
        assertNull(Checker.path(root, "0.x"))
        assertNull(Checker.path(root, "1.id"))
    }

    @Test
    fun parsesDateFormats() {
        assertNotNull(Checker.parseDate("2026-09-15T16:03:00"))           // WordPress
        assertNotNull(Checker.parseDate("2026-09-15T16:03:00+02:00"))     // Atom
        assertNotNull(Checker.parseDate("Tue, 15 Sep 2026 16:03:00 GMT")) // RSS / HTTP
        assertNull(Checker.parseDate("ieri"))
    }

    @Test
    fun importParsesUrlAndSpec() {
        assertEquals(
            WatchImport.Url("https://a.it/news"),
            WatchImport.parse("Titolo pagina https://a.it/news"),
        )
        val spec = WatchImport.parse(
            """{"name":"A","url":"https://a.it","config":{"strategy":"css","source":"https://a.it","selector":"li"}}""",
        )
        assertTrue(spec is WatchImport.Spec)
        assertEquals(WatchConfig("css", "https://a.it", selector = "li"), (spec as WatchImport.Spec).config)
    }
}

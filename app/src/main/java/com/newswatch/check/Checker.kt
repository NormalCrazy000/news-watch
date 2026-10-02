package com.newswatch.check

import com.newswatch.data.WatchConfig
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser
import java.io.IOException
import java.security.MessageDigest
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** What a check sees right now. A different [fingerprint] than last time means "changed". */
data class Snapshot(val fingerprint: String, val date: Long? = null, val title: String? = null)

object Checker {

    suspend fun check(cfg: WatchConfig): Snapshot = when (cfg.strategy) {
        "rss" -> rss(cfg)
        "json" -> json(cfg)
        "css" -> css(cfg)
        "header" -> header(cfg)
        else -> throw IllegalArgumentException("Strategia sconosciuta: ${cfg.strategy}")
    }

    private suspend fun rss(cfg: WatchConfig): Snapshot {
        val doc = Jsoup.parse(Http.get(cfg.source).body, cfg.source, Parser.xmlParser())
        val items = doc.getElementsByTag("item").ifEmpty { doc.getElementsByTag("entry") }
        if (items.isEmpty()) throw IOException("Nessun elemento nel feed")
        // Feeds are usually newest-first, but trust dates when every item has one.
        val dated = items.map { it to parseDate(childText(it, "pubDate", "published", "updated", "dc:date")) }
        val newest = if (dated.all { it.second != null }) dated.maxBy { it.second!! } else dated.first()
        val item = newest.first
        val id = childText(item, "guid", "id", "link")
            ?: item.getElementsByTag("link").firstOrNull()?.attr("href")?.takeIf { it.isNotBlank() }
            ?: sha(item.text())
        return Snapshot(id, newest.second, childText(item, "title"))
    }

    private fun childText(e: Element, vararg tags: String): String? =
        tags.firstNotNullOfOrNull { t -> e.getElementsByTag(t).firstOrNull()?.text()?.takeIf { it.isNotBlank() } }

    private suspend fun json(cfg: WatchConfig): Snapshot {
        val root = JSONTokener(Http.get(cfg.source).body).nextValue()
        val id = path(root, cfg.idPath!!)?.toString()
            ?: throw IOException("Nessun valore in ${cfg.idPath}")
        return Snapshot(
            fingerprint = id,
            date = cfg.datePath?.let { parseDate(path(root, it)?.toString()) },
            title = cfg.titlePath?.let { path(root, it)?.toString() }?.let { Jsoup.parse(it).text() },
        )
    }

    /** Dotted path, numbers index arrays: "0.title.rendered". */
    fun path(root: Any?, p: String): Any? = p.split('.').fold(root) { cur, key ->
        when (cur) {
            is JSONObject -> cur.opt(key)
            is JSONArray -> key.toIntOrNull()?.let { cur.opt(it) }
            else -> null
        }
    }?.takeIf { it != JSONObject.NULL }

    private suspend fun css(cfg: WatchConfig): Snapshot {
        val page = Http.get(cfg.source)
        val doc = Jsoup.parse(page.body, page.url)
        doc.select("script, style, noscript, template").remove()
        cfg.remove.forEach { doc.select(it).remove() }
        val els = doc.select(cfg.selector!!)
        // An empty selection almost always means the site was redesigned: say so instead of
        // silently reporting "no change" forever.
        if (els.isEmpty()) throw IOException("Il selettore \"${cfg.selector}\" non trova più nulla")
        return when (cfg.mode ?: "text") {
            "count" -> Snapshot(els.size.toString(), title = "${els.size} elementi")
            "first" -> {
                val e = els.first()!!
                val value = cfg.attr?.let { e.absUrl(it).ifBlank { e.attr(it) } } ?: e.text()
                Snapshot(value, title = e.text().take(200))
            }
            else -> Snapshot(sha(els.joinToString("\n") { it.text() }))
        }
    }

    private suspend fun header(cfg: WatchConfig): Snapshot {
        val page = try {
            Http.get(cfg.source, "HEAD")
        } catch (e: IOException) {
            Http.get(cfg.source) // some servers reject HEAD
        }
        val lastModified = page.headers["Last-Modified"]
        val tag = page.headers["ETag"] ?: lastModified
            ?: throw IOException("Il server non invia ETag né Last-Modified")
        return Snapshot(tag, parseDate(lastModified))
    }

    fun sha(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray())
            .joinToString("") { "%02x".format(it) }.take(16)

    /** ISO 8601 (with or without zone) or RFC 1123 (RSS, HTTP). Null if unparseable. */
    fun parseDate(s: String?): Long? {
        if (s.isNullOrBlank()) return null
        val t = s.trim()
        return runCatching { OffsetDateTime.parse(t).toInstant().toEpochMilli() }
            .recoverCatching { LocalDateTime.parse(t).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
            .recoverCatching { ZonedDateTime.parse(t, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() }
            .getOrNull()
    }
}

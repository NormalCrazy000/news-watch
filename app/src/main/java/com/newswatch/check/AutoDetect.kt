package com.newswatch.check

import com.newswatch.data.WatchConfig
import org.json.JSONArray
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.net.URI

class Detection(val name: String, val config: WatchConfig, val snapshot: Snapshot, val note: String? = null)

/**
 * Picks a strategy for a plain URL, most reliable first: feed, WordPress API, page text.
 * For sites where this guesses badly, the analyze-site skill writes the config by hand.
 */
object AutoDetect {

    suspend fun detect(url: String): Detection {
        val page = Http.get(url)
        if (looksLikeFeed(page)) {
            val cfg = WatchConfig("rss", page.url)
            return Detection(url, cfg, Checker.check(cfg))
        }
        val doc = Jsoup.parse(page.body, page.url)
        val name = doc.title().ifBlank { URI(page.url).host }

        for (cfg in feedCandidates(doc) + wordpressCandidates(doc, page.url)) {
            val snap = runCatching { Checker.check(cfg) }.getOrNull() ?: continue
            return Detection(name, cfg, snap)
        }
        return pageText(doc, page.url, name)
    }

    private fun looksLikeFeed(p: Page): Boolean {
        val head = p.body.take(500)
        return ("xml" in p.contentType || head.trimStart().startsWith("<?xml")) &&
            ("<rss" in head || "<feed" in head)
    }

    private fun feedCandidates(doc: Document): List<WatchConfig> =
        doc.select("link[rel=alternate][type~=(rss|atom)]")
            .filterNot { it.attr("title").contains("comment", ignoreCase = true) }
            .map { it.absUrl("href") }
            .filter { it.isNotBlank() }
            .distinct()
            // The most specific feed (e.g. a category's) comes last on WordPress pages.
            .reversed()
            .map { WatchConfig("rss", it) }

    private suspend fun wordpressCandidates(doc: Document, pageUrl: String): List<WatchConfig> {
        val api = doc.selectFirst("link[rel='https://api.w.org/']")?.absUrl("href")
            // Themes often only mention it escaped inside scripts ("\/wp-json\/").
            ?: if (doc.html().contains("wp-content") || doc.html().contains("wp-json"))
                URI(pageUrl).resolve("/wp-json/").toString() else return emptyList()
        val base = api.trimEnd('/')

        fun posts(filter: String) = WatchConfig(
            strategy = "json",
            source = "$base/wp/v2/posts?per_page=1$filter&_fields=id,date,title,link",
            idPath = "0.id", datePath = "0.date", titlePath = "0.title.rendered",
        )

        // Category archive pages carry their id in the body class: "category category-6".
        Regex("""\bcategory-(\d+)\b""").find(doc.body().className())?.let {
            return listOf(posts("&categories=${it.groupValues[1]}"))
        }
        val path = URI(pageUrl).path.trim('/')
        if (path.isEmpty()) return listOf(posts(""))
        // Otherwise the last path segment may be a category slug.
        val slug = path.substringAfterLast('/')
        val id = runCatching {
            val a = JSONArray(Http.get("$base/wp/v2/categories?slug=$slug&_fields=id").body)
            a.getJSONObject(0).getInt("id")
        }.getOrNull()
        return listOfNotNull(id?.let { posts("&categories=$it") })
    }

    private suspend fun pageText(doc: Document, url: String, name: String): Detection {
        val selector = listOf("main", "[role=main]", "#content", "#main", ".content", "article")
            .firstOrNull { doc.selectFirst(it) != null } ?: "body"
        val cfg = WatchConfig(
            strategy = "css", source = url, selector = selector, mode = "text",
            remove = listOf("nav", "header", "footer", "aside", "form", "iframe",
                "[class*=cookie]", "[id*=cookie]", "[class*=banner]"),
        )
        // Fetch twice: if the text differs a second later, this page would notify every time.
        val first = Checker.check(cfg)
        val second = Checker.check(cfg)
        val note = if (first.fingerprint != second.fingerprint)
            "Attenzione: la pagina cambia a ogni visita, servirà un'analisi più precisa con la skill."
        else "Controllo generico sul testo di \"$selector\": può dare qualche falso positivo."
        return Detection(name, cfg, second, note)
    }
}

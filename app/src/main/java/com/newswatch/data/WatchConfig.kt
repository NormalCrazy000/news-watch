package com.newswatch.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * How to detect a change on a site. This is exactly the JSON the analyze-site skill produces,
 * so a new site normally needs a new config, not new code.
 *
 * Strategies:
 *  - "rss":    [source] is an RSS/Atom feed; fingerprint = id/link of the newest item.
 *  - "json":   [source] returns JSON (e.g. WordPress /wp-json/wp/v2/posts); fingerprint = value at
 *              [idPath], optional date at [datePath] and title at [titlePath]. Paths are dotted,
 *              numbers index arrays: "0.title.rendered".
 *  - "css":    [source] is an HTML page; elements matching [selector] (after dropping [remove]):
 *                mode "text"  -> hash of their visible text
 *                mode "count" -> how many there are
 *                mode "first" -> text (or [attr]) of the first one, also used as the title
 *  - "header": fingerprint = ETag or Last-Modified of [source].
 */
data class WatchConfig(
    val strategy: String,
    val source: String,
    val selector: String? = null,
    val mode: String? = null,
    val attr: String? = null,
    val remove: List<String> = emptyList(),
    val idPath: String? = null,
    val datePath: String? = null,
    val titlePath: String? = null,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("strategy", strategy)
        put("source", source)
        selector?.let { put("selector", it) }
        mode?.let { put("mode", it) }
        attr?.let { put("attr", it) }
        if (remove.isNotEmpty()) put("remove", JSONArray(remove))
        idPath?.let { put("idPath", it) }
        datePath?.let { put("datePath", it) }
        titlePath?.let { put("titlePath", it) }
    }

    /** One-line description for the list. */
    fun label(): String = when (strategy) {
        "rss" -> "Feed RSS"
        "json" -> if (source.contains("/wp-json/")) "API WordPress" else "API JSON"
        "css" -> "Pagina (${mode ?: "text"}: $selector)"
        "header" -> "Header HTTP"
        else -> strategy
    }

    companion object {
        val STRATEGIES = setOf("rss", "json", "css", "header")

        fun fromJson(o: JSONObject): WatchConfig {
            val strategy = o.getString("strategy")
            require(strategy in STRATEGIES) { "Strategia sconosciuta: $strategy" }
            val cfg = WatchConfig(
                strategy = strategy,
                source = o.getString("source"),
                selector = o.optStringOrNull("selector"),
                mode = o.optStringOrNull("mode"),
                attr = o.optStringOrNull("attr"),
                remove = o.optJSONArray("remove")?.let { a -> List(a.length()) { a.getString(it) } }
                    ?: emptyList(),
                idPath = o.optStringOrNull("idPath"),
                datePath = o.optStringOrNull("datePath"),
                titlePath = o.optStringOrNull("titlePath"),
            )
            if (strategy == "css") require(cfg.selector != null) { "css richiede \"selector\"" }
            if (strategy == "json") require(cfg.idPath != null) { "json richiede \"idPath\"" }
            return cfg
        }
    }
}

fun JSONObject.optStringOrNull(key: String): String? =
    if (has(key) && !isNull(key)) getString(key) else null

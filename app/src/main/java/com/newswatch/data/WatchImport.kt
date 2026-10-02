package com.newswatch.data

import org.json.JSONObject

/**
 * What the user types/shares to add a watch: either a plain URL (auto-detect) or the JSON the
 * analyze-site skill produces:
 *
 *   {"name": "...", "url": "https://page/to/open", "config": {"strategy": "...", ...}}
 */
sealed interface WatchImport {
    data class Url(val url: String) : WatchImport
    data class Spec(val name: String?, val url: String, val config: WatchConfig) : WatchImport

    companion object {
        private val URL = Regex("""https?://\S+""")

        fun parse(text: String): WatchImport {
            val t = text.trim()
            if (t.startsWith("{")) {
                val o = JSONObject(t)
                val cfg = WatchConfig.fromJson(o.getJSONObject("config"))
                return Spec(o.optStringOrNull("name"), o.optStringOrNull("url") ?: cfg.source, cfg)
            }
            // Browsers often share "Page title https://...": keep just the link.
            val url = URL.find(t)?.value ?: throw IllegalArgumentException("Nessun link trovato")
            return Url(url)
        }

        fun export(w: Watch): String = JSONObject()
            .put("name", w.name)
            .put("url", w.url)
            .put("config", w.config.toJson())
            .toString(2)
    }
}

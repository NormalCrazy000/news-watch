package com.newswatch.data

import org.json.JSONObject

/** A monitored page and what we know about it. Times are epoch millis. */
data class Watch(
    val id: String,
    val name: String,
    /** Page opened when the user taps the watch or its notification. */
    val url: String,
    val config: WatchConfig,
    val addedAt: Long,
    val fingerprint: String? = null,
    /** Last change: the item's own date when the source has one, else when we noticed it. */
    val lastChangedAt: Long? = null,
    val lastTitle: String? = null,
    val lastCheckedAt: Long? = null,
    val lastError: String? = null,
    /** Changed since the user last opened it. */
    val unseen: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("url", url)
        put("config", config.toJson())
        put("addedAt", addedAt)
        put("fingerprint", fingerprint)
        put("lastChangedAt", lastChangedAt)
        put("lastTitle", lastTitle)
        put("lastCheckedAt", lastCheckedAt)
        put("lastError", lastError)
        put("unseen", unseen)
    }

    companion object {
        fun fromJson(o: JSONObject) = Watch(
            id = o.getString("id"),
            name = o.getString("name"),
            url = o.getString("url"),
            config = WatchConfig.fromJson(o.getJSONObject("config")),
            addedAt = o.getLong("addedAt"),
            fingerprint = o.optStringOrNull("fingerprint"),
            lastChangedAt = o.optLongOrNull("lastChangedAt"),
            lastTitle = o.optStringOrNull("lastTitle"),
            lastCheckedAt = o.optLongOrNull("lastCheckedAt"),
            lastError = o.optStringOrNull("lastError"),
            unseen = o.optBoolean("unseen"),
        )
    }
}

private fun JSONObject.optLongOrNull(key: String): Long? =
    if (has(key) && !isNull(key)) getLong(key) else null

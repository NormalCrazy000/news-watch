package com.newswatch.check

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

class Page(val url: String, val contentType: String, val body: String, val headers: okhttp3.Headers)

object Http {
    // Some sites serve bots a different (or no) page, so look like a normal mobile browser.
    private const val UA =
        "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0 Mobile Safari/537.36"

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun get(url: String, method: String = "GET"): Page = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).method(method, null)
            .header("User-Agent", UA)
            .header("Accept-Language", "it-IT,it;q=0.9,en;q=0.8")
            .build()
        client.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            Page(
                url = r.request.url.toString(),
                contentType = r.header("Content-Type").orEmpty(),
                body = if (method == "HEAD") "" else r.body?.string().orEmpty(),
                headers = r.headers,
            )
        }
    }
}

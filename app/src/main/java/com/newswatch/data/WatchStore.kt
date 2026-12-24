package com.newswatch.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import java.io.File

/**
 * All watches in one JSON file. A handful of sites doesn't need a database, and a plain file is
 * easy to inspect (debug build only:
 * `adb shell run-as com.newswatch.debug cat files/watches.json`).
 */
class WatchStore private constructor(context: Context) {
    private val file = File(context.filesDir, "watches.json")
    private val mutex = Mutex()
    private val _watches = MutableStateFlow(load())
    val watches: StateFlow<List<Watch>> = _watches

    private fun load(): List<Watch> {
        if (!file.exists()) return emptyList()
        val a = JSONArray(file.readText())
        return List(a.length()) { Watch.fromJson(a.getJSONObject(it)) }
    }

    /** Applies [transform] atomically and persists the result. */
    suspend fun update(transform: (List<Watch>) -> List<Watch>) = mutex.withLock {
        val next = transform(_watches.value)
        val tmp = File(file.parentFile, "watches.json.tmp")
        tmp.writeText(JSONArray(next.map { it.toJson() }).toString(2))
        tmp.renameTo(file)
        _watches.value = next
    }

    suspend fun upsert(w: Watch) = update { list ->
        if (list.any { it.id == w.id }) list.map { if (it.id == w.id) w else it } else list + w
    }

    suspend fun delete(id: String) = update { list -> list.filterNot { it.id == id } }

    suspend fun modify(id: String, f: (Watch) -> Watch) = update { list ->
        list.map { if (it.id == id) f(it) else it }
    }

    companion object {
        @Volatile private var instance: WatchStore? = null
        fun get(context: Context): WatchStore =
            instance ?: synchronized(this) {
                instance ?: WatchStore(context.applicationContext).also { instance = it }
            }
    }
}

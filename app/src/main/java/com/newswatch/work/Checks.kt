package com.newswatch.work

import android.content.Context
import com.newswatch.check.Checker
import com.newswatch.check.Snapshot
import com.newswatch.data.Watch
import com.newswatch.data.WatchStore

/** Runs checks and folds the results into the store; shared by the worker and "Controlla ora". */
object Checks {

    /** Checks every watch; returns the ones that changed. */
    suspend fun runAll(context: Context): List<Watch> {
        val store = WatchStore.get(context)
        return store.watches.value.mapNotNull { runOne(context, it.id) }
    }

    /** Checks one watch; returns it (updated) if it changed. */
    suspend fun runOne(context: Context, id: String): Watch? {
        val store = WatchStore.get(context)
        val w = store.watches.value.firstOrNull { it.id == id } ?: return null
        val now = System.currentTimeMillis()
        val result = runCatching { Checker.check(w.config) }
        var changed: Watch? = null
        store.modify(id) { cur ->
            result.fold(
                onSuccess = { snap -> apply(cur, snap, now).also { if (it.unseen && !cur.unseen) changed = it } },
                onFailure = { e -> cur.copy(lastCheckedAt = now, lastError = e.message ?: e.javaClass.simpleName) },
            )
        }
        return changed
    }

    fun apply(w: Watch, snap: Snapshot, now: Long): Watch {
        val base = w.copy(lastCheckedAt = now, lastError = null)
        if (w.fingerprint == null) {
            // First check: just a baseline. The source's own date, if any, is the last change.
            return base.copy(fingerprint = snap.fingerprint, lastChangedAt = snap.date, lastTitle = snap.title)
        }
        if (w.fingerprint == snap.fingerprint) return base
        // The newest item got older: something was deleted, not published. Track it quietly.
        val prev = w.lastChangedAt
        if (snap.date != null && prev != null && snap.date < prev) {
            return base.copy(fingerprint = snap.fingerprint, lastChangedAt = snap.date, lastTitle = snap.title)
        }
        return base.copy(
            fingerprint = snap.fingerprint,
            lastChangedAt = snap.date ?: now,
            lastTitle = snap.title,
            unseen = true,
        )
    }
}

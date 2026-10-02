package com.newswatch.work

import android.content.Context
import com.newswatch.check.AutoDetect
import com.newswatch.check.Checker
import com.newswatch.data.Watch
import com.newswatch.data.WatchImport
import com.newswatch.data.WatchStore
import java.util.UUID

object AddWatch {

    /**
     * Adds a URL (auto-detecting the strategy) or a skill config. A config for a URL already
     * watched replaces that watch's config, so re-running the skill on a site just updates it.
     * Nothing is saved unless the first check succeeds. Returns a message for the user.
     */
    suspend fun add(context: Context, text: String): String {
        val store = WatchStore.get(context)
        val now = System.currentTimeMillis()
        return when (val imp = WatchImport.parse(text)) {
            is WatchImport.Url -> {
                if (store.watches.value.any { it.url == imp.url }) return "Pagina già monitorata"
                val det = AutoDetect.detect(imp.url)
                val w = Watch(UUID.randomUUID().toString(), det.name, imp.url, det.config, now)
                store.upsert(Checks.apply(w, det.snapshot, now))
                det.note ?: "Aggiunta (${det.config.label()})"
            }
            is WatchImport.Spec -> {
                val snap = Checker.check(imp.config)
                val old = store.watches.value.firstOrNull { it.url == imp.url }
                val w = Watch(
                    id = old?.id ?: UUID.randomUUID().toString(),
                    name = imp.name ?: old?.name ?: imp.url,
                    url = imp.url,
                    config = imp.config,
                    addedAt = old?.addedAt ?: now,
                )
                store.upsert(Checks.apply(w, snap, now))
                (if (old != null) "Configurazione aggiornata" else "Aggiunta") + " (${imp.config.label()})"
            }
        }
    }
}

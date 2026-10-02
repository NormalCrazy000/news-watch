package com.newswatch.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.lifecycleScope
import com.newswatch.data.WatchStore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    /** Text shared into the app (a link, or a config from the skill) waiting in the add dialog. */
    private var pendingShare by mutableStateOf<String?>(null)

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        if (savedInstanceState == null) handle(intent)
        setContent {
            val dark = isSystemInDarkTheme()
            val ctx = LocalContext.current
            val colors = when {
                Build.VERSION.SDK_INT >= 31 && dark -> dynamicDarkColorScheme(ctx)
                Build.VERSION.SDK_INT >= 31 -> dynamicLightColorScheme(ctx)
                dark -> darkColorScheme()
                else -> lightColorScheme()
            }
            MaterialTheme(colorScheme = colors) {
                WatchListScreen(
                    sharedText = pendingShare,
                    onSharedConsumed = { pendingShare = null },
                    onOpen = ::openWatch,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        intent ?: return
        intent.getStringExtra(EXTRA_OPEN_WATCH)?.let { openWatch(it) }
        if (intent.action == Intent.ACTION_SEND) {
            pendingShare = intent.getStringExtra(Intent.EXTRA_TEXT)
        }
    }

    /** Marks the watch as seen and opens the site in the browser. */
    private fun openWatch(id: String) {
        val store = WatchStore.get(this)
        val w = store.watches.value.firstOrNull { it.id == id } ?: return
        lifecycleScope.launch { store.modify(id) { it.copy(unseen = false) } }
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(w.url))) }
    }

    companion object {
        const val EXTRA_OPEN_WATCH = "open_watch"
    }
}

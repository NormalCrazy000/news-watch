package com.newswatch.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.newswatch.data.Watch
import com.newswatch.data.WatchImport
import com.newswatch.data.WatchStore
import com.newswatch.work.AddWatch
import com.newswatch.work.CheckWorker
import com.newswatch.work.Checks
import com.newswatch.work.Notifications
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WatchListScreen(sharedText: String?, onSharedConsumed: () -> Unit, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    val store = remember { WatchStore.get(context) }
    val watches by store.watches.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var editor by remember { mutableStateOf<Editor?>(null) }
    var menu by remember { mutableStateOf(false) }

    LaunchedEffect(sharedText) {
        if (sharedText != null) {
            editor = Editor(sharedText, null)
            onSharedConsumed()
        }
    }

    fun checkAll() = scope.launch {
        checking = true
        val changed = Checks.runAll(context)
        checking = false
        changed.forEach { Notifications.changed(context, it) }
        toast(context, if (changed.isEmpty()) "Nessuna novità" else "Novità su ${changed.size} pagine")
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("NewsWatch") },
                actions = {
                    IconButton(onClick = { checkAll() }, enabled = !checking) {
                        Icon(Icons.Default.Refresh, "Controlla ora")
                    }
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Menu") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        val current = CheckWorker.intervalHours(context)
                        CheckWorker.INTERVALS.forEach { h ->
                            DropdownMenuItem(
                                text = { Text((if (h == current) "✓ " else "") + "Controlla ogni $h h") },
                                onClick = { CheckWorker.setIntervalHours(context, h); menu = false },
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { editor = Editor("", null) }) { Icon(Icons.Default.Add, "Aggiungi") }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (checking) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (watches.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Nessuna pagina monitorata.\nTocca + oppure condividi un link dal browser.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            LazyColumn(
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(watches.sortedByDescending { it.lastChangedAt ?: 0 }, key = { it.id }) { w ->
                    WatchCard(
                        w,
                        onOpen = { onOpen(w.id) },
                        onCheck = {
                            scope.launch {
                                Checks.runOne(context, w.id)
                                toast(context, store.watches.value.first { it.id == w.id }.lastError ?: "Controllata")
                            }
                        },
                        onEdit = { editor = Editor(WatchImport.export(w), w) },
                        onCopy = {
                            val cm = context.getSystemService(ClipboardManager::class.java)
                            cm.setPrimaryClip(ClipData.newPlainText("config", WatchImport.export(w)))
                        },
                        onDelete = { scope.launch { store.delete(w.id) } },
                    )
                }
            }
        }
    }

    editor?.let { ed ->
        EditorDialog(ed, onDismiss = { editor = null }, onSaved = { editor = null })
    }
}

/** Add dialog ([original] null) or config editor for an existing watch. */
data class Editor(val text: String, val original: Watch?)

@Composable
private fun EditorDialog(ed: Editor, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember(ed) { mutableStateOf(ed.text) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (ed.original == null) "Aggiungi pagina" else "Modifica configurazione") },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; error = null },
                    label = { Text("Link oppure configurazione JSON") },
                    textStyle = if (text.trimStart().startsWith("{"))
                        MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                    else MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                )
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp)) }
                if (busy) Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Analizzo la pagina…")
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && text.isNotBlank(), onClick = {
                scope.launch {
                    busy = true
                    try {
                        val msg = AddWatch.add(context, text)
                        // Editing a config to point at another page: drop the old watch.
                        val orig = ed.original
                        val newUrl = (WatchImport.parse(text) as? WatchImport.Spec)?.url
                        if (orig != null && newUrl != null && newUrl != orig.url) {
                            WatchStore.get(context).delete(orig.id)
                        }
                        toast(context, msg)
                        onSaved()
                    } catch (e: Exception) {
                        error = e.message ?: e.javaClass.simpleName
                    } finally {
                        busy = false
                    }
                }
            }) { Text("Salva") }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Annulla") } },
    )
}

@Composable
private fun WatchCard(
    w: Watch,
    onOpen: () -> Unit,
    onCheck: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (w.unseen) {
                        Badge(Modifier.size(10.dp), containerColor = MaterialTheme.colorScheme.primary) {}
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        w.name, style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (w.unseen) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    changedText(w.lastChangedAt),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp),
                )
                w.lastTitle?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Text(
                    w.config.label() + (w.lastCheckedAt?.let { " · controllata ${fmtTime(it)}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                w.lastError?.let {
                    Text("Errore: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Azioni") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Controlla ora") }, onClick = { menu = false; onCheck() })
                    DropdownMenuItem(text = { Text("Modifica configurazione") }, onClick = { menu = false; onEdit() })
                    DropdownMenuItem(text = { Text("Copia configurazione") }, onClick = { menu = false; onCopy() })
                    DropdownMenuItem(text = { Text("Elimina") }, onClick = { menu = false; confirmDelete = true })
                }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Eliminare \"${w.name}\"?") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Elimina") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Annulla") } },
        )
    }
}

private val DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy")
private val DATE_TIME = DateTimeFormatter.ofPattern("dd/MM HH:mm")

/** "Ultima novità: 17 giorni fa (15/09/2026)" — the day counter. */
private fun changedText(at: Long?): String {
    if (at == null) return "Nessuna novità rilevata finora"
    val day = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).toLocalDate()
    val ago = when (val d = ChronoUnit.DAYS.between(day, LocalDate.now())) {
        0L -> "oggi"
        1L -> "ieri"
        else -> "$d giorni fa"
    }
    return "Ultima novità: $ago (${day.format(DATE)})"
}

private fun fmtTime(at: Long) = Instant.ofEpochMilli(at).atZone(ZoneId.systemDefault()).format(DATE_TIME)

private fun toast(context: Context, msg: String) = Toast.makeText(context, msg, Toast.LENGTH_LONG).show()

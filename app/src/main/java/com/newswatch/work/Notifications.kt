package com.newswatch.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.newswatch.R
import com.newswatch.data.Watch
import com.newswatch.ui.MainActivity

object Notifications {
    private const val CHANNEL = "changes"

    fun createChannel(context: Context) {
        val ch = NotificationChannel(CHANNEL, "Novità sulle pagine", NotificationManager.IMPORTANCE_DEFAULT)
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    fun changed(context: Context, w: Watch) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        // Tapping goes through MainActivity so the watch is marked as seen, then opens the site.
        val open = Intent(context, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_OPEN_WATCH, w.id)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(
            context, w.id.hashCode(), open,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Novità: ${w.name}")
            .setContentText(w.lastTitle ?: "La pagina è cambiata")
            .setStyle(NotificationCompat.BigTextStyle().bigText(w.lastTitle ?: "La pagina è cambiata"))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(w.id.hashCode(), n)
    }
}

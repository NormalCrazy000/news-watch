package com.newswatch

import android.app.Application
import com.newswatch.work.CheckWorker
import com.newswatch.work.Notifications

class NewsWatchApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Notifications.createChannel(this)
        CheckWorker.schedule(this)
    }
}

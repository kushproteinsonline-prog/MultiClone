package com.multiclone.app.work

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.work.*
import com.multiclone.app.R
import com.multiclone.app.data.CloneRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WorkerEntryPoint {
    fun repository(): CloneRepository
}

/** Periodically re-checks instances with Android and (if enabled) tells the user when a work copy disappeared. */
class StatusWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val repo = EntryPointAccessors.fromApplication(applicationContext, WorkerEntryPoint::class.java).repository()
        val missing = repo.syncInstances()
        if (missing.isNotEmpty() && repo.settingsNow().notificationsEnabled) notify(missing)
        return Result.success()
    }

    private fun notify(missing: List<String>) {
        val ctx = applicationContext
        if (Build.VERSION.SDK_INT >= 33 &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("status", "Instance status", NotificationManager.IMPORTANCE_DEFAULT))
        val n = Notification.Builder(ctx, "status")
            .setSmallIcon(R.drawable.ic_logo_mono)
            .setContentTitle("Work-profile app missing")
            .setContentText(missing.joinToString(", ") + " is no longer installed in your work profile.")
            .setAutoCancel(true)
            .build()
        nm.notify(1, n)
    }

    companion object {
        fun schedule(ctx: Context) {
            val request = PeriodicWorkRequestBuilder<StatusWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork("status-check", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}

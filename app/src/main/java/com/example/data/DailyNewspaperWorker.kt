package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import java.util.Calendar
import java.util.concurrent.TimeUnit

object DailyNewspaperScheduler {
    private const val WORK_NAME = "evernia_daily_newspaper_auto"
    private const val CATCHUP_WORK_NAME = "evernia_daily_newspaper_catchup"
    private const val PREFS_NAME = "evernia_newspaper_prefs"
    private const val KEY_AUTO_ENABLED = "auto_4am_enabled"
    private const val KEY_NOTIFY_ENABLED = "notify_4am_enabled"
    private const val AUTO_REFRESH_MAX_AGE_MS = 30L * 60L * 1000L

    fun isAutoFetchEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_ENABLED, true)

    fun setAutoFetchEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_ENABLED, enabled).apply()
        if (enabled) {
            scheduleDaily4Am(context)
            enqueueCatchUpIfStale(context)
        } else {
            cancel(context)
        }
    }

    fun isNotifyEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_NOTIFY_ENABLED, true)

    fun setNotifyEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_NOTIFY_ENABLED, enabled).apply()
    }

    fun shouldAutoRefresh(
        fetchedAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
    ): Boolean {
        if (fetchedAtMillis <= 0L) return true
        if (nowMillis - fetchedAtMillis > AUTO_REFRESH_MAX_AGE_MS) return true
        val today4Am = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 4)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return nowMillis >= today4Am && fetchedAtMillis < today4Am
    }

    fun computeDelayMillisUntilNext4Am(nowMillis: Long = System.currentTimeMillis()): Long {
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val next = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 4)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return (next.timeInMillis - nowMillis).coerceAtLeast(60_000L)
    }

    fun scheduleDaily4Am(context: Context) {
        if (!isAutoFetchEnabled(context)) return
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<DailyNewspaperWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun enqueueCatchUpIfStale(context: Context) {
        if (!isAutoFetchEnabled(context)) return
        val cached = DailyNewspaperService.loadCachedEdition(context)
        if (!shouldAutoRefresh(cached?.fetchedAtMillis ?: 0L)) return
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<DailyNewspaperWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(CATCHUP_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        wm.cancelUniqueWork(WORK_NAME)
        wm.cancelUniqueWork(CATCHUP_WORK_NAME)
    }
}

class DailyNewspaperWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val result = DailyNewspaperService.fetchAndCacheDailyEdition(applicationContext)
        if (result.isSuccess) {
            val edition = result.getOrNull()
            if (edition != null && edition.articles.isNotEmpty() && DailyNewspaperScheduler.isNotifyEnabled(applicationContext)) {
                postMorningNotification(edition.articles.size, edition.articles.first().title)
            }
            return Result.success()
        }
        return Result.retry()
    }

    private fun postMorningNotification(articleCount: Int, topHeadline: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val channelId = "evernia_daily_newspaper"
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(
                    channelId,
                    "Daily Newspaper",
                    NotificationManager.IMPORTANCE_DEFAULT,
                ).apply {
                    description = "Morning news digest updates"
                }
            )
        }

        val openIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            applicationContext,
            400,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Today's Newspaper is Ready ($articleCount stories)")
            .setContentText(topHeadline)
            .setStyle(NotificationCompat.BigTextStyle().bigText(topHeadline))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(4001, notification)
        }
    }
}

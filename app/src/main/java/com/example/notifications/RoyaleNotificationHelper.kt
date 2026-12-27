package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.MainActivity
import com.example.R
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.random.Random

object RoyaleNotificationHelper {
    private const val TAG = "RoyaleNotifications"
    const val CHANNEL_REMINDERS = "dg_royale_ai_reminders"
    const val CHANNEL_LIVE_ALERTS = "dg_royale_live_alerts"

    const val EXTRA_ROOM_CODE = "extra_room_code"
    const val EXTRA_TARGET_TAB = "extra_target_tab"

    const val DAILY_CAP = 5
    private const val QUIET_START_HOUR = 22 // 10 PM
    private const val QUIET_END_HOUR = 8    // 8 AM

    private const val PREFS_NAME = "dg_notif_quota"
    private const val KEY_TODAY_DATE = "today_date"
    private const val KEY_TODAY_COUNT = "today_count"
    private const val KEY_LAST_RANK_DROP_SIG = "last_rank_drop_sig"
    private const val KEY_LAST_SENT_PREFIX = "friend_playing_"
    private const val FRIEND_PLAYING_COOLDOWN_MS = 30L * 60L * 1000L

    private const val PERIODIC_WORK_NAME = "dg_royale_smart_reminders"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val reminders = NotificationChannel(
            CHANNEL_REMINDERS,
            "Daily AI Play Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Fresh AI-crafted game invites and artwork up to 4-5 times daily."
        }

        val liveAlerts = NotificationChannel(
            CHANNEL_LIVE_ALERTS,
            "Rank & Friend Live Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Instant alerts when a friend invites you, starts playing, or passes your leaderboard rank."
        }

        mgr.createNotificationChannel(reminders)
        mgr.createNotificationChannel(liveAlerts)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun isQuietHours(): Boolean {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return hour >= QUIET_START_HOUR || hour < QUIET_END_HOUR
    }

    private fun todayKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun getTodaySentCount(context: Context): Int {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val storedDate = prefs.getString(KEY_TODAY_DATE, "")
        return if (storedDate == todayKey()) prefs.getInt(KEY_TODAY_COUNT, 0) else 0
    }

    fun canSendScheduledReminder(context: Context): Boolean {
        return !isQuietHours() && getTodaySentCount(context) < DAILY_CAP
    }

    fun incrementTodaySentCount(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val today = todayKey()
        val current = if (prefs.getString(KEY_TODAY_DATE, "") == today) {
            prefs.getInt(KEY_TODAY_COUNT, 0)
        } else {
            0
        }
        prefs.edit()
            .putString(KEY_TODAY_DATE, today)
            .putInt(KEY_TODAY_COUNT, current + 1)
            .apply()
    }

    fun shouldNotifyRankDrop(context: Context, newRank: Int, overtakerUid: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val sig = "$newRank:$overtakerUid"
        val prev = prefs.getString(KEY_LAST_RANK_DROP_SIG, null)
        if (prev == sig) return false
        prefs.edit().putString(KEY_LAST_RANK_DROP_SIG, sig).apply()
        return true
    }

    fun shouldNotifyFriendPlaying(context: Context, friendUid: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val last = prefs.getLong("$KEY_LAST_SENT_PREFIX$friendUid", 0L)
        if (now - last < FRIEND_PLAYING_COOLDOWN_MS) return false
        prefs.edit().putLong("$KEY_LAST_SENT_PREFIX$friendUid", now).apply()
        return true
    }

    fun scheduleSmartReminders(context: Context) {
        try {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            // Every 4h45m yields ~4-5 polite check-ins per day (quiet hours enforced inside worker)
            val request = PeriodicWorkRequestBuilder<SmartReminderWorker>(285, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setInitialDelay(45, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
            Log.d(TAG, "Smart AI reminder worker scheduled (max $DAILY_CAP/day).")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to schedule SmartReminderWorker", e)
        }
    }

    fun cancelSmartReminders(context: Context) {
        try {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(PERIODIC_WORK_NAME)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to cancel SmartReminderWorker", e)
        }
    }

    fun showRichNotification(
        context: Context,
        channelId: String,
        title: String,
        body: String,
        imageBitmap: Bitmap? = null,
        roomCode: String? = null,
        targetTab: String? = null,
        notificationId: Int = Random.nextInt(1000, 999999)
    ): Boolean {
        ensureChannels(context)
        if (!hasNotificationPermission(context)) {
            Log.d(TAG, "POST_NOTIFICATIONS permission not granted; skipping system notification.")
            return false
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!roomCode.isNullOrBlank()) putExtra(EXTRA_ROOM_CODE, roomCode)
            if (!targetTab.isNullOrBlank()) putExtra(EXTRA_TARGET_TAB, targetTab)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.dg_vip_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setPriority(
                if (channelId == CHANNEL_LIVE_ALERTS) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )

        if (imageBitmap != null) {
            builder.setLargeIcon(imageBitmap)
                .setStyle(
                    NotificationCompat.BigPictureStyle()
                        .bigPicture(imageBitmap)
                        .bigLargeIcon(null as Bitmap?)
                        .setSummaryText(body)
                )
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(body))
        }

        return try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission missing at notify time", e)
            false
        }
    }
}

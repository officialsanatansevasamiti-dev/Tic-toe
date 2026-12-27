package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.PreferencesStore
import kotlinx.coroutines.flow.first

private const val TAG = "SmartReminderWorker"

class SmartReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val prefsStore = PreferencesStore(ctx)
        if (!prefsStore.smartAlertsEnabledFlow.first()) {
            Log.d(TAG, "Smart alerts disabled by user; skipping.")
            return Result.success()
        }
        if (!RoyaleNotificationHelper.hasNotificationPermission(ctx)) {
            return Result.success()
        }
        if (!RoyaleNotificationHelper.canSendScheduledReminder(ctx)) {
            Log.d(TAG, "Quiet hours or daily cap (${RoyaleNotificationHelper.DAILY_CAP}) reached; skipping.")
            return Result.success()
        }

        val lastRank = prefsStore.lastKnownRankFlow.first()
        val extra = if (lastRank > 0) "Player's last rank on Rewards Leaderboard: #$lastRank." else ""

        val service = AiNotificationService()
        val result = service.generateUniqueAlert(
            context = ctx,
            kind = AiAlertKind.DAILY_REMINDER,
            username = prefsStore.lastUsernameFlow.first().ifBlank { "Champion" },
            extraContext = extra,
            generateImage = true
        )

        return result.fold(
            onSuccess = { bundle ->
                val posted = RoyaleNotificationHelper.showRichNotification(
                    context = ctx,
                    channelId = RoyaleNotificationHelper.CHANNEL_REMINDERS,
                    title = bundle.content.title,
                    body = bundle.content.body,
                    imageBitmap = bundle.bitmap,
                    targetTab = "HOME"
                )
                if (posted) {
                    RoyaleNotificationHelper.incrementTodaySentCount(ctx)
                }
                if (bundle.imageError != null) {
                    Log.w(TAG, "Background alert posted without image: ${bundle.imageError}")
                }
                Result.success()
            },
            onFailure = { err ->
                Log.w(TAG, "SmartReminderWorker AI text failed: ${err.message}")
                Result.retry()
            }
        )
    }
}

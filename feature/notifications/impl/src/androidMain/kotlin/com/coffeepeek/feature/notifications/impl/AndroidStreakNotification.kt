package com.coffeepeek.feature.notifications.impl

import android.app.PendingIntent
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** Uses the operating system's standard expanded/collapsed template and chronometer. */
object AndroidStreakNotification {
    private const val tag = "coffeepeek_check_in_streak"
    private const val id = 1

    fun cancel(context: Context) = NotificationManagerCompat.from(context).cancel(tag, id)

    // POST_NOTIFICATIONS is checked below; lint does not follow the SDK-guarded check.
    @SuppressLint("MissingPermission")
    fun show(context: Context, channel: String, smallIcon: Int, notice: StreakPushNotice, action: PendingIntent, now: Long) {
        if (notice.stage == StreakPushStage.Cancel) { cancel(context); return }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val remaining = notice.deadlineSeconds * 1_000 - now
        if (remaining <= 0) { cancel(context); return }
        val notification = builder(context, channel, smallIcon, notice, action)
            .setTimeoutAfter(remaining)
        if (notice.stage != StreakPushStage.Morning) notification.setWhen(notice.deadlineSeconds * 1_000)
            .setShowWhen(true).setUsesChronometer(true).setChronometerCountDown(true)
        try { NotificationManagerCompat.from(context).notify(tag, id, notification.build()) }
        catch (_: SecurityException) { }
    }

    private fun builder(context: Context, channel: String, smallIcon: Int, notice: StreakPushNotice, action: PendingIntent) =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(smallIcon)
            .setContentTitle(notice.title)
            .setContentText(notice.body)
            .setLargeIcon(BitmapFactory.decodeResource(context.resources, mascot(notice.stage)))
            .setContentIntent(action)
            .addAction(smallIcon, context.getString(R.string.notifications_streak_check_in), action)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)

    private fun mascot(stage: StreakPushStage) = when (stage) {
        StreakPushStage.Morning -> R.drawable.notifications_streak_morning
        StreakPushStage.Evening -> R.drawable.notifications_streak_evening
        StreakPushStage.LastHour -> R.drawable.notifications_streak_hour
        StreakPushStage.LastMinutes -> R.drawable.notifications_streak_minutes
        StreakPushStage.Cancel -> R.drawable.notifications_streak_morning
    }
}

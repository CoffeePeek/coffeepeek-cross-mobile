package com.coffeepeek.admin.notifications

import android.app.PendingIntent
import android.content.Context
import com.coffeepeek.R
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.notifications.impl.AndroidStreakNotification
import com.coffeepeek.feature.notifications.impl.StreakPushNotice
import com.coffeepeek.feature.notifications.impl.StreakPushStage
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.context.GlobalContext
import java.time.LocalDate

/** FCM data delivery can start a fresh Android process. Resolve the persisted session, not a UI-owned flag. */
internal object AndroidStreakPush {
    private const val PREFS = "check_in_streak_delivery"
    private val lock = Any()

    fun receive(context: Context, data: Map<String, String>) {
        val notice = StreakPushNotice.parse(data) ?: return
        if (!owns(notice.userId)) return
        synchronized(lock) {
            val known = NativePushBridge.state.value
            if (!known.accountKnown || known.userId == notice.userId) present(context, notice, data)
        }
    }

    private fun present(context: Context, notice: StreakPushNotice, data: Map<String, String>) {
        val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val key = "${notice.userId}:${notice.day}"
        val shown = preferences.getString("shown", null)
        if (notice.stage == StreakPushStage.Cancel) {
            if (shown == key) { AndroidStreakNotification.cancel(context); preferences.edit().remove("shown").apply() }
            return
        }
        if (!AndroidPush.permitted() || notice.day != LocalDate.now().toString() || completed(context, notice)) return
        if (shown == key && preferences.getInt("stage", 0) > notice.stage.wire) return
        val intent = notificationLaunchIntent(context, data).putExtra("type", StreakPushNotice.TYPE)
        val action = PendingIntent.getActivity(context, 1, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        AndroidStreakNotification.show(context, AndroidPush.CHANNEL, R.drawable.ic_stat_coffee_bean, notice, action, System.currentTimeMillis())
        preferences.edit().putString("shown", key).putInt("stage", notice.stage.wire).apply()
    }

    private fun owns(userId: String): Boolean = try {
        runBlocking {
            withTimeoutOrNull(2_000) {
                val sessions = GlobalContext.get().get<SessionReader>()
                val session = sessions.getSession()
                sessions.isActiveSession(session) && session?.userId == userId
            } ?: false
        }
    } catch (cancelled: CancellationException) { throw cancelled }
    catch (_: Exception) { false }

    fun complete(context: Context, userId: String) = synchronized(lock) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("completed", "$userId:${LocalDate.now()}").remove("shown").apply()
        AndroidStreakNotification.cancel(context)
    }

    fun cancel(context: Context) = synchronized(lock) { AndroidStreakNotification.cancel(context) }

    private fun completed(context: Context, notice: StreakPushNotice): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("completed", null) == "${notice.userId}:${notice.day}"
}

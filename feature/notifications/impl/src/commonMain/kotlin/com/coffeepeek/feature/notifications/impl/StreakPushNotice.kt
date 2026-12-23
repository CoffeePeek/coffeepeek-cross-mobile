package com.coffeepeek.feature.notifications.impl

enum class StreakPushStage(val wire: Int) { Morning(1), Evening(2), LastHour(3), LastMinutes(4), Cancel(5) }

data class StreakPushNotice(
    val userId: String, val day: String, val days: Int, val deadlineSeconds: Long,
    val stage: StreakPushStage, val title: String, val body: String,
) {
    companion object {
        const val TYPE = "check_in_streak"

        fun parse(data: Map<String, String>): StreakPushNotice? {
            if (data["type"] != TYPE) return null
            val userId = data["userId"]?.takeIf { it.isNotBlank() } ?: return null
            val day = data["day"]?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) } ?: return null
            val days = data["days"]?.toIntOrNull()?.takeIf { it >= 0 } ?: return null
            val deadline = data["deadline"]?.toLongOrNull()?.takeIf { it > 0 && it <= Long.MAX_VALUE / 1_000 } ?: return null
            val stage = StreakPushStage.entries.firstOrNull { it.wire == data["stage"]?.toIntOrNull() } ?: return null
            if (stage != StreakPushStage.Cancel && days == 0) return null
            val title = data["title"].orEmpty()
            val body = data["body"].orEmpty()
            return StreakPushNotice(userId, day, days, deadline, stage, title, body)
        }
    }
}

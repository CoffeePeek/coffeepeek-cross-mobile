package com.coffeepeek.admin.notifications

import com.coffeepeek.feature.notifications.api.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Native application boundary; Firebase types never enter shared feature code. */
object NativePushBridge : PushDevicePlatform {
    private val mutable = MutableStateFlow(PushDeviceState())
    override val state = mutable.asStateFlow()
    private var permission: () -> Unit = {}
    private var settingsPermission: () -> Unit = {}
    private var accountChanged: (String?) -> Unit = {}
    private var streakCompleted: (String) -> Unit = {}
    private var streakDisabled: (String) -> Unit = {}
    fun configure(installationId: String, available: Boolean, permissionGranted: Boolean,
        requestPermission: () -> Unit, changeAccount: (String?) -> Unit,
        requestPermissionFromSettings: () -> Unit = requestPermission) {
        permission = requestPermission
        settingsPermission = requestPermissionFromSettings
        accountChanged = changeAccount
        mutable.update { it.copy(installationId = installationId, available = available, permissionGranted = permissionGranted) }
        if (mutable.value.accountKnown) accountChanged(mutable.value.userId)
    }
    override fun setAccount(userId: String?) {
        mutable.update {
            val streak = it.streak?.let { context ->
                if (it.userId == userId) context else context.copy(activityToken = null, activityDate = null)
            }
            it.copy(userId = userId, token = null, accountKnown = true, streak = streak)
        }
        accountChanged(userId)
    }
    fun configureStreak(platform: String, timeZone: String, language: String, complete: (String) -> Unit, disable: (String) -> Unit) {
        streakCompleted = complete
        streakDisabled = disable
        mutable.update { it.copy(streak = StreakDeviceContext(platform, timeZone, streakLanguage(language))) }
    }
    fun updateStreakEnvironment(timeZone: String, language: String) {
        mutable.update { it.copy(streak = it.streak?.copy(timeZone = timeZone, language = streakLanguage(language))) }
    }
    fun updateStreakStartToken(token: String?) {
        mutable.update { it.copy(streak = it.streak?.copy(pushToStartToken = token)) }
    }
    fun updateStreakActivity(userId: String, token: String?, day: String?) {
        mutable.update { if (it.userId == userId) it.copy(streak = it.streak?.copy(activityToken = token, activityDate = day)) else it }
    }
    override fun streakCompleted(userId: String) { if (accepts(userId)) streakCompleted.invoke(userId) }
    override fun streakDisabled(userId: String) { if (accepts(userId)) streakDisabled.invoke(userId) }
    override fun requestPermission() = permission()
    override fun requestPermissionFromSettings() = settingsPermission()
    fun updatePermission(granted: Boolean) { mutable.update { it.copy(permissionGranted = granted) } }
    fun updateToken(userId: String, token: String) {
        mutable.update { if (it.userId == userId) it.copy(token = token) else it }
    }
    fun accepts(userId: String?): Boolean = userId != null && mutable.value.userId == userId
    /** A tapped system notification; its target opens once the root and the account are ready. */
    fun notificationOpened(notificationId: String?, userId: String?) =
        NotificationOpens.submit(mapOf("notificationId" to notificationId, "userId" to userId))
    fun notificationReceived(userId: String?) {
        mutable.update { if (userId != null && it.userId == userId) it.copy(notificationRevision = it.notificationRevision + 1) else it }
    }
}

/** Server copy and the Live Activity bundle are keyed by bare language codes: "ru-RU" -> "ru". */
internal fun streakLanguage(tag: String): String =
    tag.substringBefore('-').substringBefore('_').lowercase().ifBlank { "en" }

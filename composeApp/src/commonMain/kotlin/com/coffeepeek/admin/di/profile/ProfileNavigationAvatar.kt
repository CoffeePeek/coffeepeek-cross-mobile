package com.coffeepeek.admin.di.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import com.coffeepeek.admin.ui.component.FloatingNavAvatar
import com.coffeepeek.feature.profile.api.ProfileAccountPort
import org.koin.compose.koinInject

/** Projects the feature's existing account cache into the root profile tab. */
@Composable
internal fun rememberProfileNavigationAvatar(enabled: Boolean): FloatingNavAvatar? {
    if (!enabled) return null
    val accounts = koinInject<ProfileAccountPort>()
    val account by remember(accounts) { accounts.observeActiveAccount() }.collectAsState(accounts.activeAccount())
    val scope by remember(accounts) { accounts.observeCacheScope() }.collectAsState(accounts.cacheScope())
    if (account == null) return null
    return key(account, scope) {
        val profile by remember(accounts) { accounts.observeOwnProfile() }.collectAsState(accounts.cachedOwnProfile())
        LaunchedEffect(accounts, account, scope) {
            if (accounts.activeAccount() == account && accounts.cacheScope() == scope && accounts.cachedOwnProfile() == null) {
                accounts.loadOwnProfile(forceRefresh = false)
            }
        }
        profile?.takeIf { accounts.activeAccount() == account && accounts.cacheScope() == scope }
            ?.let { FloatingNavAvatar(it.userName, it.avatarUrl) }
    }
}

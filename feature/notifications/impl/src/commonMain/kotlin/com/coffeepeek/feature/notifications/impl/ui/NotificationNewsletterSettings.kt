package com.coffeepeek.feature.notifications.impl.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import com.coffeepeek.core.designsystem.component.CoffeePeekButton
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.component.CoffeePeekSettingsRow
import com.coffeepeek.core.designsystem.component.CoffeePeekSwipeDismissModalBottomSheet
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekTextButton
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.feature.notifications.api.NotificationInboxState
import com.coffeepeek.feature.notifications.api.NotificationNewsletterStatus
import com.coffeepeek.feature.notifications.api.NotificationSettingsError
import com.coffeepeek.feature.notifications.impl.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun NotificationNewsletterSettings(
    state: NotificationInboxState, onChange: (Boolean, String) -> Unit, onRetry: () -> Unit,
) {
    var showSheet by remember(state.generation, state.accountId) { mutableStateOf(false) }
    val statusText = when (state.newsletterStatus) {
        NotificationNewsletterStatus.PendingEmailVerification -> Res.string.notifications_newsletter_status_verify
        NotificationNewsletterStatus.Subscribed -> Res.string.notifications_newsletter_status_subscribed
        NotificationNewsletterStatus.PendingConfirmation, NotificationNewsletterStatus.Unsubscribed ->
            Res.string.notifications_newsletter_status_off
        null -> if (state.newsletterError != null) Res.string.notifications_newsletter_status_unavailable
            else Res.string.notifications_loading
    }
    CoffeePeekSettingsRow(CoffeePeekIcons.Email, stringResource(Res.string.notifications_newsletter_title),
        onClick = { showSheet = true }, trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing1)) {
                Text(stringResource(statusText), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.widthIn(max = 112.dp))
                CoffeePeekIcon(CoffeePeekIcons.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(CoffeePeekDimens.settingsIconSize))
            }
        })
    if (!showSheet) return
    val close = stringResource(Res.string.notifications_newsletter_close)
    CoffeePeekSwipeDismissModalBottomSheet(onDismissRequest = { showSheet = false }, dismissDescription = close,
        maxSheetHeightFraction = 0.9f) {
        NewsletterSheetContent(state, onChange, onRetry, close) { showSheet = false }
    }
}

@Composable
private fun NewsletterSheetContent(
    state: NotificationInboxState, onChange: (Boolean, String) -> Unit, onRetry: () -> Unit,
    closeDescription: String, onClose: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(
        horizontal = CoffeePeekDimens.settingsPagePadding, vertical = CoffeePeekDimens.spacing4),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.notifications_newsletter_title), style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f))
            IconButton(onClick = onClose) { CoffeePeekIcon(CoffeePeekIcons.Close, closeDescription) }
        }
        Text(stringResource(Res.string.notifications_newsletter_summary), style = MaterialTheme.typography.bodyMedium)
        NewsletterSheetActions(state, onChange, onRetry)
    }
}

@Composable
private fun NewsletterSheetActions(
    state: NotificationInboxState, onChange: (Boolean, String) -> Unit, onRetry: () -> Unit,
) {
    val status = state.newsletterStatus
    val copy = when (status) {
        NotificationNewsletterStatus.PendingConfirmation -> Res.string.notifications_newsletter_pending
        NotificationNewsletterStatus.PendingEmailVerification -> Res.string.notifications_newsletter_verify_address
        NotificationNewsletterStatus.Subscribed -> Res.string.notifications_newsletter_subscribed
        NotificationNewsletterStatus.Unsubscribed -> Res.string.notifications_newsletter_unsubscribed
        null -> if (state.newsletterError == null) Res.string.notifications_loading else null
    }
    if (copy != null) Text(stringResource(copy), style = MaterialTheme.typography.bodySmall)
    val revision = state.newsletterRevision
    if (revision != null && (status == NotificationNewsletterStatus.PendingConfirmation || status == NotificationNewsletterStatus.Unsubscribed)) {
        CoffeePeekButton(stringResource(Res.string.notifications_newsletter_confirm), onClick = { onChange(true, revision) },
            enabled = !state.newsletterBusy, useGlass = false)
    }
    if (revision != null && status != null && status != NotificationNewsletterStatus.Unsubscribed) {
        CoffeePeekTextButton(onClick = { onChange(false, revision) }, enabled = !state.newsletterBusy) {
            Text(stringResource(if (status == NotificationNewsletterStatus.Subscribed)
                Res.string.notifications_newsletter_disable else Res.string.notifications_newsletter_decline))
        }
    }
    if (status == NotificationNewsletterStatus.PendingEmailVerification) {
        CoffeePeekTextButton(onClick = onRetry, enabled = !state.newsletterBusy) {
            Text(stringResource(Res.string.notifications_newsletter_refresh))
        }
    }
    if (state.newsletterBusy && status != null)
        Text(stringResource(Res.string.notifications_saving), style = MaterialTheme.typography.bodySmall)
    if (state.newsletterError != null) {
        val loadFailed = state.newsletterError == NotificationSettingsError.LoadFailed
        Text(stringResource(if (loadFailed) Res.string.notifications_newsletter_load_failed
            else Res.string.notifications_newsletter_save_failed), color = MaterialTheme.colorScheme.error)
        if (loadFailed) CoffeePeekTextButton(onClick = onRetry) {
            Text(stringResource(Res.string.notifications_retry_settings))
        }
    }
}

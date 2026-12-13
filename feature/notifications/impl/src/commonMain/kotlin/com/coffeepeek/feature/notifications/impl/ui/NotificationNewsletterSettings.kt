package com.coffeepeek.feature.notifications.impl.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
    Column(Modifier.padding(horizontal = CoffeePeekDimens.settingsRowPaddingH, vertical = CoffeePeekDimens.spacing2)) {
        Text(stringResource(Res.string.notifications_newsletter_title), style = MaterialTheme.typography.titleSmall)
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
            CoffeePeekTextButton(onClick = { onChange(true, revision) }, enabled = !state.newsletterBusy) {
                Text(stringResource(Res.string.notifications_newsletter_confirm))
            }
        }
        if (revision != null && status != null && status != NotificationNewsletterStatus.Unsubscribed) {
            CoffeePeekTextButton(onClick = { onChange(false, revision) }, enabled = !state.newsletterBusy) {
                Text(stringResource(if (status == NotificationNewsletterStatus.Subscribed)
                    Res.string.notifications_newsletter_disable else Res.string.notifications_newsletter_decline))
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
}

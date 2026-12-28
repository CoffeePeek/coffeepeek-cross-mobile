package com.coffeepeek.feature.loyalty.impl.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coffeepeek.core.designsystem.component.CoffeePeekButton
import com.coffeepeek.core.designsystem.component.CoffeePeekSettingsRow
import com.coffeepeek.core.designsystem.component.CoffeePeekSettingsSection
import com.coffeepeek.core.designsystem.component.CoffeePeekTextButton
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.loyalty.domain.LoyaltyInvitation
import com.coffeepeek.feature.loyalty.domain.LoyaltyProblem
import com.coffeepeek.feature.loyalty.domain.LoyaltyWorkRole
import com.coffeepeek.feature.loyalty.domain.LoyaltyWorkShop
import com.coffeepeek.feature.loyalty.impl.resources.*
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyWorkAction
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyWorkState

/** Settings: a barista has no business tab, so invitations and the QR live here. Hidden from everyone else. */
@Composable
fun LoyaltyWorkEntry(model: LoyaltyWorkViewModel, qr: @Composable (onClose: () -> Unit) -> Unit) =
    LoyaltyWorkAccess(model, qr) { state, showQr -> LoyaltyWorkSection(state, model::onAction, showQr) }

/** Business tab: the owner's button above the cafés. */
@Composable
fun LoyaltyOwnerQrEntry(model: LoyaltyWorkViewModel, qr: @Composable (onClose: () -> Unit) -> Unit) =
    LoyaltyWorkAccess(model, qr) { state, showQr ->
        if (state.shops.isNotEmpty()) CoffeePeekButton(stringResource(Res.string.loyalty_show_qr), showQr)
    }

@Composable
private fun LoyaltyWorkAccess(
    model: LoyaltyWorkViewModel, qr: @Composable (onClose: () -> Unit) -> Unit,
    content: @Composable (LoyaltyWorkState, showQr: () -> Unit) -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    var opened by rememberSaveable { mutableStateOf(false) }
    LifecycleResumeEffect(model) {
        model.onAction(LoyaltyWorkAction.Refresh)
        onPauseOrDispose {}
    }
    content(state) { opened = true }
    if (opened) qr { opened = false }
}

@Composable
internal fun LoyaltyWorkSection(state: LoyaltyWorkState, onAction: (LoyaltyWorkAction) -> Unit, showQr: () -> Unit) {
    if (!state.worksAsBarista && state.invitations.isEmpty() && state.problem == null) return
    Column {
        CoffeePeekSettingsSection(stringResource(Res.string.loyalty_work)) {
            Column {
                state.invitations.forEach { LoyaltyInvitationRow(it, state.answeringId == null, onAction) }
                state.problem?.let { LoyaltyWorkProblem(it) }
                if (state.worksAsBarista) CoffeePeekSettingsRow(CoffeePeekIcons.CoffeeBean, stringResource(Res.string.loyalty_show_qr),
                    stringResource(Res.string.loyalty_show_qr_hint), onClick = showQr)
            }
        }
        Spacer(Modifier.height(CoffeePeekDimens.settingsSectionSpacing))
    }
}

@Composable
private fun LoyaltyInvitationRow(invitation: LoyaltyInvitation, enabled: Boolean, onAction: (LoyaltyWorkAction) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(CoffeePeekDimens.spacing4), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        Text(stringResource(Res.string.loyalty_invitation, invitation.shopName), style = MaterialTheme.typography.bodyLarge)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
            CoffeePeekButton(stringResource(Res.string.loyalty_accept), { onAction(LoyaltyWorkAction.Answer(invitation.id, true)) },
                Modifier.weight(1f), enabled)
            CoffeePeekTextButton({ onAction(LoyaltyWorkAction.Answer(invitation.id, false)) }, enabled = enabled) {
                Text(stringResource(Res.string.loyalty_decline))
            }
        }
    }
}

@Composable
private fun LoyaltyWorkProblem(problem: LoyaltyProblem) = Text(problem.text().value(),
    Modifier.padding(CoffeePeekDimens.spacing4).semantics { liveRegion = LiveRegionMode.Polite },
    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)

@PreviewLightDark
@Composable
private fun LoyaltyWorkSectionPreview() = CoffeePeekTheme {
    Surface {
        Column {
            LoyaltyWorkSection(LoyaltyWorkState(invitations = listOf(LoyaltyInvitation("i", "Why Knot?", previewNow))), {}, {})
            LoyaltyWorkSection(LoyaltyWorkState(shops = listOf(LoyaltyWorkShop("a", "Marks", LoyaltyWorkRole.Barista)),
                problem = LoyaltyProblem.InvitationUnavailable), {}, {})
        }
    }
}

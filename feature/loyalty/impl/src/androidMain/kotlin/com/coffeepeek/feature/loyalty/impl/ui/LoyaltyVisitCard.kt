package com.coffeepeek.feature.loyalty.impl.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coffeepeek.core.designsystem.component.CoffeePeekButton
import com.coffeepeek.core.designsystem.component.CoffeePeekContentCard
import com.coffeepeek.core.designsystem.component.CoffeePeekLoader
import com.coffeepeek.core.designsystem.component.CoffeePeekSelectField
import com.coffeepeek.core.designsystem.component.CoffeePeekSelectOption
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.loyalty.domain.LoyaltyBenefitKind
import com.coffeepeek.feature.loyalty.domain.LoyaltyProblem
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitOffer
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitStatus
import com.coffeepeek.feature.loyalty.impl.resources.*
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyVisitAction
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyVisitEvent
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyVisitState
import kotlin.time.Instant

/** Reads one QR and reports its text. The Sandbox replaces the camera with ready answers. */
typealias LoyaltyScanner = @Composable (onRead: (String) -> Unit, onClose: () -> Unit) -> Unit

/** The loyalty part of a café check-in; renders nothing when the café has no program. */
@Composable
fun LoyaltyVisitEntry(
    model: LoyaltyVisitViewModel, scanner: LoyaltyScanner, openLink: (String) -> Unit, onDrink: (String) -> Unit,
) {
    val state by model.state.collectAsStateWithLifecycle()
    val open by rememberUpdatedState(openLink)
    val drink by rememberUpdatedState(onDrink)
    var scanning by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(model) {
        model.events.collect { event ->
            when (event) {
                is LoyaltyVisitEvent.OpenLink -> open(event.link)
                is LoyaltyVisitEvent.DrinkConfirmed -> drink(event.slug)
            }
        }
    }
    LoyaltyVisitCard(state, model::serverNow, model::onAction) { scanning = true }
    if (scanning) scanner({ scanning = false; model.onAction(LoyaltyVisitAction.Scanned(it)) }, { scanning = false })
}

@Composable
internal fun LoyaltyVisitCard(state: LoyaltyVisitState, now: () -> Instant, onAction: (LoyaltyVisitAction) -> Unit, onScan: () -> Unit) {
    if (!state.visible) return
    val receipt = state.receipt
    if (receipt != null) {
        LoyaltyReceiptCard(receipt, now)
        return
    }
    CoffeePeekContentCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
            if (state.checking) LoyaltyChecking()
            else {
                state.offer?.let { LoyaltyOfferContent(it, state, now, onAction, onScan) }
                LoyaltyProblemContent(state, onAction, onScan)
            }
        }
    }
}

@Composable
private fun LoyaltyChecking() = Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
    CoffeePeekLoader()
    Text(stringResource(Res.string.loyalty_checking), style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun LoyaltyOfferContent(
    offer: LoyaltyVisitOffer, state: LoyaltyVisitState, now: () -> Instant,
    onAction: (LoyaltyVisitAction) -> Unit, onScan: () -> Unit,
) {
    Text(offer.title().value(), style = MaterialTheme.typography.titleLarge)
    LoyaltyProgressRow(offer.progress)
    val explanation = offer.explanation(now())
    if (explanation == null) {
        LoyaltyDrinkField(offer, state, onAction)
        if (!state.undecided) CoffeePeekButton(offer.claim().value(), { onAction(LoyaltyVisitAction.Confirm) }, enabled = state.canConfirm)
    } else {
        Text(explanation.value(), style = MaterialTheme.typography.bodyMedium)
        state.scanText()?.let { CoffeePeekButton(it.value(), onScan) }
    }
}

@Composable
private fun LoyaltyDrinkField(offer: LoyaltyVisitOffer, state: LoyaltyVisitState, onAction: (LoyaltyVisitAction) -> Unit) {
    val options = offer.drinks.map { drink ->
        CoffeePeekSelectOption(drink.id, drink.label(), drink.id == state.selectedDrinkId) {
            onAction(LoyaltyVisitAction.ChooseDrink(drink.id))
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing1)) {
        Text(stringResource(Res.string.loyalty_drink), style = MaterialTheme.typography.labelLarge)
        CoffeePeekSelectField(state.selectedDrink?.label() ?: stringResource(Res.string.loyalty_drink_choose), options,
            stringResource(Res.string.loyalty_drink), Modifier.fillMaxWidth(), enabled = state.canChooseDrink && options.size > 1,
            isPlaceholder = state.selectedDrink == null)
    }
}

@Composable
private fun LoyaltyProblemContent(state: LoyaltyVisitState, onAction: (LoyaltyVisitAction) -> Unit, onScan: () -> Unit) {
    val problem = state.problemText() ?: return
    Text(problem.value(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    val explained = state.offer != null && state.offer.status != LoyaltyVisitStatus.Ready
    if (state.canRetry) CoffeePeekButton(stringResource(Res.string.loyalty_retry), { onAction(LoyaltyVisitAction.Retry) }, enabled = !state.confirming)
    else if (!explained) state.scanText()?.let { CoffeePeekButton(it.value(), onScan) }
}

@PreviewLightDark
@Composable
private fun LoyaltyVisitCardPreview() = CoffeePeekTheme {
    val stamp = previewOffer(LoyaltyVisitStatus.Ready, 3)
    val states = listOf(
        LoyaltyVisitState(checking = true),
        LoyaltyVisitState(offer = stamp, selectedDrinkId = "latte"),
        LoyaltyVisitState(offer = previewOffer(LoyaltyVisitStatus.Ready, 6), selectedDrinkId = "latte"),
        LoyaltyVisitState(offer = previewOffer(LoyaltyVisitStatus.ScanRequired, 0, LoyaltyBenefitKind.PermanentDiscount)),
        LoyaltyVisitState(offer = previewOffer(LoyaltyVisitStatus.LimitActive, 4)),
        LoyaltyVisitState(offer = stamp, selectedDrinkId = "latte", undecided = true, problem = LoyaltyProblem.NoConnection),
    )
    Column(verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        states.forEach { LoyaltyVisitCard(it, { previewNow }, {}, {}) }
    }
}

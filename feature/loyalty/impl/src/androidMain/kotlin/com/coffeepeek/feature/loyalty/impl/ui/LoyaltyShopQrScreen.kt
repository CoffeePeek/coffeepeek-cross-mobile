package com.coffeepeek.feature.loyalty.impl.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coffeepeek.core.designsystem.component.CoffeePeekContentCard
import com.coffeepeek.core.designsystem.component.CoffeePeekFullScreenDialog
import com.coffeepeek.core.designsystem.component.CoffeePeekScaffold
import com.coffeepeek.core.designsystem.component.CoffeePeekSelectField
import com.coffeepeek.core.designsystem.component.CoffeePeekSelectOption
import com.coffeepeek.core.designsystem.component.CoffeePeekTopBar
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.loyalty.domain.LoyaltyBenefitKind
import com.coffeepeek.feature.loyalty.domain.LoyaltyProblem
import com.coffeepeek.feature.loyalty.domain.LoyaltyProgress
import com.coffeepeek.feature.loyalty.domain.LoyaltyShownVisit
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitResult
import com.coffeepeek.feature.loyalty.domain.LoyaltyWorkRole
import com.coffeepeek.feature.loyalty.domain.LoyaltyWorkShop
import com.coffeepeek.feature.loyalty.impl.resources.*
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyShopQrAction
import com.coffeepeek.feature.loyalty.impl.ui.model.LoyaltyShopQrState

/** The barista holds this up to a guest. Codes are requested only while it is on screen. */
@Composable
fun LoyaltyShopQrScreen(model: LoyaltyShopQrViewModel, onClose: () -> Unit) {
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleStartEffect(model) {
        model.onAction(LoyaltyShopQrAction.Shown)
        onStopOrDispose { model.onAction(LoyaltyShopQrAction.Hidden) }
    }
    CoffeePeekFullScreenDialog(onClose) {
        KeepScreenOn()
        LoyaltyShopQrContent(state, onClose) { model.onAction(LoyaltyShopQrAction.Choose(it)) }
    }
}

@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
private fun LoyaltyShopQrContent(state: LoyaltyShopQrState, onClose: () -> Unit, onChoose: (String) -> Unit) {
    CoffeePeekScaffold(Modifier.fillMaxSize(), topBar = {
        CoffeePeekTopBar(state.selectedShop?.name.orEmpty(), stringResource(Res.string.loyalty_close), onBack = onClose, titleMaxLines = 2)
    }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(CoffeePeekDimens.spacing4),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing4)) {
            if (state.shops.size > 1) LoyaltyShopField(state, onChoose)
            LoyaltyQrImage(state.url, stringResource(Res.string.loyalty_qr_description, state.selectedShop?.name.orEmpty()), state.loading)
            LoyaltyQrStatus(state)
            state.visits.forEachIndexed { index, visit -> LoyaltyShownVisitCard(visit, latest = index == 0) }
        }
    }
}

@Composable
private fun LoyaltyShopField(state: LoyaltyShopQrState, onChoose: (String) -> Unit) = CoffeePeekSelectField(
    state.selectedShop?.name.orEmpty(),
    state.shops.map { shop -> CoffeePeekSelectOption(shop.shopId, shop.name, shop.shopId == state.selectedShopId) { onChoose(shop.shopId) } },
    stringResource(Res.string.loyalty_shop), Modifier.fillMaxWidth(),
)

@Composable
private fun LoyaltyQrStatus(state: LoyaltyShopQrState) {
    Text(state.statusText().value(), Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyMedium,
        color = if (state.problem != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun LoyaltyShownVisitCard(visit: LoyaltyShownVisit, latest: Boolean) = CoffeePeekContentCard(Modifier.fillMaxWidth()) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { if (latest) liveRegion = LiveRegionMode.Assertive },
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing1)) {
        Text(baristaResult(visit.result, visit.progress, visit.benefit).value(), color = MaterialTheme.colorScheme.primary,
            style = if (latest) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium)
        Text("${visit.drink.label()} · ${loyaltyClock(visit.createdAt)}", style = MaterialTheme.typography.bodyMedium)
    }
}

@PreviewLightDark
@Composable
private fun LoyaltyShopQrPreview() = CoffeePeekTheme {
    val shops = listOf(LoyaltyWorkShop("a", "Marks", LoyaltyWorkRole.Owner), LoyaltyWorkShop("b", "Why Knot?", LoyaltyWorkRole.Owner))
    val visit = LoyaltyShownVisit("v", LoyaltyVisitResult.Stamp, previewDrinks.first(), LoyaltyProgress(4, 6),
        previewBenefit(LoyaltyBenefitKind.FreeDrink), previewNow)
    Surface {
        LoyaltyShopQrContent(LoyaltyShopQrState(shops, "a", "https://coffeepeek.by/coffee-shops/marks?checkin=1&qr=preview",
            visits = listOf(visit, visit.copy(id = "w", result = LoyaltyVisitResult.Benefit))), {}, {})
    }
}

@PreviewLightDark
@Composable
private fun LoyaltyShopQrOfflinePreview() = CoffeePeekTheme {
    Surface {
        LoyaltyShopQrContent(LoyaltyShopQrState(listOf(LoyaltyWorkShop("a", "Marks", LoyaltyWorkRole.Barista)), "a",
            problem = LoyaltyProblem.NoConnection), {}, {})
    }
}

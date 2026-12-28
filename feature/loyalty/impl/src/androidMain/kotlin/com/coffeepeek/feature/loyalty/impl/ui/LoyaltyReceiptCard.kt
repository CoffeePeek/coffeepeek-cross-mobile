package com.coffeepeek.feature.loyalty.impl.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import com.coffeepeek.core.designsystem.component.CoffeePeekContentCard
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.loyalty.domain.LoyaltyBenefitKind
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitReceipt
import com.coffeepeek.feature.loyalty.domain.LoyaltyVisitResult
import com.coffeepeek.feature.loyalty.impl.resources.*
import kotlinx.coroutines.delay
import kotlin.time.Instant

/** What the guest shows to the barista. The seconds run, so a screenshot is easy to tell apart. */
@Composable
internal fun LoyaltyReceiptCard(receipt: LoyaltyVisitReceipt, now: () -> Instant) {
    val clock by produceState(loyaltyClock(now()), receipt.id) {
        while (true) {
            value = loyaltyClock(now())
            delay(500)
        }
    }
    CoffeePeekContentCard(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
            LoyaltyReceiptResult(receipt)
            Text(clock, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.headlineMedium,
                fontFamily = FontFamily.Monospace, color = MaterialTheme.colorScheme.primary)
            Text(stringResource(Res.string.loyalty_show_barista), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Text(receipt.hint().value(),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun LoyaltyReceiptResult(receipt: LoyaltyVisitReceipt) {
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing1)) {
        Text(receipt.title().value(), style = MaterialTheme.typography.displaySmall,
            textAlign = TextAlign.Center)
        Text(receipt.drink.label(), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (receipt.benefitReady) Text(receipt.benefit.nextText().value(), color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
    if (receipt.result == LoyaltyVisitResult.Stamp) LoyaltyProgressRow(receipt.progress)
}

@PreviewLightDark
@Composable
private fun LoyaltyReceiptCardPreview() = CoffeePeekTheme {
    Column(verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        LoyaltyReceiptCard(previewReceipt(LoyaltyVisitResult.Stamp, 4)) { previewNow }
        LoyaltyReceiptCard(previewReceipt(LoyaltyVisitResult.Stamp, 6)) { previewNow }
        LoyaltyReceiptCard(previewReceipt(LoyaltyVisitResult.Benefit, 0)) { previewNow }
        LoyaltyReceiptCard(previewReceipt(LoyaltyVisitResult.Benefit, 0, LoyaltyBenefitKind.DrinkDiscount)) { previewNow }
    }
}

package com.coffeepeek.feature.loyalty.impl.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.loyalty.domain.LoyaltyProgress
import com.coffeepeek.feature.loyalty.impl.resources.Res
import com.coffeepeek.feature.loyalty.impl.resources.loyalty_progress_description

/** One circle per drink of the round; the last one is the treat. */
@Composable
internal fun LoyaltyProgressRow(progress: LoyaltyProgress, modifier: Modifier = Modifier) {
    val size = progress.roundSize
    if (size == 0) return
    val description = stringResource(Res.string.loyalty_progress_description, progress.stamps, size)
    FlowRow(modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing1),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing1)) {
        repeat(size) { LoyaltyStamp(filled = it < progress.stamps, treat = it == size - 1) }
    }
}

@Composable
private fun LoyaltyStamp(filled: Boolean, treat: Boolean) {
    val colors = MaterialTheme.colorScheme
    val outline = if (treat) colors.primary else colors.outline
    Box(Modifier.size(28.dp).background(if (filled) colors.primary else colors.surface, CircleShape)
        .border(1.dp, if (filled) colors.primary else outline, CircleShape), contentAlignment = Alignment.Center) {
        if (filled || treat) CoffeePeekIcon(if (treat) CoffeePeekIcons.Star else CoffeePeekIcons.Check, contentDescription = null,
            modifier = Modifier.size(16.dp), tint = if (filled) colors.onPrimary else colors.primary)
    }
}

@PreviewLightDark
@Composable
private fun LoyaltyProgressRowPreview() = CoffeePeekTheme {
    Surface {
        Column(Modifier.padding(CoffeePeekDimens.spacing4), verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
            LoyaltyProgressRow(LoyaltyProgress(0, 6))
            LoyaltyProgressRow(LoyaltyProgress(3, 6))
            LoyaltyProgressRow(LoyaltyProgress(6, 6))
            LoyaltyProgressRow(LoyaltyProgress(9, 19))
        }
    }
}

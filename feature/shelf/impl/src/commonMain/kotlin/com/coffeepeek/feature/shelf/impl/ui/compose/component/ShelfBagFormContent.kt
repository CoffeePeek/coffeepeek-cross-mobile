package com.coffeepeek.feature.shelf.impl.ui.compose.component

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.coffeepeek.core.designsystem.component.CoffeePeekTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.coffeepeek.core.designsystem.component.CoffeePeekButton
import com.coffeepeek.core.designsystem.component.CoffeePeekFilterChip
import com.coffeepeek.core.designsystem.component.CoffeePeekTextField
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.shelf.domain.model.PackModerationReason
import com.coffeepeek.feature.shelf.domain.model.ShelfGrind
import com.coffeepeek.feature.shelf.domain.model.ShelfRoastPurpose
import com.coffeepeek.feature.shelf.impl.resources.*
import com.coffeepeek.feature.shelf.impl.ui.compose.model.ShelfAddAction
import com.coffeepeek.feature.shelf.impl.ui.compose.model.ShelfAddState
import com.coffeepeek.feature.shelf.impl.ui.compose.model.ShelfBagForm
import com.coffeepeek.feature.shelf.impl.ui.compose.previewToday
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

private val Weights = listOf(200, 250, 500, 1000)

/** The new bag: its card, optional advice from the scanner and a few optional fields; "Заполню позже" saves the card alone. */
@Composable
internal fun ShelfBagFormContent(
    state: ShelfAddState, onAction: (ShelfAddAction) -> Unit, onRetake: () -> Unit, modifier: Modifier = Modifier,
    onCardBounds: (Rect) -> Unit = {},
) {
    val form = state.form
    Column(modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(CoffeePeekDimens.spacing4),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing3)) {
        ShelfBagPhotoReview(state, onAction, onRetake, onCardBounds)
        ShelfLabelSuggestions(state)
        ShelfCoffeeField(form.query, form.coffee, state.options, { onAction(ShelfAddAction.QueryChanged(it)) },
            { onAction(ShelfAddAction.CoffeeChosen(it)) }, searching = state.searching, searchFailed = state.searchFailed,
            more = state.moreCoffees, onMore = { onAction(ShelfAddAction.MoreCoffees) })
        ShelfRoasterField(state, onAction)
        ShelfTraitChips(form, onAction)
        ShelfRoastDateField(form.roastedOn, state.today, { onAction(ShelfAddAction.RoastDateChosen(it)) })
        CoffeePeekButton(stringResource(if (state.saving) Res.string.shelf_saving else Res.string.shelf_form_save),
            { onAction(ShelfAddAction.Save(later = false)) }, enabled = !state.busy,
            leadingIcon = if (state.saving) { { com.coffeepeek.core.designsystem.component.CoffeePeekLoader(size = 18.dp) } } else null)
        TextButton({ onAction(ShelfAddAction.Save(later = true)) }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !state.busy) {
            Text(stringResource(Res.string.shelf_form_later))
        }
    }
}

/**
 * Weight, grind and roast chips in one wrapping row; each group is a single choice that a second tap clears. If the row reads
 * too busy, the roast moves into a block of its own.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShelfTraitChips(form: ShelfBagForm, onAction: (ShelfAddAction) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2)) {
        ShelfChoiceChips(Weights, form.weightGrams, { weightLabel(it) }) { onAction(ShelfAddAction.WeightChosen(it)) }
        ShelfChoiceChips(ShelfGrind.entries, form.grind, { grindLabel(it) }) { onAction(ShelfAddAction.GrindChosen(it)) }
        ShelfChoiceChips(ShelfRoastPurpose.entries, form.roastPurpose, { it.label() }) { onAction(ShelfAddAction.RoastPurposeChosen(it)) }
    }
}

@Composable
private fun <T> ShelfChoiceChips(options: List<T>, selected: T?, label: @Composable (T) -> String, onSelect: (T?) -> Unit) =
    options.forEach { option -> CoffeePeekFilterChip(label(option), option == selected, { onSelect(option.takeUnless { it == selected }) }) }

@Composable
private fun weightLabel(grams: Int): String =
    if (grams >= 1000 && grams % 1000 == 0) stringResource(Res.string.shelf_weight_kg_short, grams / 1000)
    else stringResource(Res.string.shelf_weight, grams)

@Composable
private fun grindLabel(grind: ShelfGrind): String = stringResource(
    when (grind) {
        ShelfGrind.Beans -> Res.string.shelf_grind_beans
        ShelfGrind.Ground -> Res.string.shelf_grind_ground
    },
)

@Composable
private fun ShelfBagFormPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    ShelfBagFormContent(ShelfAddState(previewToday), {}, {}, Modifier.background(MaterialTheme.colorScheme.background))
}

@Preview @Composable private fun ShelfBagFormLightPreview() = ShelfBagFormPreview(false)
@Preview @Composable private fun ShelfBagFormDarkPreview() = ShelfBagFormPreview(true)

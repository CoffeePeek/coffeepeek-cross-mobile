package com.coffeepeek.feature.contributions.impl.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import org.jetbrains.compose.ui.tooling.preview.Preview
import com.coffeepeek.core.designsystem.theme.reducedMotionDuration
import com.coffeepeek.feature.contributions.impl.resources.Res
import com.coffeepeek.feature.contributions.impl.resources.contributions_back
import com.coffeepeek.feature.contributions.impl.resources.contributions_loading
import com.coffeepeek.feature.contributions.impl.resources.contributions_retry
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_back_to_form
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_catalogs_failed
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_failed_default
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_failed_kept
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_failed_title
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_next
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_retry_send
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_sending_description
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_sending_title
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_sign_in_prompt
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_step_basic
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_step_contacts
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_step_features
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_step_photos
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_step_schedule
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_submit
import com.coffeepeek.feature.contributions.impl.resources.contributions_shop_title
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import com.coffeepeek.core.designsystem.component.CoffeePeekScaffold as Scaffold
import androidx.compose.material3.Text
import com.coffeepeek.core.designsystem.component.coffeePeekScrollContentPadding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import org.jetbrains.compose.resources.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coffeepeek.core.designsystem.component.CoffeePeekButton
import com.coffeepeek.core.designsystem.component.CoffeePeekLoader
import com.coffeepeek.core.designsystem.component.CoffeePeekTopBar
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.feature.contributions.api.AddShopHost
import com.coffeepeek.feature.contributions.api.ContributionLocation
import com.coffeepeek.feature.contributions.impl.ui.map.ContributionMapPicker
import com.coffeepeek.feature.contributions.impl.ui.map.ContributionMapPickerSlot
import com.coffeepeek.feature.contributions.api.GeoPoint
import com.coffeepeek.feature.contributions.domain.model.CatalogOption
import com.coffeepeek.feature.contributions.domain.model.Catalogs
import com.coffeepeek.feature.contributions.impl.shop.AddShopAction
import com.coffeepeek.feature.contributions.impl.shop.AddShopState
import com.coffeepeek.feature.contributions.impl.shop.AddShopStep
import com.coffeepeek.feature.contributions.impl.shop.AddShopViewModel
import com.coffeepeek.feature.contributions.impl.shop.SubmitState

internal class AddShopCallbacks(val onBack: () -> Unit, val onSignIn: () -> Unit, val onAddRoaster: () -> Unit)

@Composable
internal fun AddShopScreen(viewModel: AddShopViewModel, host: AddShopHost, callbacks: AddShopCallbacks,
    location: ContributionLocation, modifier: Modifier = Modifier) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    AddShopContent(state, host, callbacks, viewModel::onAction, modifier,
        mapPicker = { initial, onConfirm, onDismiss -> ContributionMapPicker(initial, location, host.mapCanvas, onConfirm, onDismiss) })
}

@Composable
internal fun AddShopContent(state: AddShopState, host: AddShopHost, callbacks: AddShopCallbacks, onAction: (AddShopAction) -> Unit,
    modifier: Modifier = Modifier, mapPicker: ContributionMapPickerSlot = { _, _, _ -> }) {
    val submit = state.submit
    when {
        state.signedIn == null -> Box(modifier.fillMaxSize(), Alignment.Center) { CoffeePeekLoader(stringResource(Res.string.contributions_loading)) }
        state.signedIn == false -> FormSignInPrompt(
            stringResource(Res.string.contributions_shop_title), stringResource(Res.string.contributions_shop_sign_in_prompt), callbacks.onBack, callbacks.onSignIn, modifier,
        )
        submit == SubmitState.Done -> AddShopSuccess(host, callbacks.onBack, modifier)
        submit == SubmitState.Sending -> SubmissionStatusScreen(
            stringResource(Res.string.contributions_shop_title), SubmissionStatus.Sending, stringResource(Res.string.contributions_shop_sending_title),
            stringResource(Res.string.contributions_shop_sending_description), callbacks.onBack, host.feedback, modifier,
        )
        submit is SubmitState.Failed -> FailedScreen(submit, host, callbacks, onAction, modifier)
        else -> AddShopForm(state, host, callbacks, onAction, modifier, mapPicker)
    }
}

@Composable
private fun FailedScreen(failed: SubmitState.Failed, host: AddShopHost, callbacks: AddShopCallbacks, onAction: (AddShopAction) -> Unit, modifier: Modifier) {
    val reason = failed.serverMessage ?: stringResource(Res.string.contributions_shop_failed_default)
    SubmissionStatusScreen(
        stringResource(Res.string.contributions_shop_title), SubmissionStatus.Error, stringResource(Res.string.contributions_shop_failed_title),
        "$reason\n\n${stringResource(Res.string.contributions_shop_failed_kept)}", { onAction(AddShopAction.DismissFailure) }, host.feedback, modifier,
    ) {
        SubmissionErrorActions(
            stringResource(Res.string.contributions_shop_retry_send), stringResource(Res.string.contributions_shop_back_to_form),
            { onAction(AddShopAction.Next) }, { onAction(AddShopAction.DismissFailure) },
        )
    }
}

@Composable
private fun AddShopForm(state: AddShopState, host: AddShopHost, callbacks: AddShopCallbacks, onAction: (AddShopAction) -> Unit,
    modifier: Modifier, mapPicker: ContributionMapPickerSlot) {
    host.locationPermission({ onAction(AddShopAction.LocationGranted) }, { onAction(AddShopAction.LocationDenied) })
    if (state.mapPickerOpen) mapPicker(
        state.gpsPoint?.let { GeoPoint(it.first, it.second) },
        { point, address -> onAction(AddShopAction.MapPicked(point.latitude, point.longitude, address)) },
        { onAction(AddShopAction.DismissMap) },
    )
    Scaffold(
        modifier = modifier,
        topBar = { FormHeader(state.step, callbacks.onBack, onAction) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        when {
            state.catalogsLoading -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CoffeePeekLoader(stringResource(Res.string.contributions_loading)) }
            state.catalogsFailed -> Box(Modifier.fillMaxSize().padding(padding).padding(CoffeePeekDimens.spacing4), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(Res.string.contributions_shop_catalogs_failed), color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(CoffeePeekDimens.spacing3))
                    CoffeePeekButton(stringResource(Res.string.contributions_retry), { onAction(AddShopAction.RetryCatalogs) })
                }
            }
            else -> StepContent(state, host, callbacks, onAction, Modifier.padding(padding).consumeWindowInsets(padding))
        }
    }
}

@Composable
private fun FormHeader(step: AddShopStep, onBack: () -> Unit, onAction: (AddShopAction) -> Unit) {
    Column(Modifier.padding(bottom = CoffeePeekDimens.spacing2)) {
        CoffeePeekTopBar(
            step.title(), stringResource(Res.string.contributions_back),
            onBack = if (step == AddShopStep.Basic) onBack else ({ onAction(AddShopAction.Previous) }),
        )
        StepDots(step.ordinal, AddShopStep.entries.size, Modifier.fillMaxWidth().padding(top = CoffeePeekDimens.spacing1))
    }
}

@Composable
private fun StepContent(state: AddShopState, host: AddShopHost, callbacks: AddShopCallbacks, onAction: (AddShopAction) -> Unit, modifier: Modifier) {
    val stepDuration = reducedMotionDuration(320)
    AnimatedContent(
        targetState = state.step, modifier = modifier,
        transitionSpec = {
            val forward = targetState.ordinal > initialState.ordinal
            slideInHorizontally(tween(stepDuration)) { if (forward) it else -it } togetherWith
                slideOutHorizontally(tween(stepDuration)) { if (forward) -it else it }
        },
        label = "add-shop-step",
    ) { step ->
        Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(coffeePeekScrollContentPadding(PaddingValues(CoffeePeekDimens.spacing4)))) {
            when (step) {
                AddShopStep.Basic -> StepBasic(state, onAction)
                AddShopStep.Contacts -> StepContacts(state, onAction)
                AddShopStep.Photos -> StepPhotos(state, host, onAction)
                AddShopStep.Features -> StepFeatures(state, callbacks.onAddRoaster, onAction)
                AddShopStep.Schedule -> StepSchedule(state, onAction)
            }
            Spacer(Modifier.height(CoffeePeekDimens.spacing6))
            CoffeePeekButton(
                stringResource(if (step == AddShopStep.Schedule) Res.string.contributions_shop_submit else Res.string.contributions_shop_next),
                { onAction(AddShopAction.Next) },
                enabled = when (step) {
                    AddShopStep.Basic -> state.basicsValid
                    AddShopStep.Contacts -> state.contactsValid
                    else -> true
                },
            )
            Spacer(Modifier.height(CoffeePeekDimens.spacing8))
        }
    }
}

@Composable
private fun AddShopStep.title() = stringResource(
    when (this) {
        AddShopStep.Basic -> Res.string.contributions_shop_step_basic
        AddShopStep.Contacts -> Res.string.contributions_shop_step_contacts
        AddShopStep.Photos -> Res.string.contributions_shop_step_photos
        AddShopStep.Features -> Res.string.contributions_shop_step_features
        AddShopStep.Schedule -> Res.string.contributions_shop_step_schedule
    },
)

private val noCallbacks = AddShopCallbacks({}, {}, {})
private val previewCatalogs = Catalogs(
    cities = listOf(CatalogOption("minsk", "Minsk"), CatalogOption("brest", "Brest")),
    brewMethods = listOf(CatalogOption("v60", "Hario V60"), CatalogOption("aero", "AeroPress")),
    roasters = listOf(CatalogOption("roast", "Sandbox Roaster")),
)

@Preview @Composable private fun AddShopBasicPreviewLight() = AddShopBasicPreview(false)
@Preview @Composable private fun AddShopBasicPreviewDark() = AddShopBasicPreview(true)

@Composable private fun AddShopBasicPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    androidx.compose.material3.Surface {
        AddShopContent(AddShopState(signedIn = true, catalogsLoading = false, catalogs = previewCatalogs,
            cityId = "minsk", address = "Sandbox street, 1"), AddShopHost(), noCallbacks, {})
    }
}

@Preview @Composable private fun AddShopContactsPreviewLight() = AddShopContactsPreview(false)
@Preview @Composable private fun AddShopContactsPreviewDark() = AddShopContactsPreview(true)

@Composable private fun AddShopContactsPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    androidx.compose.material3.Surface {
        AddShopContent(AddShopState(signedIn = true, catalogsLoading = false, catalogs = previewCatalogs,
            step = AddShopStep.Contacts), AddShopHost(), noCallbacks, {})
    }
}

@Preview @Composable private fun AddShopPhotosPreviewLight() = AddShopPhotosPreview(false)
@Preview @Composable private fun AddShopPhotosPreviewDark() = AddShopPhotosPreview(true)

@Composable private fun AddShopPhotosPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    androidx.compose.material3.Surface {
        AddShopContent(AddShopState(signedIn = true, catalogsLoading = false, catalogs = previewCatalogs,
            step = AddShopStep.Photos), AddShopHost(), noCallbacks, {})
    }
}

@Preview @Composable private fun AddShopFeaturesPreviewLight() = AddShopFeaturesPreview(false)
@Preview @Composable private fun AddShopFeaturesPreviewDark() = AddShopFeaturesPreview(true)

@Composable private fun AddShopFeaturesPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    androidx.compose.material3.Surface {
        AddShopContent(AddShopState(signedIn = true, catalogsLoading = false, catalogs = previewCatalogs, step = AddShopStep.Features, brewMethodIds = setOf("v60")), AddShopHost(), noCallbacks, {})
    }
}

@Preview @Composable private fun AddShopSchedulePreviewLight() = AddShopSchedulePreview(false)
@Preview @Composable private fun AddShopSchedulePreviewDark() = AddShopSchedulePreview(true)

@Composable private fun AddShopSchedulePreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    androidx.compose.material3.Surface {
        AddShopContent(AddShopState(signedIn = true, catalogsLoading = false, catalogs = previewCatalogs, step = AddShopStep.Schedule, closedDays = setOf(0)), AddShopHost(), noCallbacks, {})
    }
}

@Preview @Composable private fun AddShopFailedPreviewLight() = AddShopFailedPreview(false)
@Preview @Composable private fun AddShopFailedPreviewDark() = AddShopFailedPreview(true)

@Composable private fun AddShopFailedPreview(dark: Boolean) = CoffeePeekTheme(darkTheme = dark) {
    androidx.compose.material3.Surface { AddShopContent(AddShopState(signedIn = true, catalogsLoading = false, submit = SubmitState.Failed(null)), AddShopHost(), noCallbacks, {}) }
}

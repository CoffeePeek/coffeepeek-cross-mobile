package com.coffeepeek.feature.shop.impl.ui.compose

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.coffeepeek.core.designsystem.component.CoffeePeekLoader
import com.coffeepeek.core.designsystem.component.CoffeePeekTextButton as TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.coffeepeek.core.designsystem.component.CoffeePeekDestructiveConfirmationSheet
import com.coffeepeek.core.designsystem.component.CoffeePeekBackHandler
import com.coffeepeek.core.designsystem.component.CoffeePeekScaffold
import com.coffeepeek.core.designsystem.component.CoffeePeekTopBar
import com.coffeepeek.core.designsystem.component.CoffeePeekCheckInProgress
import com.coffeepeek.core.designsystem.component.CoffeePeekIcon
import com.coffeepeek.core.designsystem.icons.CoffeePeekIcons
import com.coffeepeek.core.designsystem.modifier.CoffeePeekGlassIconButton
import com.coffeepeek.core.designsystem.theme.CoffeePeekTheme
import com.coffeepeek.core.designsystem.theme.CoffeePeekDimens
import com.coffeepeek.feature.shop.domain.repository.ShopCheckInLimit
import com.coffeepeek.feature.shop.domain.model.ShopCheckInCreateInput
import com.coffeepeek.feature.shop.domain.model.ShopRating
import com.coffeepeek.feature.shop.domain.usecase.ShopCheckInValidationError
import com.coffeepeek.feature.shop.impl.resources.Res
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_today
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_form_history
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_form_uncertain
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_form_history_checked
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_form_draft_error
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_discard
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_discard_title
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_discard_message
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_discard_cancel
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_error_forbidden
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_error_photos_too_large
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_error_shop_gone
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_error_daily_limit
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_error_same_shop_limit
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_error_too_many_requests
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_error_unauthorized
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_form_submit_error
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_form_invalid_shop
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_form_invalid_date
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_form_invalid_drink
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_form_invalid_note
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_form_invalid_rating
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_form_invalid_photos
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_form_invalid_photo
import com.coffeepeek.feature.shop.impl.ui.ShopCheckInCreateViewModel
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopCheckInFormFields
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopCheckInSaveBar
import com.coffeepeek.feature.shop.impl.ui.compose.component.isEditable
import com.coffeepeek.feature.shop.impl.ui.compose.component.canLeaveEditor
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopCheckInEditorStep
import com.coffeepeek.feature.shop.impl.ui.compose.model.editorStep
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_step_experience
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_step_details
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_step_progress
import com.coffeepeek.feature.shop.impl.resources.shop_checkin_step_back
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopCheckInSubmissionContent
import com.coffeepeek.feature.shop.impl.ui.compose.component.ShopCheckInSendingContent
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopCheckInSubmitFailure
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopCheckInFormAction
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopCheckInFormEvent
import com.coffeepeek.feature.shop.impl.ui.compose.model.ShopCheckInFormState
import com.coffeepeek.feature.shop.impl.ui.data.ShopCheckInDateFormatter
import com.coffeepeek.feature.shop.impl.ui.data.ShopCheckInPhotoPicker
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource
import org.jetbrains.compose.ui.tooling.preview.Preview

/** Runtime shell. The caller owns its lifecycle VM, platform conversions and navigation. */
@Composable
internal fun ShopCheckInCreateScreen(
    viewModel: ShopCheckInCreateViewModel,
    shopName: String,
    shopAddress: String?,
    dates: ShopCheckInDateFormatter,
    photos: ShopCheckInPhotoPicker,
    shopSelectionIncluded: Boolean,
    onEvent: (ShopCheckInFormEvent) -> Unit,
) {
    val picker = photos.rememberController()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val visitMillis = dates.pickerMillis(state.input.visitedAtIso)
    val todayMillis = dates.nowMillis()
    val visitLabel = if (visitMillis == todayMillis) stringResource(Res.string.shop_checkin_today)
        else dates.label(state.input.visitedAtIso)
    val currentOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(viewModel) { viewModel.events.collect { currentOnEvent(it) } }
    val stepIndex = rememberSaveable(state.input.shopSlug) { mutableIntStateOf(0) }
    val step = ShopCheckInEditorStep.entries[stepIndex.intValue]
    LaunchedEffect(state.validationError, state.deliveryUnconfirmed) {
        state.validationError?.let { stepIndex.intValue = it.editorStep().ordinal }
        if (state.deliveryUnconfirmed) stepIndex.intValue = ShopCheckInEditorStep.Details.ordinal
    }
    val back = {
        if (state.canLeaveEditor(picker.isPreparing)) {
            if (state.submitted || state.isLoading) viewModel.onAction(ShopCheckInFormAction.Dismiss)
            else if (step == ShopCheckInEditorStep.Details) stepIndex.intValue = ShopCheckInEditorStep.Ratings.ordinal
            else viewModel.onAction(if (shopSelectionIncluded) ShopCheckInFormAction.ChangeShop else ShopCheckInFormAction.Dismiss)
        }
    }
    val action: (ShopCheckInFormAction) -> Unit = {
        if (it == ShopCheckInFormAction.Submit) state.validationError?.let { error -> stepIndex.intValue = error.editorStep().ordinal }
        viewModel.onAction(it)
    }
    CoffeePeekBackHandler(enabled = true, onBack = back)
    ShopCheckInFormLayout(state, picker.isPreparing, step, shopSelectionIncluded, action,
        onNext = { stepIndex.intValue = ShopCheckInEditorStep.Details.ordinal }, onBack = back) { modifier ->
        ShopCheckInCreateScreenContent(state, shopName, shopAddress, visitLabel, visitMillis, todayMillis,
            viewModel::onAction,
            { viewModel.onAction(ShopCheckInFormAction.VisitDateChanged(dates.visitInstant(it, state.input.visitedAtIso))) },
            { remaining -> picker.pickFromGallery(remaining) { viewModel.onAction(ShopCheckInFormAction.PhotosAdded(it)) } },
            { picker.takePhoto { viewModel.onAction(ShopCheckInFormAction.PhotosAdded(it)) } },
            modifier, picker.isPreparing, step)
    }
    if (state.confirmDiscard) ShopCheckInDiscardConfirmation(viewModel::onAction)
}

@Composable
private fun ShopCheckInFormLayout(state: ShopCheckInFormState, photosPreparing: Boolean, step: ShopCheckInEditorStep,
    shopSelectionIncluded: Boolean, onAction: (ShopCheckInFormAction) -> Unit,
    onNext: () -> Unit, onBack: () -> Unit, content: @Composable (Modifier) -> Unit) {
    if (state.submitted) {
        ShopCheckInSubmissionContent(state.input.visibility, state.draftFailed,
            onFeed = { onAction(ShopCheckInFormAction.GoToFeed) }, onClose = onBack)
        return
    }
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    CoffeePeekScaffold(modifier = Modifier.fillMaxSize().imePadding(), contentWindowInsets = WindowInsets(0),
        topBar = {
            Column {
                ShopCheckInEditorTopBar(state, step, onAction, onBack.takeIf { state.canLeaveEditor(photosPreparing) })
                ShopCheckInStepProgress(step, shopSelectionIncluded)
                if (!state.isLoading) {
                    com.coffeepeek.feature.shop.api.LocalCheckInLoyalty.current(
                        com.coffeepeek.feature.shop.api.LocalCheckInShopId.current, state.input.shopSlug,
                        !state.isSubmitting && !state.deliveryUnconfirmed && !keyboardVisible,
                    )
                }
            }
        },
        bottomBar = { if (!keyboardVisible && !state.isSubmitting)
            ShopCheckInSaveBar(state, photosPreparing, onAction, step, onNext) },
    ) { insets -> key(step) { content(Modifier.fillMaxSize().padding(insets)) } }
}

@Composable
private fun ShopCheckInStepProgress(step: ShopCheckInEditorStep, shopSelectionIncluded: Boolean) {
    val position = step.ordinal + if (shopSelectionIncluded) 2 else 1
    val total = if (shopSelectionIncluded) 3 else 2
    CoffeePeekCheckInProgress(position, total,
        stringResource(Res.string.shop_checkin_step_progress, position, total),
        Modifier.padding(horizontal = CoffeePeekDimens.spacing4, vertical = CoffeePeekDimens.spacing2))
}

/** Previewable body: no DI, ViewModel, platform picker or network lookup. */
@Composable
internal fun ShopCheckInCreateScreenContent(
    state: ShopCheckInFormState,
    shopName: String,
    shopAddress: String?,
    visitLabel: String,
    selectedVisitMillis: Long?,
    nowMillis: Long,
    onAction: (ShopCheckInFormAction) -> Unit,
    onVisitDate: (Long) -> Unit,
    onGallery: (Int) -> Unit,
    onCamera: () -> Unit,
    modifier: Modifier = Modifier,
    photosPreparing: Boolean = false,
    step: ShopCheckInEditorStep = ShopCheckInEditorStep.Ratings,
) {
    if (state.isSubmitting) {
        ShopCheckInSendingPane(modifier)
        return
    }
    val editable = state.isEditable(photosPreparing)
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    Column(
        // The keyboard stays while the user scrolls (it belongs to the focused field), and a
        // tap anywhere outside the fields clears the focus and puts it away.
        modifier.fillMaxWidth().testTag("shop-checkin-form")
            .pointerInput(Unit) {
                detectTapGestures {
                    keyboard?.hide()
                    focus.clearFocus()
                }
            }
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CoffeePeekDimens.spacing4)
            .padding(top = CoffeePeekDimens.spacing3, bottom = CoffeePeekDimens.spacing6),
        verticalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing6),
    ) {
        if (state.isLoading) {
            CoffeePeekLoader(size = 40.dp, color = MaterialTheme.colorScheme.primary, strokeWidth = 4.dp)
        } else {
            ShopCheckInFormFields(state, shopName, shopAddress, visitLabel,
                selectedVisitMillis, nowMillis, editable, photosPreparing,
                onAction, onVisitDate, onGallery, onCamera, step)
            ShopCheckInFeedback(state, onAction)
        }
    }
}

@Composable
private fun ShopCheckInFeedback(state: ShopCheckInFormState, onAction: (ShopCheckInFormAction) -> Unit) {
    validationMessage(state.validationError)?.let { message ->
        Text(message, color = MaterialTheme.colorScheme.error,
            modifier = Modifier.semantics { error(message); liveRegion = LiveRegionMode.Polite })
    }
    if (state.draftFailed) Text(stringResource(Res.string.shop_checkin_form_draft_error),
        color = MaterialTheme.colorScheme.error)
    state.submitFailure?.let { failure ->
        Text(submitFailureText(failure), color = MaterialTheme.colorScheme.error)
    }
    if (state.deliveryUnconfirmed) {
        Text(stringResource(Res.string.shop_checkin_form_uncertain),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        Row(horizontalArrangement = Arrangement.spacedBy(CoffeePeekDimens.spacing2),
            verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onAction(ShopCheckInFormAction.OpenHistory) }) {
                Text(stringResource(Res.string.shop_checkin_form_history))
            }
            TextButton(onClick = { onAction(ShopCheckInFormAction.HistoryChecked) }) {
                Text(stringResource(Res.string.shop_checkin_form_history_checked))
            }
        }
    }
}

@Composable
private fun ShopCheckInEditorTopBar(state: ShopCheckInFormState, step: ShopCheckInEditorStep,
    onAction: (ShopCheckInFormAction) -> Unit, onBack: (() -> Unit)?) {
    CoffeePeekTopBar(
        title = stringResource(if (step == ShopCheckInEditorStep.Ratings) Res.string.shop_checkin_step_experience else Res.string.shop_checkin_step_details),
        titleMaxLines = 2,
        backDescription = stringResource(Res.string.shop_checkin_step_back),
        onBack = onBack,
        actions = {
            if (state.hasDraft && !state.isLoading && !state.isSubmitting) {
                CoffeePeekGlassIconButton(
                    onClick = { onAction(ShopCheckInFormAction.AskDiscard) },
                    contentDescription = stringResource(Res.string.shop_checkin_discard),
                    enabled = !state.isDiscarding && !state.isChangingShop,
                ) {
                    CoffeePeekIcon(CoffeePeekIcons.Delete, contentDescription = null, modifier = Modifier.size(20.dp))
                }
            }
        },
    )
}

@Composable
private fun ShopCheckInDiscardConfirmation(onAction: (ShopCheckInFormAction) -> Unit) {
    CoffeePeekDestructiveConfirmationSheet(
        title = stringResource(Res.string.shop_checkin_discard_title),
        message = stringResource(Res.string.shop_checkin_discard_message),
        confirmLabel = stringResource(Res.string.shop_checkin_discard),
        cancelLabel = stringResource(Res.string.shop_checkin_discard_cancel),
        onConfirm = { onAction(ShopCheckInFormAction.Discard) },
        onDismiss = { onAction(ShopCheckInFormAction.CancelDiscard) },
    )
}

@Composable
private fun ShopCheckInSendingPane(modifier: Modifier) {
    Box(
        modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = CoffeePeekDimens.spacing4),
        contentAlignment = Alignment.Center,
    ) {
        ShopCheckInSendingContent()
    }
}

@Composable
private fun validationMessage(error: ShopCheckInValidationError?): String? = error?.let {
    stringResource(when (it) {
        ShopCheckInValidationError.InvalidShop -> Res.string.shop_checkin_form_invalid_shop
        ShopCheckInValidationError.InvalidVisitDate -> Res.string.shop_checkin_form_invalid_date
        ShopCheckInValidationError.InvalidDrink -> Res.string.shop_checkin_form_invalid_drink
        ShopCheckInValidationError.InvalidNote -> Res.string.shop_checkin_form_invalid_note
        ShopCheckInValidationError.InvalidRating -> Res.string.shop_checkin_form_invalid_rating
        ShopCheckInValidationError.TooManyPhotos -> Res.string.shop_checkin_form_invalid_photos
        ShopCheckInValidationError.InvalidPhoto -> Res.string.shop_checkin_form_invalid_photo
    })
}

@Composable
private fun ShopCheckInFormPreview(dark: Boolean, uncertain: Boolean = false,
    photosPreparing: Boolean = false, submitted: Boolean = false, loading: Boolean = false,
    submitting: Boolean = false, step: ShopCheckInEditorStep = ShopCheckInEditorStep.Ratings) = CoffeePeekTheme(darkTheme = dark) {
    val state = ShopCheckInFormState(
        input = ShopCheckInCreateInput("preview-shop", "Loved the filter coffee", ShopRating(4, 4, 4), "2026-10-09T09:00:00Z"),
        isLoading = loading, isSubmitting = submitting, deliveryUnconfirmed = uncertain,
        submitted = submitted, hasDraft = !loading && !submitted,
    )
    ShopCheckInFormLayout(state, photosPreparing, step, true, {}, {}, {}) { modifier ->
        ShopCheckInCreateScreenContent(state, "The Coffee Room", "20 Petra Mstislavtsa St",
            "October 9, 2026", 1791504000000, 1791547200000, {}, {}, {}, {},
            modifier = modifier, photosPreparing = photosPreparing, step = step)
    }
}

@Preview @Composable private fun ShopCheckInFormLightPreview() = ShopCheckInFormPreview(false)
@Preview @Composable private fun ShopCheckInFormDarkPreview() = ShopCheckInFormPreview(true)
@Preview @Composable private fun ShopCheckInDetailsStepLightPreview() = ShopCheckInFormPreview(false, step = ShopCheckInEditorStep.Details)
@Preview @Composable private fun ShopCheckInDetailsStepDarkPreview() = ShopCheckInFormPreview(true, step = ShopCheckInEditorStep.Details)
@Preview @Composable private fun ShopCheckInSuccessLightPreview() = ShopCheckInFormPreview(false, submitted = true)
@Preview @Composable private fun ShopCheckInSuccessDarkPreview() = ShopCheckInFormPreview(true, submitted = true)
@Preview @Composable private fun ShopCheckInUnconfirmedLightPreview() = ShopCheckInFormPreview(false, true, step = ShopCheckInEditorStep.Details)
@Preview @Composable private fun ShopCheckInUnconfirmedDarkPreview() = ShopCheckInFormPreview(true, true, step = ShopCheckInEditorStep.Details)
@Preview @Composable private fun ShopCheckInPhotosPreparingLightPreview() = ShopCheckInFormPreview(false, photosPreparing = true)
@Preview @Composable private fun ShopCheckInPhotosPreparingDarkPreview() = ShopCheckInFormPreview(true, photosPreparing = true)
@Preview @Composable private fun ShopCheckInLoadingLightPreview() = ShopCheckInFormPreview(false, loading = true)
@Preview @Composable private fun ShopCheckInLoadingDarkPreview() = ShopCheckInFormPreview(true, loading = true)
@Preview @Composable private fun ShopCheckInSendingLightPreview() = ShopCheckInFormPreview(false, submitting = true)
@Preview @Composable private fun ShopCheckInSendingDarkPreview() = ShopCheckInFormPreview(true, submitting = true)

/** The server's own words win; otherwise a status the user can act on, else the generic "saved, try again" text. */
@Composable
private fun submitFailureText(failure: ShopCheckInSubmitFailure): String = failure.serverMessage ?: stringResource(when {
    failure.limit == ShopCheckInLimit.SameShop -> Res.string.shop_checkin_error_same_shop_limit
    failure.limit == ShopCheckInLimit.Daily -> Res.string.shop_checkin_error_daily_limit
    failure.status == 401 -> Res.string.shop_checkin_error_unauthorized
    failure.status == 403 -> Res.string.shop_checkin_error_forbidden
    failure.status == 404 -> Res.string.shop_checkin_error_shop_gone
    failure.status == 413 -> Res.string.shop_checkin_error_photos_too_large
    failure.status == 429 -> Res.string.shop_checkin_error_too_many_requests
    else -> Res.string.shop_checkin_form_submit_error
})

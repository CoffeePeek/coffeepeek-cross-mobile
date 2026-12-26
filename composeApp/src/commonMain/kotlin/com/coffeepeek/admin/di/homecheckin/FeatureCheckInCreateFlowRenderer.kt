package com.coffeepeek.admin.di.homecheckin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import coffeepeek.composeapp.generated.resources.Res
import coffeepeek.composeapp.generated.resources.check_in_create_close
import com.coffeepeek.admin.analytics.AnalyticsOverlay
import com.coffeepeek.admin.analytics.CheckInSource
import com.coffeepeek.admin.analytics.CheckInTracker
import com.coffeepeek.admin.di.checkinhistory.CheckInHistorySession
import com.coffeepeek.admin.di.shop.CheckInFlowHandoff
import com.coffeepeek.feature.homecheckin.api.CheckInCreateActions
import com.coffeepeek.feature.homecheckin.api.CheckInCreatePickerEntry
import com.coffeepeek.feature.homecheckin.api.CheckInCreateShops
import com.coffeepeek.feature.homecheckin.impl.createCheckInCreatePickerEntry
import com.coffeepeek.admin.analytics.Analytics
import com.coffeepeek.admin.analytics.analyticsExposure
import com.coffeepeek.admin.ui.screen.checkins.CheckInCreateFlowRenderer
import com.coffeepeek.admin.ui.Navigator
import com.coffeepeek.core.designsystem.component.CoffeePeekSwipeDismissModalBottomSheet
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.homecheckin.api.HomeCheckInBean
import com.coffeepeek.feature.homecheckin.api.HomeCheckInEditorEntry
import com.coffeepeek.core.designsystem.resources.coffeePeekStringResource as stringResource

/**
 * A new flow lifetime per opening. Never constructs Home state or a second writer.
 * The menu offers "Пачку на полку", which hands over to the shelf's scan.
 */
internal class FeatureCheckInCreateFlowRenderer(
    private val sessions: SessionReader,
    private val picker: CheckInCreatePickerEntry = createCheckInCreatePickerEntry(),
    private val loadShops: suspend (CheckInHistorySession) -> Result<CheckInCreateShops> = { Result.success(CheckInCreateShops()) },
    private val onCreated: () -> Unit = {},
    private val createEditor: (CheckInHistorySession, CheckInTracker?) -> HomeCheckInEditorEntry,
) : CheckInCreateFlowRenderer {
    internal fun nativeFlow(bean: HomeCheckInBean?, firstCheckIn: Boolean = false) = GlobalCheckInFlow(sessions, onCreated, bean,
        if (firstCheckIn) CheckInSource.SignUp else CheckInSource.Global, loadShops, createEditor)

    @Composable
    override fun Content(onDismiss: () -> Unit, onShop: (slug: String?) -> Unit, onHomeSaved: () -> Unit, firstCheckIn: Boolean) =
        Flow("global-check-in-flow-store", { nativeFlow(null, firstCheckIn) }, onDismiss, onShop, onHomeSaved)

    /** The Home form straight away with [bean] already chosen: "Заварить чашку" from a shelf bag. */
    @Composable
    fun Home(bean: HomeCheckInBean, onDismiss: () -> Unit, onSaved: () -> Unit) =
        Flow("shelf-brew-flow-store", { nativeFlow(bean) }, onDismiss, onShop = {}, onSaved)

    @Composable
    private fun Flow(storeKey: String, create: () -> GlobalCheckInFlow, onDismiss: () -> Unit, onShop: (slug: String?) -> Unit, onHomeSaved: () -> Unit) {
        val owner = viewModel(key = storeKey) { GlobalCheckInFlowStore() }
        GlobalCheckInFlowLifetimeEffect(owner)
        val model = viewModel(viewModelStoreOwner = owner) { create() }
        val state by model.state.collectAsState()
        Completion(model, onDismiss, onShop, onHomeSaved)
        Destination(owner, model, state)
    }

    @Composable
    private fun Completion(model: GlobalCheckInFlow, onDismiss: () -> Unit, onShop: (slug: String?) -> Unit, onHomeSaved: () -> Unit) {
        val currentDismiss by rememberUpdatedState(onDismiss)
        val currentShop by rememberUpdatedState(onShop)
        val currentSaved by rememberUpdatedState(onHomeSaved)
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(model, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.state.collect { destination ->
                    if (destination is GlobalCheckInDestination.Closed) model.claim(destination)?.let { completion ->
                        when (completion.outcome) {
                            GlobalCheckInOutcome.Close -> currentDismiss()
                            GlobalCheckInOutcome.Saved -> try { currentSaved() } finally { currentDismiss() }
                            GlobalCheckInOutcome.Shop -> {
                                CheckInFlowHandoff.tracker = completion.shopTracker
                                currentShop(completion.shopSlug)
                            }
                            GlobalCheckInOutcome.ShelfBag -> try { Navigator.navigate(Navigator.Screen.ShelfAddBag) } finally { currentDismiss() }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Destination(owner: GlobalCheckInFlowStore, model: GlobalCheckInFlow, state: GlobalCheckInDestination) {
        val destination = state
        if (destination is GlobalCheckInDestination.Closed || !model.canAccess()) return
        val home = destination as? GlobalCheckInDestination.Home
        val dismissAllowed = home?.dismissAllowed?.collectAsState()?.value ?: true
        AnalyticsOverlay {
            if (home != null) HomeCheckInFullScreenDialog({ if (dismissAllowed) model.cancel(home) }) {
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    home.entry.Content(null, 0, model.canAccess(), { model.cancel(home) },
                        { id, _ -> model.saved(home, id) }, { model.setDismissAllowed(home, it) },
                        Modifier.fillMaxSize(), bean = model.homeBean)
                }
            } else CoffeePeekSwipeDismissModalBottomSheet({ model.cancel(destination) },
                stringResource(Res.string.check_in_create_close)) {
                // UIKit sheets have their own Compose root; bind the flow store inside their body.
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    Picker(model)
                }
            }
        }
    }
    @Composable
    private fun Picker(model: GlobalCheckInFlow) {
        val page = Analytics.service?.state?.collectAsState()?.value?.page ?: "other"
        val shops by model.shops.collectAsState()
        picker.Content(shops, CheckInCreateActions(model::shop, { model.shop() }, model::home, model::shelfBag),
            Modifier.analyticsExposure("home_check_in", "check_in_type_picker", page))
    }
}

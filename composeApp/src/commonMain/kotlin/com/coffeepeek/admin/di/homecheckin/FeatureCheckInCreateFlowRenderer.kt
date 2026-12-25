package com.coffeepeek.admin.di.homecheckin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.coffeepeek.admin.analytics.AnalyticsOverlay
import com.coffeepeek.admin.analytics.CheckInTracker
import com.coffeepeek.admin.di.checkinhistory.CheckInHistorySession
import com.coffeepeek.admin.di.shop.CheckInFlowHandoff
import com.coffeepeek.admin.ui.screen.checkins.CheckInCreateFlowRenderer
import com.coffeepeek.core.session.SessionReader
import com.coffeepeek.feature.homecheckin.api.HomeCheckInBean
import com.coffeepeek.feature.homecheckin.api.HomeCheckInEditorEntry

/** A new flow lifetime per opening. Never constructs Home state or a second writer. */
internal class FeatureCheckInCreateFlowRenderer(
    private val sessions: SessionReader,
    private val onCreated: () -> Unit = {},
    private val createEditor: (CheckInHistorySession, CheckInTracker?) -> HomeCheckInEditorEntry,
) : CheckInCreateFlowRenderer {
    /** Without a bean the form was chosen in the shop picker and continues its creation intent. */
    internal fun nativeFlow(bean: HomeCheckInBean?) = GlobalCheckInFlow(sessions, onCreated, bean,
        if (bean == null) CheckInFlowHandoff.take() else null, createEditor)

    @Composable
    override fun Content(onDismiss: () -> Unit, onSaved: () -> Unit) = Flow("global-check-in-flow-store", null, onDismiss, onSaved)

    /** The Home form with [bean] already chosen: "Заварить чашку" from a shelf bag. */
    @Composable
    fun Home(bean: HomeCheckInBean, onDismiss: () -> Unit, onSaved: () -> Unit) =
        Flow("shelf-brew-flow-store", bean, onDismiss, onSaved)

    @Composable
    private fun Flow(storeKey: String, homeBean: HomeCheckInBean?, onDismiss: () -> Unit, onSaved: () -> Unit) {
        val owner = viewModel(key = storeKey) { GlobalCheckInFlowStore() }
        GlobalCheckInFlowLifetimeEffect(owner)
        val model = viewModel(viewModelStoreOwner = owner) { nativeFlow(homeBean) }
        val state by model.state.collectAsState()
        Completion(model, onDismiss, onSaved)
        (state as? GlobalCheckInDestination.Home)?.takeIf { model.canAccess() }?.let { Form(owner, model, it) }
    }

    @Composable
    private fun Completion(model: GlobalCheckInFlow, onDismiss: () -> Unit, onSaved: () -> Unit) {
        val currentDismiss by rememberUpdatedState(onDismiss)
        val currentSaved by rememberUpdatedState(onSaved)
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(model, lifecycle) {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.state.collect { destination ->
                    if (destination is GlobalCheckInDestination.Closed) when (model.claim(destination)) {
                        GlobalCheckInOutcome.Close -> currentDismiss()
                        GlobalCheckInOutcome.Saved -> try { currentSaved() } finally { currentDismiss() }
                        null -> Unit
                    }
                }
            }
        }
    }

    @Composable
    private fun Form(owner: GlobalCheckInFlowStore, model: GlobalCheckInFlow, home: GlobalCheckInDestination.Home) {
        val dismissAllowed by home.dismissAllowed.collectAsState()
        AnalyticsOverlay {
            HomeCheckInFullScreenDialog({ if (dismissAllowed) model.cancel(home) }) {
                CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                    home.entry.Content(null, 0, model.canAccess(), { model.cancel(home) },
                        { id, _ -> model.saved(home, id) }, { model.setDismissAllowed(home, it) },
                        Modifier.fillMaxSize(), bean = model.homeBean)
                }
            }
        }
    }
}

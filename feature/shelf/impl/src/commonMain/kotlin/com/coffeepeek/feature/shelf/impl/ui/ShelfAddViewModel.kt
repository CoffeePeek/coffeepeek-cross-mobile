package com.coffeepeek.feature.shelf.impl.ui

import androidx.lifecycle.viewModelScope
import com.coffeepeek.core.presentation.MviViewModel
import com.coffeepeek.feature.shelf.api.ShelfCoffeeOption
import com.coffeepeek.feature.shelf.api.ShelfCoffeeSearch
import com.coffeepeek.feature.shelf.domain.model.*
import com.coffeepeek.feature.shelf.domain.repository.BagScanner
import com.coffeepeek.feature.shelf.domain.repository.ShelfRepository
import com.coffeepeek.feature.shelf.domain.usecase.SHELF_TEXT_LIMIT
import com.coffeepeek.feature.shelf.impl.ui.compose.model.*
import com.coffeepeek.feature.shelf.impl.ui.data.ShelfCalendar
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * One bag from photo to shelf. A new photo replaces the scan in progress; the form keeps what was typed across retakes.
 * The original photo stays in memory only; the processed card is what gets uploaded.
 */
internal class ShelfAddViewModel(
    private val repository: ShelfRepository,
    private val scanner: BagScanner,
    private val coffees: ShelfCoffeeSearch,
    private val arrivals: ShelfArrivals,
    calendar: ShelfCalendar,
    private val searchDelayMillis: Long = 300,
) : MviViewModel<ShelfAddState, ShelfAddAction, ShelfAddEvent>(ShelfAddState(today = calendar.today())) {
    private var search: Job? = null
    private var roasterSearch: Job? = null
    private var laterAfterConfirm = false
    private val photos = ShelfAddScanner(scanner, viewModelScope, { currentState }, ::updateState)

    private val labels = ShelfLabelRecognition(scanner, coffees, viewModelScope, { currentState }, ::updateState) {
        val form = currentState.form
        if (form.query.isNotBlank()) queryChanged(form.query)
        if (form.roaster.isNotBlank()) roasterChanged(form.roaster)
    }

    init {
        photos.initialize()
        viewModelScope.launch {
            state.map { it.labelCard }.distinctUntilChanged().collect { card ->
                if (card == null) labels.cancel() else labels.read()
            }
        }
    }

    override suspend fun handleActionInternal(action: ShelfAddAction) {
        markFormEdit(action)
        if (handleLabelAction(action) || photos.handle(action) || handleFormAction(action)) return
        when (action) {
            ShelfAddAction.PhotoFailed -> updateState { copy(message = ShelfAddMessage.PhotoUnreadable) }
            is ShelfAddAction.Save -> save(action.later, confirmed = false)
            ShelfAddAction.ConfirmDuplicate -> save(laterAfterConfirm, confirmed = true)
            ShelfAddAction.CancelDuplicate -> updateState { copy(confirmDuplicate = false) }
            ShelfAddAction.DismissMessage -> updateState { copy(message = null) }
            ShelfAddAction.Close -> requestClose()
            ShelfAddAction.ConfirmClose -> close()
            ShelfAddAction.CancelClose -> updateState { copy(confirmDiscard = false) }
            else -> Unit
        }
    }

    private fun markFormEdit(action: ShelfAddAction) {
        if (action is ShelfAddAction.QueryChanged || action is ShelfAddAction.RoasterChanged ||
            action is ShelfAddAction.CoffeeChosen || action is ShelfAddAction.RoasterChosen ||
            action is ShelfAddAction.WeightChosen || action is ShelfAddAction.GrindChosen ||
            action is ShelfAddAction.RoastPurposeChosen || action is ShelfAddAction.RoastDateChosen)
            updateState { copy(formRevision = formRevision + 1) }
    }

    private fun handleLabelAction(action: ShelfAddAction): Boolean = when (action) {
        ShelfAddAction.ReadLabel -> { labels.read(); true }
        ShelfAddAction.ApplyLabel -> { labels.apply(); true }
        ShelfAddAction.DismissLabel -> { labels.cancel(); true }
        else -> false
    }

    private fun handleFormAction(action: ShelfAddAction): Boolean = when (action) {
        ShelfAddAction.MoreCoffees -> { moreCoffees(); true }
        is ShelfAddAction.QueryChanged -> { queryChanged(action.query); true }
        is ShelfAddAction.RoasterChanged -> { roasterChanged(action.roaster); true }
        is ShelfAddAction.RoasterChosen -> { chooseRoaster(action.name); true }
        is ShelfAddAction.CoffeeChosen -> { coffeeChosen(action.option); true }
        is ShelfAddAction.WeightChosen, is ShelfAddAction.GrindChosen,
        is ShelfAddAction.RoastPurposeChosen, is ShelfAddAction.RoastDateChosen -> { editForm(action); true }
        else -> false
    }

    private suspend fun requestClose() {
        if (currentState.saving) return
        when (currentState.step) {
            ShelfAddStep.Camera -> photos.handle(ShelfAddAction.CloseCamera)
            ShelfAddStep.Crop -> photos.handle(ShelfAddAction.CancelBounds)
            else -> if (currentState.photo != null || currentState.form != ShelfBagForm())
                updateState { copy(confirmDiscard = true) } else close()
        }
    }

    private suspend fun close() {
        if (currentState.saving) return
        roasterSearch?.cancel()
        labels.cancel()
        photos.close()
        search?.cancel()
        updateState { copy(confirmDiscard = false) }
        sendEvent(ShelfAddEvent.Close)
    }

    private fun queryChanged(query: String) {
        val limited = query.take(SHELF_TEXT_LIMIT)
        val roaster = currentState.selectedRoaster
        val canSearch = limited.trim().length >= 2 || roaster != null
        updateState { copy(form = form.copy(query = limited, coffee = null), options = emptyList(),
            searchFailed = false, searching = canSearch, coffeePage = 0, moreCoffees = false) }
        search?.cancel()
        if (!canSearch) return
        search = viewModelScope.launch {
            delay(searchDelayMillis)
            val result = coffees.filteredPage(limited.trim(), 1, roaster)
            result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            updateState {
                if (form.query != limited || form.coffee != null || selectedRoaster != roaster) this
                else copy(searching = false, searchFailed = result.isFailure,
                    options = result.getOrNull()?.items.orEmpty().distinctBy { it.slug }, coffeePage = 1,
                    moreCoffees = result.getOrNull()?.hasMore == true)
            }
        }
    }

    private fun moreCoffees() {
        val snapshot = currentState
        if (snapshot.searching || !snapshot.moreCoffees || snapshot.form.coffee != null) return
        updateState { copy(searching = true, searchFailed = false) }
        search = viewModelScope.launch {
            val result = coffees.filteredPage(snapshot.form.query.trim(), snapshot.coffeePage + 1, snapshot.selectedRoaster)
            result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            updateState { if (form.query != snapshot.form.query || form.coffee != null || selectedRoaster != snapshot.selectedRoaster) this else copy(
                searching = false, searchFailed = result.isFailure,
                options = (options + result.getOrNull()?.items.orEmpty()).distinctBy { it.slug },
                coffeePage = if (result.isSuccess) snapshot.coffeePage + 1 else coffeePage,
                moreCoffees = result.getOrNull()?.hasMore ?: moreCoffees,
            ) }
        }
    }

    private fun roasterChanged(value: String) {
        roasterSearch?.cancel()
        val hadSelection = currentState.selectedRoaster != null
        val query = value.take(SHELF_TEXT_LIMIT)
        updateState { copy(selectedRoaster = null, form = form.copy(roaster = query, coffee = null), roasterOptions = emptyList(),
            roasterSearching = query.trim().length >= 2, roasterSearchFailed = false) }
        if (hadSelection) queryChanged(currentState.form.query)
        if (query.trim().length < 2) return
        roasterSearch = viewModelScope.launch {
            delay(searchDelayMillis)
            val result = coffees.roasters(query)
            result.exceptionOrNull()?.let { if (it is CancellationException) throw it }
            updateState { if (form.roaster != query) this else copy(roasterSearching = false,
                roasterSearchFailed = result.isFailure, roasterOptions = result.getOrDefault(emptyList()).distinct()) }
        }
    }

    private fun chooseRoaster(name: String) {
        roasterSearch?.cancel()
        updateState { copy(selectedRoaster = name.take(SHELF_TEXT_LIMIT),
            form = form.copy(query = if (form.coffee != null) "" else form.query, roaster = name.take(SHELF_TEXT_LIMIT), coffee = null),
            roasterOptions = emptyList(), roasterSearching = false, roasterSearchFailed = false) }
        queryChanged(currentState.form.query)
    }

    private fun coffeeChosen(option: ShelfCoffeeOption) {
        search?.cancel()
        roasterSearch?.cancel()
        updateState { copy(selectedRoaster = option.roasterName, roasterOptions = emptyList(), roasterSearching = false, searching = false, form = form.copy(query = option.name, coffee = option, roaster = option.roasterName), options = emptyList()) }
    }

    private suspend fun save(later: Boolean, confirmed: Boolean) {
        val state = currentState
        val card = state.result?.card ?: return
        if (state.busy || state.step != ShelfAddStep.Form) return
        val details = if (later) ShelfBagDetails() else state.form.details()
        updateState { copy(saving = true, confirmDuplicate = false) }
        if (confirmDuplicate(details, later, confirmed)) return
        val saved = repository.add(details, card)
        saved.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        saved.onSuccess { bag ->
            arrivals.arrived(bag.id)
            updateState { copy(saving = false) }
            sendEvent(ShelfAddEvent.Saved)
        }.onFailure { error -> updateState { copy(saving = false, message = ShelfAddMessage.Failed(issueOf(error))) } }
    }

    private suspend fun confirmDuplicate(details: ShelfBagDetails, later: Boolean, confirmed: Boolean): Boolean {
        val slug = (details.bean as? ShelfBean.Catalog)?.slug ?: return false
        if (confirmed || repository.shelf.first()?.none { it.coffeeProductSlug == slug } != false) return false
        laterAfterConfirm = later
        updateState { copy(saving = false, confirmDuplicate = true) }
        return true
    }

    /** Plain field edits. The picker offers no future roast dates; one that slips through is dropped, as the server would refuse it. */
    private fun editForm(action: ShelfAddAction) {
        val today = currentState.today
        when (action) {
            is ShelfAddAction.RoasterChanged -> updateForm { copy(roaster = action.roaster.take(SHELF_TEXT_LIMIT)) }
            is ShelfAddAction.WeightChosen -> updateForm { copy(weightGrams = action.grams) }
            is ShelfAddAction.GrindChosen -> updateForm { copy(grind = action.grind) }
            is ShelfAddAction.RoastPurposeChosen -> updateForm { copy(roastPurpose = action.purpose) }
            is ShelfAddAction.RoastDateChosen -> updateForm { copy(roastedOn = action.day?.takeIf { it.epochDay <= today.epochDay }) }
            else -> Unit
        }
    }

    private fun updateForm(change: ShelfBagForm.() -> ShelfBagForm) = updateState { copy(form = form.change()) }
}
